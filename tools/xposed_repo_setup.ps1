param(
    [string]$Token = $env:GH_TOKEN,
    [string]$Repo = "Xposed-Modules-Repo/io.github.vahuaer.bosshelper",
    [string]$Tag = "3-1.2.0",
    [string]$Apk = "dist\BOSS_Auto_v1.2.0.apk"
)

$ErrorActionPreference = "Stop"
if ([string]::IsNullOrWhiteSpace($Token)) { throw "missing GH_TOKEN" }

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
        Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo/contents/$path" -Method Put -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($body)) | Out-Null
        Write-Host "uploaded $path"
    } catch {
        Write-Host "failed $path : $($_.Exception.Message)"
    }
}

Put-File "SUMMARY" "docs: add SUMMARY"
Put-File "README.md" "docs: add README"
Put-File "SOURCE_URL" "docs: add SOURCE_URL"

Write-Host "==> patch repo description"
try {
    $desc = @{
        description = "BOSS Auto"
        homepage    = "https://github.com/VAHua/BossAuto"
        topics      = @("xposed", "lsposed", "xposed-module", "lsposed-module")
    } | ConvertTo-Json
    Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo" -Method Patch -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($desc)) | Out-Null
    Write-Host "description patched"
} catch {
    Write-Host "description patch failed (need web UI): $($_.Exception.Message)"
}

$notes = ""
if (Test-Path "tools\release_body.json") {
    $notes = (Get-Content "tools\release_body.json" -Raw -Encoding UTF8 | ConvertFrom-Json).body
}

Write-Host "==> create release $Tag"
$releaseBody = @{
    tag_name         = $Tag
    target_commitish = "main"
    name             = "BOSS Auto v1.2.0"
    body             = $notes
    draft            = $false
    prerelease       = $false
    make_latest      = "true"
} | ConvertTo-Json

$release = $null
try {
    $release = Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo/releases" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($releaseBody))
} catch {
    Write-Host "create failed, fetch existing: $($_.Exception.Message)"
    $release = Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo/releases/tags/$Tag" -Headers $headers
}
Write-Host "release: $($release.html_url)"

if (Test-Path $Apk) {
    $name = [IO.Path]::GetFileName($Apk)
    $uploadUrl = $release.upload_url.Replace("{?name,label}", "") + "?name=$name"
    $up = @{
        Authorization  = "Bearer $Token"
        "User-Agent"   = "bossauto-xposed"
        "Content-Type" = "application/vnd.android.package-archive"
    }
    $asset = Invoke-RestMethod -Uri $uploadUrl -Method Post -Headers $up -InFile $Apk
    Write-Host "asset: $($asset.browser_download_url)"
} else {
    Write-Host "apk not found: $Apk"
}

Write-Host "done"
