$ErrorActionPreference = "Stop"

$jadxDir = "C:\Downloads\jadx-gui-1.5.7-win"
$apk = (Get-ChildItem $jadxDir -Filter *.APK | Select-Object -First 1).FullName
$work = "C:\Downloads\boss\jadx_work"
New-Item -ItemType Directory -Force -Path $work | Out-Null

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::OpenRead($apk)
try {
    foreach ($entry in $zip.Entries) {
        if ($entry.Name -match '^classes\d*\.dex$') {
            $dest = Join-Path $work $entry.Name
            [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $dest, $true)
            Write-Output "extracted $($entry.Name) $($entry.Length) bytes"
        }
    }
} finally {
    $zip.Dispose()
}

Get-ChildItem $work -Filter *.dex | Select-Object Name, Length | Format-Table -AutoSize
