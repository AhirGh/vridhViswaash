#!/usr/bin/env bash
set -euo pipefail

# Automates Saathi Android debug APK compilation, unit tests, and optional USB install.
# Usage:
#   ./build-apk.sh               # run unit tests + build debug APK
#   ./build-apk.sh --skip-tests  # build debug APK only
#   ./build-apk.sh --install     # run tests, build APK, install & launch via ADB

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_DIR="$ROOT_DIR/android"
APK_PATH="$ANDROID_DIR/app/build/outputs/apk/debug/app-debug.apk"

RUN_TESTS=true
INSTALL_ADB=false

for arg in "$@"; do
  case "$arg" in
    --skip-tests) RUN_TESTS=false ;;
    --install) INSTALL_ADB=true ;;
    -h|--help)
      sed -n '3,8p' "$0" | sed 's/^# \{0,1\}//'
      exit 0
      ;;
    *)
      echo "Unknown option: $arg" >&2
      echo "Run ./build-apk.sh --help for usage." >&2
      exit 1
      ;;
  esac
done

if ! command -v java >/dev/null 2>&1; then
  echo "Error: 'java' not found. Install OpenJDK 17 or 21 first." >&2
  exit 1
fi

SDK_DIR="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
if [ ! -d "$SDK_DIR/platforms" ]; then
  echo "Error: Android SDK not found at '$SDK_DIR'." >&2
  echo "Set ANDROID_HOME or install Android SDK platform 35 into \$HOME/Android/Sdk." >&2
  exit 1
fi
export ANDROID_HOME="$SDK_DIR"

if [ ! -f "$ANDROID_DIR/local.properties" ]; then
  echo "sdk.dir=$SDK_DIR" > "$ANDROID_DIR/local.properties"
  echo "Created android/local.properties -> $SDK_DIR"
fi

cd "$ANDROID_DIR"
[ -x ./gradlew ] || chmod +x ./gradlew

TASKS=()
if [ "$RUN_TESTS" = true ]; then
  TASKS+=("testDebugUnitTest")
fi
TASKS+=("assembleDebug")

echo "==> Running Gradle: ${TASKS[*]} --no-daemon"
./gradlew "${TASKS[@]}" --no-daemon

if [ ! -f "$APK_PATH" ]; then
  echo "Error: Expected APK not found at $APK_PATH" >&2
  exit 1
fi

SIZE="$(du -h "$APK_PATH" | cut -f1)"
echo ""
echo "==> APK ready ($SIZE): $APK_PATH"

if [ "$INSTALL_ADB" = true ]; then
  ADB_BIN="$(command -v adb || true)"
  if [ -z "$ADB_BIN" ] && [ -x "$SDK_DIR/platform-tools/adb" ]; then
    ADB_BIN="$SDK_DIR/platform-tools/adb"
  fi
  if [ -z "$ADB_BIN" ]; then
    echo "Error: 'adb' not found in PATH or $SDK_DIR/platform-tools." >&2
    exit 1
  fi

  echo "==> Checking connected ADB devices..."
  DEVICE_COUNT="$("$ADB_BIN" devices | awk 'NR>1 && $2=="device" {count++} END {print count+0}')"
  if [ "$DEVICE_COUNT" -eq 0 ]; then
    echo "Error: No authorized Android device/emulator found." >&2
    echo "Connect USB with Debugging enabled (or start emulator) and re-run." >&2
    exit 1
  fi

  echo "==> Installing APK via $ADB_BIN..."
  "$ADB_BIN" install -r "$APK_PATH"
  "$ADB_BIN" reverse tcp:8787 tcp:8787 || true
  "$ADB_BIN" shell am start -n app.saathi.elder/.MainActivity
  echo "==> Installed and launched app.saathi.elder."
fi
