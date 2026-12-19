# Copy to tools\local-env.ps1 (ignored by Git) and edit. Loaded by Invoke-Gradle.ps1 only when
# JAVA_HOME or ANDROID_HOME are not already valid. Affects the current process only.
$env:JAVA_HOME    = 'C:\Path\To\jdk-17'
$env:ANDROID_HOME = 'C:\Path\To\Android\Sdk'
# Optional: keep the Gradle cache elsewhere.
# $env:GRADLE_USER_HOME = 'D:\cache\gradle'
