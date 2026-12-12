Add-Type -AssemblyName System.Drawing

$srcPath = "C:\Downloads\boss\design\boss_help.png"
$resDir  = "C:\Downloads\boss\app\src\main\res"
$bgColor = [System.Drawing.ColorTranslator]::FromHtml("#0A1218")

# ---------- 读取像素，计算非黑内容包围盒 ----------
$srcBmp = New-Object System.Drawing.Bitmap($srcPath)
$imgW = $srcBmp.Width
$imgH = $srcBmp.Height
$rectAll = New-Object System.Drawing.Rectangle(0, 0, $imgW, $imgH)
$data = $srcBmp.LockBits($rectAll, [System.Drawing.Imaging.ImageLockMode]::ReadOnly, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$stride = $data.Stride
$bytes = New-Object byte[] ($stride * $imgH)
[System.Runtime.InteropServices.Marshal]::Copy($data.Scan0, $bytes, 0, $bytes.Length)
$srcBmp.UnlockBits($data)
$srcBmp.Dispose()

$minX = $imgW; $minY = $imgH; $maxX = 0; $maxY = 0
for ($y = 0; $y -lt $imgH; $y += 2) {
    $row = $y * $stride
    for ($x = 0; $x -lt $imgW; $x += 2) {
        $o = $row + $x * 4
        $b = $bytes[$o]; $g = $bytes[$o + 1]; $r = $bytes[$o + 2]; $a = $bytes[$o + 3]
        if ($a -gt 8) {
            $lum = ($r + $g + $b) / 3
            if ($lum -gt 18) {
                if ($x -lt $minX) { $minX = $x }
                if ($x -gt $maxX) { $maxX = $x }
                if ($y -lt $minY) { $minY = $y }
                if ($y -gt $maxY) { $maxY = $y }
            }
        }
    }
}

if ($maxX -le $minX -or $maxY -le $minY) {
    $minX = 0; $minY = 0; $maxX = $imgW - 1; $maxY = $imgH - 1
}

$contentW = $maxX - $minX
$contentH = $maxY - $minY
$centerX = $minX + [int]($contentW / 2)
$centerY = $minY + [int]($contentH / 2)
$side = [int]([Math]::Max($contentW, $contentH) * 1.16)
if ($side -gt $imgW) { $side = $imgW }

$cropLeft = $centerX - [int]($side / 2)
$cropTop  = $centerY - [int]($side / 2)
if ($cropLeft -lt 0) { $cropLeft = 0 }
if ($cropTop  -lt 0) { $cropTop  = 0 }
if (($cropLeft + $side) -gt $imgW) { $cropLeft = $imgW - $side }
if (($cropTop  + $side) -gt $imgH) { $cropTop  = $imgH - $side }

Write-Output ("bbox=({0},{1})-({2},{3}) crop=({4},{5}) side={6}" -f $minX, $minY, $maxX, $maxY, $cropLeft, $cropTop, $side)

$src = [System.Drawing.Image]::FromFile($srcPath)
$cropRect = New-Object System.Drawing.Rectangle($cropLeft, $cropTop, $side, $side)

function New-Canvas([int]$size, [bool]$circle) {
    $bmp = New-Object System.Drawing.Bitmap($size, $size)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.Clear([System.Drawing.Color]::Transparent)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    if ($circle) {
        $clip = New-Object System.Drawing.Drawing2D.GraphicsPath
        $clip.AddEllipse(0, 0, $size, $size)
        $g.SetClip($clip)
        $clip.Dispose()
    }
    return @{ Bitmap = $bmp; Graphics = $g }
}

function Save-Legacy([int]$size, [string]$path, [bool]$circle) {
    $canvas = New-Canvas $size $circle
    $dest = New-Object System.Drawing.Rectangle(0, 0, $size, $size)
    $canvas.Graphics.DrawImage($src, $dest, $cropRect, [System.Drawing.GraphicsUnit]::Pixel)
    $canvas.Graphics.Dispose()
    $canvas.Bitmap.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $canvas.Bitmap.Dispose()
}

function Save-Foreground([int]$size, [string]$path) {
    # 自适应图标前景：108dp 画布，内容约占 62%，确保位于圆形/圆角遮罩安全区内
    $canvas = New-Canvas $size $false
    $canvas.Graphics.Clear($bgColor)
    $inner = [int]($size * 0.86)
    $off = [int](($size - $inner) / 2)
    $dest = New-Object System.Drawing.Rectangle($off, $off, $inner, $inner)
    $canvas.Graphics.DrawImage($src, $dest, $cropRect, [System.Drawing.GraphicsUnit]::Pixel)
    $canvas.Graphics.Dispose()
    $canvas.Bitmap.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $canvas.Bitmap.Dispose()
}

$densities = @(
    @{ name = "mdpi";    launcher = 48;  fg = 108 },
    @{ name = "hdpi";    launcher = 72;  fg = 162 },
    @{ name = "xhdpi";   launcher = 96;  fg = 216 },
    @{ name = "xxhdpi";  launcher = 144; fg = 324 },
    @{ name = "xxxhdpi"; launcher = 192; fg = 432 }
)

foreach ($d in $densities) {
    $dir = Join-Path $resDir ("mipmap-" + $d.name)
    if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir | Out-Null }
    Save-Legacy $d.launcher (Join-Path $dir "ic_launcher.png") $false
    Save-Legacy $d.launcher (Join-Path $dir "ic_launcher_round.png") $true
    Save-Foreground $d.fg (Join-Path $dir "ic_launcher_foreground.png")
}

# 关于页展示用位图（避免 painterResource 直接加载 adaptive-icon XML 导致崩溃）
$aboutDir = "C:\Downloads\boss\app\src\main\res\drawable-nodpi"
New-Item -ItemType Directory -Force -Path $aboutDir | Out-Null
Save-Legacy 512 "$aboutDir\ic_about.png" $false

$src.Dispose()
Write-Output "icons regenerated"
