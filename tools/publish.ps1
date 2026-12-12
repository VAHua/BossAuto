# 一键发布脚本：创建 GitHub 仓库 -> 推送源码 -> 创建 Release -> 上传 APK
# 用法：
#   $env:GITHUB_TOKEN="ghp_xxxxxxxx"      # PAT，需 repo 权限（classic）或 Contents: Read and write（fine-grained）
#   powershell -ExecutionPolicy Bypass -File tools/publish.ps1
#
# 可选参数：
#   -RepoName BossAuto
#   -Tag 3-1.2.0
#   -ApkPath dist\BOSS_Auto_v1.2.0.apk

param(
    [string]$Token = $env:GITHUB_TOKEN,
    [string]$RepoName = "BossAuto",
    [string]$Tag = "3-1.2.0",
    [string]$ApkPath = "dist\BOSS_Auto_v1.2.0.apk"
)

$ErrorActionPreference = "Stop"

if ([string]::IsNullOrWhiteSpace($Token)) {
    Write-Host "缺少 GitHub Token。请先执行：" -ForegroundColor Yellow
    Write-Host '  $env:GITHUB_TOKEN="ghp_xxxxxxxx"' -ForegroundColor Cyan
    exit 1
}

$headers = @{
    Authorization          = "Bearer $Token"
    Accept                 = "application/vnd.github+json"
    "User-Agent"           = "bossauto-publish"
}

Write-Host "==> 校验 Token 并获取账号信息..." -ForegroundColor Cyan
$user = Invoke-RestMethod -Uri "https://api.github.com/user" -Headers $headers
$login = $user.login
Write-Host "    当前账号: $login" -ForegroundColor Green

$repoApi = "https://api.github.com/repos/$login/$RepoName"
$repoExists = $true
try {
    Invoke-RestMethod -Uri $repoApi -Headers $headers | Out-Null
} catch {
    $repoExists = $false
}

if (-not $repoExists) {
    Write-Host "==> 创建仓库 $login/$RepoName ..." -ForegroundColor Cyan
    $body = @{
        name        = $RepoName
        description = "BOSS Auto - BOSS直聘全自动投递 Xposed/LSPosed 模块（Material 3 控制端）"
        private     = $false
        has_issues  = $true
        has_wiki    = $false
    } | ConvertTo-Json
    Invoke-RestMethod -Uri "https://api.github.com/user/repos" -Method Post -Headers $headers -ContentType "application/json" -Body $body | Out-Null
    Start-Sleep -Seconds 2
} else {
    Write-Host "==> 仓库已存在，直接使用。" -ForegroundColor Green
}

if (-not (Test-Path ".git")) {
    git init | Out-Null
    git branch -M main
}

git add -A
git -c user.name="VAHua" -c user.email="1186670822@qq.com" commit -m "release: v1.2.0" 2>$null
if ($LASTEXITCODE -ne 0) {
    Write-Host "    没有新的改动需要提交，继续。" -ForegroundColor Yellow
}

$remoteUrl = "https://github.com/$login/$RepoName.git"
$existing = git remote get-url origin 2>$null
if ($LASTEXITCODE -eq 0) {
    git remote set-url origin $remoteUrl
} else {
    git remote add origin $remoteUrl
}

Write-Host "==> 推送源码到 GitHub ..." -ForegroundColor Cyan
$basic = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("x-access-token:$Token"))
git -c "http.https://github.com/.extraheader=AUTHORIZATION: basic $basic" push -u origin main
if ($LASTEXITCODE -ne 0) { throw "推送失败，请检查 Token 权限或网络代理" }

Write-Host "==> 创建 Release ($Tag) ..." -ForegroundColor Cyan
$releaseApi = "https://api.github.com/repos/$login/$RepoName/releases"
$notes = ""
if (Test-Path "CHANGELOG.md") {
    $notes = Get-Content "CHANGELOG.md" -Raw
}
$releaseBody = @{
    tag_name = $Tag
    name     = "BOSS Auto v1.2.0"
    body     = $notes
    draft    = $false
    prerelease = $false
} | ConvertTo-Json

$release = $null
try {
    $release = Invoke-RestMethod -Uri $releaseApi -Method Post -Headers $headers -ContentType "application/json" -Body $releaseBody
} catch {
    Write-Host "    Release 可能已存在，尝试查询..." -ForegroundColor Yellow
    $release = Invoke-RestMethod -Uri "$releaseApi/tags/$Tag" -Headers $headers
}

if (Test-Path $ApkPath) {
    Write-Host "==> 上传 APK: $ApkPath ..." -ForegroundColor Cyan
    $uploadUrl = ($release.upload_url -replace "\{\?name,label\}", "") + "?name=" + [System.IO.Path]::GetFileName($ApkPath)
    $apkHeaders = @{
        Authorization = "Bearer $Token"
        "User-Agent"  = "bossauto-publish"
        "Content-Type" = "application/vnd.android.package-archive"
    }
    Invoke-RestMethod -Uri $uploadUrl -Method Post -Headers $apkHeaders -InFile $ApkPath | Out-Null
    Write-Host "    APK 上传成功。" -ForegroundColor Green
} else {
    Write-Host "    未找到 APK: $ApkPath" -ForegroundColor Yellow
}

Write-Host ""
Write-Host "全部完成！" -ForegroundColor Green
Write-Host "仓库地址: https://github.com/$login/$RepoName" -ForegroundColor Cyan
Write-Host "Release : https://github.com/$login/$RepoName/releases/tag/$Tag" -ForegroundColor Cyan
