param(
    [string]$Token = $env:GH_TOKEN,
    [string]$Repo = "Xposed-Modules-Repo/io.github.vahuaer.bosshelper",
    [string]$VersionCode = "",
    [string]$VersionName = "",
    [string]$Apk = ""
)

$ErrorActionPreference = "Stop"
if ([string]::IsNullOrWhiteSpace($Token)) { throw "missing GH_TOKEN" }

$gradle = Get-Content "app\build.gradle.kts" -Raw
if ([string]::IsNullOrWhiteSpace($VersionCode)) {
    $VersionCode = [regex]::Match($gradle, 'versionCode\s*=\s*(\d+)').Groups[1].Value
}
if ([string]::IsNullOrWhiteSpace($VersionName)) {
    $VersionName = [regex]::Match($gradle, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value
}
$Tag = "$VersionCode-$VersionName"
if ([string]::IsNullOrWhiteSpace($Apk)) { $Apk = "dist\BOSS_Auto_v$VersionName.apk" }
if (-not (Test-Path $Apk)) { throw "APK not found: $Apk" }

$headers = @{
    Authorization = "Bearer $Token"
    Accept        = "application/vnd.github+json"
    "User-Agent"  = "bossauto-xposed"
}

function Put-File($path, $message) {
    $full = Join-Path "xposed-repo" $path
    if (-not (Test-Path $full)) { Write-Host "skip missing $path"; return }
    $text = [IO.File]::ReadAllText($full, [Text.Encoding]::UTF8)
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($text))
    $body = @{ message = $message; content = $b64; branch = "main" } | ConvertTo-Json
    try {
        $existing = $null
        try {
            $existing = Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo/contents/$path" -Headers $headers
        } catch { }
        if ($existing -and $existing.sha) {
            $body = @{ message = $message; content = $b64; branch = "main"; sha = $existing.sha } | ConvertTo-Json
        }
        Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo/contents/$path" -Method Put -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($body)) | Out-Null
        Write-Host "uploaded $path"
    } catch {
        Write-Host "failed $path : $($_.Exception.Message)"
    }
}

Put-File "SUMMARY" "docs: update SUMMARY"
Put-File "README.md" "docs: update README"
Put-File "SOURCE_URL" "docs: update SOURCE_URL"

$notes = ""
if (Test-Path "tools\release_body.json") {
    $notes = (Get-Content "tools\release_body.json" -Raw -Encoding UTF8 | ConvertFrom-Json).body
}

Write-Host "==> create release $Tag"
$releaseBody = @{
    tag_name         = $Tag
    target_commitish = "main"
    name             = "BOSS Auto v$VersionName"
    body             = $notes
    draft            = $false
    prerelease       = $false
    make_latest      = "true"
} | ConvertTo-Json

$release = $null
try {
    $release = Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo/releases" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($releaseBody))
} catch {
    Write-Host "    create failed: $($_.Exception.Message)"
    $release = Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo/releases/tags/$Tag" -Headers $headers
}
Write-Host "    release: $($release.html_url)"

$name = [IO.Path]::GetFileName($Apk)
$uploadUrl = $release.upload_url.Replace("{?name,label}", "") + "?name=$name"
$up = @{
    Authorization  = "Bearer $Token"
    "User-Agent"   = "bossauto-xposed"
    "Content-Type" = "application/vnd.android.package-archive"
}
$asset = Invoke-RestMethod -Uri $uploadUrl -Method Post -Headers $up -InFile $Apk
Write-Host "    asset: $($asset.browser_download_url)"

Write-Host "done"
