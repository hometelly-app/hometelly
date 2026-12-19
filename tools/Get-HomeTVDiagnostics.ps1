param([ValidatePattern('^[a-zA-Z0-9._:\[\]-]+$')][string]$Device)
$ErrorActionPreference = 'Stop'
if (!$Device) { throw 'Specify -Device with the serial from adb devices.' }
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
if (!$env:ANDROID_HOME -or !(Test-Path -LiteralPath $adb)) { throw 'Set ANDROID_HOME and install Platform Tools.' }
$state = & $adb -s $Device get-state
if ($LASTEXITCODE -ne 0 -or $state -ne 'device') { throw 'Check device serial and TV authorization.' }
& $adb -s $Device shell getprop ro.build.version.release
if ($LASTEXITCODE -ne 0) { throw 'Android version query failed.' }
$info = & $adb -s $Device shell dumpsys package tv.home.live
if ($LASTEXITCODE -ne 0 -or !($info -match 'versionName=')) { throw 'HomeTelly package information unavailable.' }
$info | Select-String "versionName=|versionCode="

# Export from the TV Diagnostics panel into Downloads before collecting.
& $adb -s $Device pull /sdcard/Download/HomeTelly.txt (Join-Path $PWD ("HomeTelly-"+(Get-Date -Format yyyyMMdd-HHmmss)+".txt"))
if ($LASTEXITCODE -ne 0) { throw 'Select Diagnostics on TV, press OK and save HomeTelly.txt to Downloads.' }