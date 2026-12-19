# Runs Gradle for the Android app with the current process environment only.
# JAVA_HOME (JDK 17) and ANDROID_HOME (SDK with platform 36, build-tools 36.0.0) are used when set.
# If either is missing, tools\local-env.ps1 (ignored by Git, see local-env.example.ps1) is loaded,
# then common install locations are tried. Nothing global is modified.
param([string[]]$Tasks = @('testDebugUnitTest','assembleDebug'), [switch]$Online)
$ErrorActionPreference = 'Stop'

function Test-Jdk($p) { $p -and (Test-Path (Join-Path $p 'bin\javac.exe')) }
function Test-Sdk($p) { $p -and (Test-Path (Join-Path $p 'platforms\android-36\android.jar')) }

$local = Join-Path $PSScriptRoot 'local-env.ps1'
if (-not ((Test-Jdk $env:JAVA_HOME) -and (Test-Sdk $env:ANDROID_HOME)) -and (Test-Path $local)) { . $local }

if (-not (Test-Jdk $env:JAVA_HOME)) {
    $candidates = @($env:JDK_17_HOME)
    $candidates += Get-ChildItem "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Java" -Directory -ErrorAction SilentlyContinue |
        ForEach-Object FullName
    $candidates += "$env:ProgramFiles\Android\Android Studio\jbr"
    $env:JAVA_HOME = $candidates | Where-Object { Test-Jdk $_ } | Select-Object -First 1
}
if (-not (Test-Sdk $env:ANDROID_HOME)) {
    $candidates = @($env:ANDROID_SDK_ROOT, "$env:LOCALAPPDATA\Android\Sdk")
    $env:ANDROID_HOME = $candidates | Where-Object { Test-Sdk $_ } | Select-Object -First 1
}
if (-not (Test-Jdk $env:JAVA_HOME)) { throw 'Set JAVA_HOME to a JDK 17 installation.' }
if (-not (Test-Sdk $env:ANDROID_HOME)) { throw 'Set ANDROID_HOME to an Android SDK containing platform 36 and build-tools 36.0.0.' }

Push-Location (Join-Path $PSScriptRoot '..\app')
try {
    $arguments = @($Tasks) + $(if ($Online) { @() } else { @('--offline') })
    & .\gradlew.bat @arguments
    exit $LASTEXITCODE
} finally { Pop-Location }
