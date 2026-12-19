@echo off
setlocal
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
  echo Error: Java is not installed or is not on PATH. Install JDK 17 or newer. 1>&2
  exit /b 1
)

set "JAVA_VERSION="
for /f "tokens=3" %%V in ('java -version 2^>^&1 ^| findstr /i "version"') do set "JAVA_VERSION=%%~V"
if not defined JAVA_VERSION (
  echo Error: Could not determine the Java version. Install JDK 17 or newer. 1>&2
  exit /b 1
)

for /f "tokens=1 delims=." %%M in ("%JAVA_VERSION%") do set "JAVA_MAJOR=%%M"
if "%JAVA_MAJOR%"=="1" (
  for /f "tokens=2 delims=." %%M in ("%JAVA_VERSION%") do set "JAVA_MAJOR=%%M"
)
if %JAVA_MAJOR% LSS 17 (
  echo Error: Java 17 or newer is required; found Java %JAVA_VERSION%. 1>&2
  exit /b 1
)

if not exist "gradlew.bat" (
  echo Error: gradlew.bat is missing. This repository does not currently contain an Android/Gradle project. 1>&2
  exit /b 1
)

if not defined ANDROID_SDK_ROOT if not defined ANDROID_HOME if not exist "local.properties" (
  echo Error: Android SDK is not configured. Set ANDROID_SDK_ROOT or ANDROID_HOME, or create local.properties. 1>&2
  exit /b 1
)

call gradlew.bat assembleDebug
exit /b %ERRORLEVEL%
