@echo off
setlocal
set "J=java.exe"
if defined JAVA_HOME set "J=%JAVA_HOME%\bin\java.exe"
"%J%" -classpath "%~dp0gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain %*
exit /b %errorlevel%