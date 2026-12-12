$ErrorActionPreference = "Stop"
$work = "C:\Downloads\boss\jadx_work"
$out = Join-Path $work "api_paths.txt"

$all = New-Object 'System.Collections.Generic.HashSet[string]'

foreach ($dex in Get-ChildItem $work -Filter *.dex | Sort-Object Name) {
    $bytes = [IO.File]::ReadAllBytes($dex.FullName)
    $text = [Text.Encoding]::ASCII.GetString($bytes)
    foreach ($m in [regex]::Matches($text, '[\x20-\x7E]{4,}')) {
        $s = $m.Value
        if ($s -match 'zpchat/|zpgeek/|zpCompany/|/wapi/|zpjob/|zpuser/') {
            # 可能一个字符串里包含多个路径，按常见分隔符拆开
            foreach ($part in ($s -split '[^\x21-\x7E]+')) {
                if ($part -match 'zpchat/|zpgeek/|zpCompany/|/wapi/|zpjob/|zpuser/') {
                    [void]$all.Add($part)
                }
            }
        }
    }
}

$sorted = $all | Sort-Object
[IO.File]::WriteAllLines($out, $sorted, (New-Object System.Text.UTF8Encoding($false)))
Write-Output "paths=$($sorted.Count)"
Write-Output "---- likely communicate paths ----"
$sorted | Where-Object { $_ -match 'chat|greet|message|send|communicate|apply|deliver|job' } | Select-Object -First 120
