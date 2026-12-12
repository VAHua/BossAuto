$ErrorActionPreference = "Stop"

$work = "C:\Downloads\boss\jadx_work"
$outNet = Join-Path $work "scan_net.txt"
$outApi = Join-Path $work "scan_api.txt"

$netKeys = @(
    "okhttp", "OkHttp", "retrofit", "Retrofit", "cronet", "Cronet",
    "RealInterceptorChain", "newCall", "enqueue", "Interceptor", "FormBody", "RequestBody"
)
$apiKeys = @(
    "chat/send", "chat/greet", "greet", "communicate", "securityId", "encryptJobId",
    "zpgeek", "/wapi/", "sendMsg", "chat/", "job/detail", "joblist", "job/list"
)

function Scan-File([string]$dexPath, [string[]]$keys, [string]$outFile) {
    $bytes = [IO.File]::ReadAllBytes($dexPath)
    $text = [Text.Encoding]::ASCII.GetString($bytes)
    $name = [IO.Path]::GetFileName($dexPath)
    $seen = New-Object 'System.Collections.Generic.HashSet[string]'
    $lines = New-Object 'System.Collections.Generic.List[string]'

    foreach ($key in $keys) {
        $idx = 0
        $hits = 0
        while ($hits -lt 80) {
            $idx = $text.IndexOf($key, $idx, [StringComparison]::OrdinalIgnoreCase)
            if ($idx -lt 0) { break }
            $start = [Math]::Max(0, $idx - 100)
            $len = [Math]::Min(260, $text.Length - $start)
            $ctx = $text.Substring($start, $len)
            $ctx = ($ctx -replace '[^\x20-\x7E]', '.').Trim()
            if ($seen.Add($ctx)) {
                $lines.Add("[$name][$key] $ctx")
            }
            $idx += $key.Length
            $hits++
        }
    }

    [IO.File]::WriteAllLines($outFile, $lines, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output "$name -> $($lines.Count) lines"
}

New-Item -ItemType File -Force -Path $outNet, $outApi | Out-Null

$allNet = New-Object 'System.Collections.Generic.List[string]'
$allApi = New-Object 'System.Collections.Generic.List[string]'

foreach ($dex in Get-ChildItem $work -Filter *.dex | Sort-Object Name) {
    $bytes = [IO.File]::ReadAllBytes($dex.FullName)
    $text = [Text.Encoding]::ASCII.GetString($bytes)
    $name = $dex.Name
    $seen = New-Object 'System.Collections.Generic.HashSet[string]'
    foreach ($key in $netKeys) {
        $idx = 0; $hits = 0
        while ($hits -lt 60) {
            $idx = $text.IndexOf($key, $idx, [StringComparison]::OrdinalIgnoreCase)
            if ($idx -lt 0) { break }
            $start = [Math]::Max(0, $idx - 100)
            $len = [Math]::Min(260, $text.Length - $start)
            $ctx = ($text.Substring($start, $len) -replace '[^\x20-\x7E]', '.').Trim()
            if ($seen.Add($ctx)) { $allNet.Add("[$name][$key] $ctx") }
            $idx += $key.Length; $hits++
        }
    }
    foreach ($key in $apiKeys) {
        $idx = 0; $hits = 0
        while ($hits -lt 80) {
            $idx = $text.IndexOf($key, $idx, [StringComparison]::OrdinalIgnoreCase)
            if ($idx -lt 0) { break }
            $start = [Math]::Max(0, $idx - 100)
            $len = [Math]::Min(260, $text.Length - $start)
            $ctx = ($text.Substring($start, $len) -replace '[^\x20-\x7E]', '.').Trim()
            if ($seen.Add($ctx)) { $allApi.Add("[$name][$key] $ctx") }
            $idx += $key.Length; $hits++
        }
    }
    Write-Output "$name scanned"
}

[IO.File]::WriteAllLines($outNet, $allNet, (New-Object System.Text.UTF8Encoding($false)))
[IO.File]::WriteAllLines($outApi, $allApi, (New-Object System.Text.UTF8Encoding($false)))
Write-Output "net=$($allNet.Count) api=$($allApi.Count)"
