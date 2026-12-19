param([Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9._:\[\]-]+$')][string]$Device,
      [string]$ExpectedName,
      [int]$ExpectedCode)
$ErrorActionPreference = 'Stop'
# Default to the version declared in app/mobile/build.gradle.
$gradle = Get-Content (Join-Path $PSScriptRoot '..\app\mobile\build.gradle') -Raw
if (!$ExpectedName) { $ExpectedName = [regex]::Match($gradle, "versionName '([^']+)'").Groups[1].Value }
if (!$ExpectedCode) { $ExpectedCode = [int][regex]::Match($gradle, 'versionCode (\d+)').Groups[1].Value }
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
$package = & $adb -s $Device shell dumpsys package tv.home.live
if ($LASTEXITCODE -ne 0 -or !($package -match ('versionName='+[regex]::Escape($ExpectedName)+'\s*$')) -or !($package -match ('versionCode='+$ExpectedCode+'\b'))) {
    throw "Expected installed HomeTelly $ExpectedName ($ExpectedCode)."
}
$launch = & $adb -s $Device shell am start -S -W -n tv.home.live/.MainActivity
if ($LASTEXITCODE -ne 0 -or !($launch -match '^Status: ok')) { throw 'Cold launch failed.' }
Start-Sleep -Seconds 5
$activities = & $adb -s $Device shell dumpsys activity activities
if ($LASTEXITCODE -ne 0 -or !($activities -match 'ResumedActivity.*tv\.home\.live/(tv\.home\.live)?\.MainActivity\b')) {
    throw 'Could not confirm MainActivity resumed after five seconds.'
}
Write-Output 'MainActivity resumed at five seconds. Check full screen and playback manually.'
