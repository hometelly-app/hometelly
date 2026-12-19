param([ValidatePattern('^[a-zA-Z0-9._:\[\]-]+$')][string]$Device)
$ErrorActionPreference = 'Stop'
if (!$Device) { throw 'Specify -Device with the serial from adb devices.' }
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
if (!$env:ANDROID_HOME -or !(Test-Path -LiteralPath $adb)) { throw 'Set ANDROID_HOME and install Platform Tools.' }
$state = & $adb -s $Device get-state
if ($LASTEXITCODE -ne 0 -or $state -ne 'device') { throw 'Check device serial and TV authorization.' }
$apk = Join-Path $PSScriptRoot '..\app\mobile\build\outputs\apk\debug\mobile-debug.apk'
if (!(Test-Path -LiteralPath $apk -PathType Leaf)) { throw 'Build the debug APK first.' }
& $adb -s $Device install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'Installation failed. Check signer and version. Keep existing data.' }
