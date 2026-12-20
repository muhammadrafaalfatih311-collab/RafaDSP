@echo off
setlocal
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
  echo Error: JDK 17 or newer is required. 1>&2
  exit /b 1
)
if not exist "gradlew.bat" (
  echo Error: Gradle wrapper is missing. 1>&2
  exit /b 1
)
if not defined ANDROID_SDK_ROOT if not defined ANDROID_HOME if not exist "local.properties" (
  echo Error: Set ANDROID_SDK_ROOT or ANDROID_HOME to your Android SDK. 1>&2
  exit /b 1
)

call gradlew.bat assembleDebug
exit /b %ERRORLEVEL%
