@echo off
setlocal
set "APP_HOME=%~dp0"
if "%APP_HOME%"=="" set "APP_HOME=."
set "CLASSPATH=%APP_HOME%gradle\wrapper\gradle-wrapper.jar"
java %JAVA_OPTS% %GRADLE_OPTS% -Dorg.gradle.appname=gradlew -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
exit /b %ERRORLEVEL%
