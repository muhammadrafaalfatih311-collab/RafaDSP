#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"

if ! command -v java >/dev/null 2>&1; then
  echo "Error: JDK 17 or newer is required." >&2
  exit 1
fi
if [ ! -f ./gradlew ]; then
  echo "Error: Gradle wrapper is missing." >&2
  exit 1
fi
if [ -z "${ANDROID_SDK_ROOT:-}${ANDROID_HOME:-}" ] && [ ! -f local.properties ]; then
  echo "Error: Set ANDROID_SDK_ROOT or ANDROID_HOME to your Android SDK." >&2
  exit 1
fi

chmod +x ./gradlew
exec ./gradlew assembleDebug
