param(
    [string]$Token = $env:GH_TOKEN,
    [string]$Repo = "VAHua/BossAuto",
    [string]$Tag = "3-1.2.0",
    [string]$Apk = "dist\BOSS_Auto_v1.2.0.apk"
)

$ErrorActionPreference = "Stop"

if ([string]::IsNullOrWhiteSpace($Token)) { throw "缺少 GH_TOKEN" }

$headers = @{
    Authorization = "Bearer $Token"
    Accept        = "application/vnd.github+json"
    "User-Agent"  = "bossauto-release"
}

Write-Host "==> 校验 Token ..."
$user = Invoke-RestMethod -Uri "https://api.github.com/user" -Headers $headers
Write-Host "    账号: $($user.login)"

Write-Host "==> 设置仓库简介与 Topics ..."
$repoBody = @{
    description = "BOSS Auto - BOSS直聘全自动投递 Xposed/LSPosed 模块（Material 3 控制端）"
    homepage    = "https://github.com/$Repo"
    topics      = @("xposed", "lsposed", "xposed-module", "lsposed-module", "bosszhipin", "automation", "material3", "kotlin")
} | ConvertTo-Json
Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo" -Method Patch -Headers $headers -ContentType "application/json" -Body $repoBody | Out-Null
Write-Host "    完成"

$notes = @"
### 新增
- 全新应用图标（自适应图标 + 各密度圆角/圆形图标）
- 新增「关于」页面：作者信息、模块信息、功能概览、开源致谢与使用声明
- 每日投递上限默认调整为 150，与 BOSS 直聘官方上限一致

### 修复
- 修复职位列表扫描后不自动下滑：重构滚动逻辑，支持直接滚动 / 平滑滚动 / 真实手势注入三种策略
- 修复关键词分隔符只识别部分逗号：现支持中英文逗号、顿号、分号、竖线与换行

### 优化
- 新增 BOSS 官方每日上限检测（精确文案 + 模糊规则），命中后自动停机
- 优化打招呼面板自动发送与返回流程
"@

Write-Host "==> 创建 Release ($Tag) ..."
$release = $null
try {
    $body = @{
        tag_name         = $Tag
        target_commitish = "main"
        name             = "BOSS Auto v1.2.0"
        body             = $notes
        draft            = $false
        prerelease       = $false
        make_latest      = "true"
    } | ConvertTo-Json
    # PowerShell 5.1 直接传字符串会按本地代码页编码导致中文变问号，这里显式使用 UTF-8 字节
    $release = Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo/releases" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($body))
} catch {
    Write-Host "    创建失败，尝试获取已有 Release ..."
    $release = Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo/releases/tags/$Tag" -Headers $headers
}

Write-Host "    Release: $($release.html_url)"

if (-not (Test-Path $Apk)) { throw "未找到 APK: $Apk" }

$fileName = [System.IO.Path]::GetFileName($Apk)
Write-Host "==> 上传 APK ($fileName) ..."
$uploadBase = $release.upload_url.Replace("{?name,label}", "")
$uploadUrl = "$uploadBase?name=$fileName"
$uploadHeaders = @{
    Authorization = "Bearer $Token"
    "User-Agent"  = "bossauto-release"
    "Content-Type" = "application/vnd.android.package-archive"
}
$asset = Invoke-RestMethod -Uri $uploadUrl -Method Post -Headers $uploadHeaders -InFile $Apk
Write-Host "    Asset: $($asset.browser_download_url)"

Write-Host "==> 提交 Xposed 模块仓库收录 Issue ..."
$issueBody = @"
### 模块信息

- 模块名称：BOSS Auto
- 包名：``io.github.vahuaer.bosshelper``
- 源码仓库：https://github.com/VAHua/BossAuto
- Release：$($release.html_url)
- 作用域：``com.hpbr.bosszhipin``（BOSS直聘）

### 功能简介

BOSS直聘全自动投递助手：岗位包含词/排除词、详情关键词、地区与薪酬区间过滤，公司黑名单与历史去重，实时日志与仪表盘，BOSS 内 Material 3 悬浮控制窗，随机延迟防风控与每日上限自动停机。
"@
$issueBodyJson = @{ title = "[submission] io.github.vahuaer.bosshelper"; body = $issueBody } | ConvertTo-Json
try {
    $issue = Invoke-RestMethod -Uri "https://api.github.com/repos/Xposed-Modules-Repo/submission/issues" -Method Post -Headers $headers -ContentType "application/json" -Body $issueBodyJson
    Write-Host "    Issue: $($issue.html_url)"
} catch {
    Write-Host "    Issue 提交失败: $($_.Exception.Message)" -ForegroundColor Yellow
}

Write-Host ""
Write-Host "全部完成" -ForegroundColor Green
Write-Host "仓库 : https://github.com/$Repo"
Write-Host "发行 : $($release.html_url)"
