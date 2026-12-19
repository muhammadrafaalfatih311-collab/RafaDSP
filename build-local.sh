#!/usr/bin/env sh
set -eu

cd "$(dirname "$0")"

if ! command -v java >/dev/null 2>&1; then
  echo "Error: Java is not installed or is not on PATH. Install JDK 17 or newer." >&2
  exit 1
fi

java_version=$(java -version 2>&1 | awk -F '"' '/version/ { print $2; exit }')
java_major=$(printf '%s\n' "$java_version" | awk -F. '{ if ($1 == 1) print $2; else print $1 }')
case "$java_major" in
  ''|*[!0-9]*)
    echo "Error: Could not determine the Java version. Install JDK 17 or newer." >&2
    exit 1
    ;;
esac
if [ "$java_major" -lt 17 ]; then
  echo "Error: Java 17 or newer is required; found Java $java_version." >&2
  exit 1
fi

if [ ! -f ./gradlew ]; then
  echo "Error: ./gradlew is missing. This repository does not currently contain an Android/Gradle project." >&2
  exit 1
fi

if [ -z "${ANDROID_SDK_ROOT:-}${ANDROID_HOME:-}" ] && [ ! -f local.properties ]; then
  echo "Error: Android SDK is not configured. Set ANDROID_SDK_ROOT or ANDROID_HOME, or create local.properties." >&2
  exit 1
fi

chmod +x ./gradlew
exec ./gradlew assembleDebug
