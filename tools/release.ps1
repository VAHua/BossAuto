param(
    [string]$Token = $env:GH_TOKEN,
    [string]$Repo = "VAHua/BossAuto",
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
    "User-Agent"  = "bossauto-release"
}

Write-Host "==> verify token"
$user = Invoke-RestMethod -Uri "https://api.github.com/user" -Headers $headers
Write-Host "    account: $($user.login)"
Write-Host "    version: $VersionName ($VersionCode)  tag: $Tag"

$notes = ""
if (Test-Path "tools\release_body.json") {
    $notes = (Get-Content "tools\release_body.json" -Raw -Encoding UTF8 | ConvertFrom-Json).body
}

$repoBody = @{
    description = "BOSS Auto - BOSS Zhipin auto-apply Xposed/LSPosed/Zygisk module (Material 3)"
    homepage    = "https://github.com/$Repo"
    topics      = @("xposed", "lsposed", "xposed-module", "lsposed-module", "zygisk", "zygisk-module", "bosszhipin", "automation", "material3", "kotlin")
} | ConvertTo-Json
try {
    Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo" -Method Patch -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($repoBody)) | Out-Null
    Write-Host "    repo metadata updated"
} catch {
    Write-Host "    repo metadata update skipped: $($_.Exception.Message)"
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
    "User-Agent"   = "bossauto-release"
    "Content-Type" = "application/vnd.android.package-archive"
}
$asset = Invoke-RestMethod -Uri $uploadUrl -Method Post -Headers $up -InFile $Apk
Write-Host "    asset: $($asset.browser_download_url)"

$zygisk = "dist\BOSS_Auto_Zygisk_v$VersionName.zip"
if (Test-Path $zygisk) {
    $zname = [IO.Path]::GetFileName($zygisk)
    $zurl = $release.upload_url.Replace("{?name,label}", "") + "?name=$zname"
    $zup = @{
        Authorization  = "Bearer $Token"
        "User-Agent"   = "bossauto-release"
        "Content-Type" = "application/zip"
    }
    try {
        $zasset = Invoke-RestMethod -Uri $zurl -Method Post -Headers $zup -InFile $zygisk
        Write-Host "    asset: $($zasset.browser_download_url)"
    } catch {
        Write-Host "    zygisk asset upload skipped: $($_.Exception.Message)"
    }
}

Write-Host "done"
