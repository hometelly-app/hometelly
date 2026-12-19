$ErrorActionPreference = 'Stop'
& "$PSScriptRoot\Test-DevelopmentEnvironment.ps1"
Push-Location "$PSScriptRoot\..\app"
try {
    & .\gradlew.bat --version
    if ($LASTEXITCODE -ne 0) { throw 'Gradle wrapper failed. Check network and JDK.' }
    & .\gradlew.bat testDebugUnitTest
    if ($LASTEXITCODE -ne 0) { throw 'Gradle failed. Review the first error above.' }
    
} finally { Pop-Location }
