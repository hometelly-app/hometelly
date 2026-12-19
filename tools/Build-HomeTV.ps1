$ErrorActionPreference = 'Stop'
# Builds and tests the debug APK. Uses JAVA_HOME/ANDROID_HOME when set, else searches common locations.
& "$PSScriptRoot\Invoke-Gradle.ps1"
if ($LASTEXITCODE -ne 0) { throw 'Gradle failed. Review the first error above.' }
Get-FileHash (Join-Path $PSScriptRoot '..\app\mobile\build\outputs\apk\debug\mobile-debug.apk') -Algorithm SHA256

