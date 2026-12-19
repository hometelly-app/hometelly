@echo off
rem Builds and tests the Android app. Uses JAVA_HOME and ANDROID_HOME when set;
rem otherwise tools\Invoke-Gradle.ps1 looks in common install locations.
setlocal
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0Invoke-Gradle.ps1" %*
if errorlevel 1 exit /b 1
certutil -hashfile "%~dp0..\app\mobile\build\outputs\apk\debug\mobile-debug.apk" SHA256
