param(
    [string]$VersionName = "",
    [string]$VersionCode = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root

$gradle = Get-Content "app\build.gradle.kts" -Raw
if ([string]::IsNullOrWhiteSpace($VersionCode)) {
    $VersionCode = [regex]::Match($gradle, 'versionCode\s*=\s*(\d+)').Groups[1].Value
}
if ([string]::IsNullOrWhiteSpace($VersionName)) {
    $VersionName = [regex]::Match($gradle, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value
}

$jbr = "C:\Users\11866\.jdks\jbr-21.0.11"
if (Test-Path $jbr) { $env:JAVA_HOME = $jbr }

# Keep module.prop in sync with the app version.
$moduleProp = "standalone\module\module.prop"
$prop = Get-Content $moduleProp -Raw -Encoding UTF8
$prop = [regex]::Replace($prop, 'version=.*', "version=v$VersionName")
$prop = [regex]::Replace($prop, 'versionCode=.*', "versionCode=$VersionCode")
[IO.File]::WriteAllText((Resolve-Path $moduleProp), $prop, (New-Object System.Text.UTF8Encoding($false)))

Write-Host "==> build standalone Zygisk payload $VersionName ($VersionCode)"
& .\gradlew :standalone:assembleRelease
if ($LASTEXITCODE -ne 0) { throw "standalone build failed" }

$moduleDir = "standalone\module"
$apk = "standalone\build\outputs\apk\release\standalone-release-unsigned.apk"
$nativeBase = "standalone\build\intermediates\stripped_native_libs\release\stripReleaseDebugSymbols\out\lib"

if (-not (Test-Path $apk)) { throw "standalone APK not found: $apk" }
if (-not (Test-Path $nativeBase)) { throw "native libs not found: $nativeBase" }

New-Item -ItemType Directory -Force -Path "$moduleDir\zygisk" | Out-Null
Copy-Item -Force "$nativeBase\arm64-v8a\libboss_auto_zygisk.so" "$moduleDir\zygisk\arm64-v8a.so"
Copy-Item -Force "$nativeBase\armeabi-v7a\libboss_auto_zygisk.so" "$moduleDir\zygisk\armeabi-v7a.so"

Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::OpenRead((Resolve-Path $apk))
$dexEntry = $zip.Entries | Where-Object { $_.FullName -eq "classes.dex" } | Select-Object -First 1
if (-not $dexEntry) { $zip.Dispose(); throw "classes.dex not found in standalone APK" }
[System.IO.Compression.ZipFileExtensions]::ExtractToFile(
    $dexEntry,
    (Join-Path (Resolve-Path $moduleDir) "classes.dex"),
    $true
)
$zip.Dispose()

New-Item -ItemType Directory -Force -Path "dist" | Out-Null
$out = "dist\BOSS_Auto_Zygisk_v$VersionName.zip"
if (Test-Path $out) { Remove-Item -Force $out }

$zip = [System.IO.Compression.ZipFile]::Open((Join-Path (Get-Location) $out), [System.IO.Compression.ZipArchiveMode]::Create)
function Add-ZipFile($path, $name) {
    [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
        $zip, (Join-Path (Resolve-Path $moduleDir) $path), $name
    ) | Out-Null
}
Add-ZipFile "module.prop" "module.prop"
Add-ZipFile "classes.dex" "classes.dex"
Add-ZipFile "zygisk\arm64-v8a.so" "zygisk/arm64-v8a.so"
Add-ZipFile "zygisk\armeabi-v7a.so" "zygisk/armeabi-v7a.so"
$webrootDir = (Resolve-Path (Join-Path $moduleDir "webroot")).Path
if (Test-Path $webrootDir) {
    Get-ChildItem $webrootDir -Recurse -File | ForEach-Object {
        $rel = $_.FullName.Substring($webrootDir.Length + 1)
        Add-ZipFile (Join-Path "webroot" $rel) ("webroot/" + $rel.Replace('\', '/'))
    }
}
$zip.Dispose()

Write-Host "==> output: $out"
Get-Item $out | Select-Object Name, @{n = "MB"; e = { [math]::Round($_.Length / 1MB, 2) } }
