$ErrorActionPreference = 'Stop'
$app = Join-Path $PSScriptRoot '..\app'
if (!$env:JAVA_HOME -or !$env:ANDROID_HOME) { throw 'Set JAVA_HOME to JDK 17 and ANDROID_HOME to the SDK.' }
foreach ($file in @("$env:JAVA_HOME\bin\javac.exe","$env:ANDROID_HOME\platforms\android-36\android.jar","$env:ANDROID_HOME\build-tools\36.0.0\aapt2.exe","$app\gradlew.bat","$app\gradle\wrapper\gradle-wrapper.jar","$app\settings.gradle")) {
    if (!(Test-Path -LiteralPath $file -PathType Leaf)) { throw "Missing $file. See README.md." }
}
$version = & "$env:JAVA_HOME\bin\javac.exe" -version
if ($LASTEXITCODE -ne 0 -or $version -notmatch '^javac 17(\.|$)') { throw 'Select JDK 17.' }
Write-Output 'Local prerequisites found. Downloads and compilation remain unchecked.'
