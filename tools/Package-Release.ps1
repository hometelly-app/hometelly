# Builds the release APK and writes a distribution folder with checksums and an identity report.
#
# Signing is external. Set all of these in the current process (never in a file in this repository):
#   HOMETELLY_KEYSTORE, HOMETELLY_KEYSTORE_PASSWORD, HOMETELLY_KEY_ALIAS, HOMETELLY_KEY_PASSWORD
# Without them the APK is unsigned, is labelled "unsigned" and cannot be installed.
# This script never creates or selects a key.
param([string]$OutDir = (Join-Path $PSScriptRoot '..\dist'))
$ErrorActionPreference = 'Stop'

& "$PSScriptRoot\Invoke-Gradle.ps1" -Tasks @('testDebugUnitTest','assembleRelease') -Online
if ($LASTEXITCODE -ne 0) { throw 'Build or tests failed.' }

$out = Join-Path $PSScriptRoot '..\app\mobile\build\outputs\apk\release'
$signed = Get-Item (Join-Path $out 'mobile-release.apk') -ErrorAction SilentlyContinue
$apk = if ($signed) { $signed } else { Get-Item (Join-Path $out 'mobile-release-unsigned.apk') }
$gradle = Get-Content (Join-Path $PSScriptRoot '..\app\mobile\build.gradle') -Raw
$name = [regex]::Match($gradle, "versionName '([^']+)'").Groups[1].Value
$code = [regex]::Match($gradle, 'versionCode (\d+)').Groups[1].Value
$label = if ($signed) { 'signed' } else { 'UNSIGNED' }
$file = "HomeTelly-$name-$code-$($label.ToLower()).apk"

New-Item -ItemType Directory -Force $OutDir | Out-Null
$target = Join-Path $OutDir $file
Copy-Item $apk.FullName $target -Force
$hash = (Get-FileHash $target -Algorithm SHA256).Hash.ToLower()
Set-Content (Join-Path $OutDir 'SHA256SUMS.txt') "$hash  $file`n" -NoNewline

$sdk = $env:ANDROID_HOME
$tools = Join-Path $sdk 'build-tools\36.0.0'
$report = @("File: $file", "SHA-256: $hash", "Signing: $label")
$badging = & (Join-Path $tools 'aapt2.exe') dump badging $target 2>&1 | Select-String "package:|sdkVersion|targetSdkVersion|uses-permission|launchable"
$report += $badging | ForEach-Object { $_.Line }
if ($signed) {
    $verify = & (Join-Path $tools 'apksigner.bat') verify --verbose --print-certs $target 2>&1
    $report += $verify | Where-Object { $_ -notmatch 'WARNING' }
}
Set-Content (Join-Path $OutDir 'IDENTITY.txt') ($report -join "`n")
Write-Output ($report -join "`n")
if (-not $signed) { Write-Warning 'Release APK is unsigned. It is for build verification only.' }
