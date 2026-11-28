#!/usr/bin/env bash
set -euo pipefail

ARTIFACT_DIR="${1:?Usage: package-qubevm-engine.sh <extracted-artifact-dir>}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APP_JNI="$ROOT/app/src/main/jniLibs/arm64-v8a"
APP_ROMS="$ROOT/app/src/main/assets/roms"

LIB_SOURCE="$(find "$ARTIFACT_DIR" -type d -path '*/qube-android-lib/src/main/jniLibs/arm64-v8a' -print -quit)"
QEMU_SOURCE="$(find "$ARTIFACT_DIR" -type d -path '*/qube-android-x86/src/main/jniLibs/arm64-v8a' -print -quit)"
ROM_SOURCE="$(find "$ARTIFACT_DIR" -type d -path '*/qube-android-x86/src/main/assets/roms' -print -quit)"

for path in "$LIB_SOURCE" "$QEMU_SOURCE" "$ROM_SOURCE"; do
  if [[ -z "$path" || ! -d "$path" ]]; then
    echo "Required QubeVM engine artifact directory is missing: $path" >&2
    exit 2
  fi
done

mkdir -p "$APP_JNI" "$APP_ROMS"
cp -av "$LIB_SOURCE"/*.so "$APP_JNI/"
cp -av "$QEMU_SOURCE"/libqemu-system-x86_64.so "$APP_JNI/"
# Only x86 guest firmware is required here. Exclude the two 64 MiB ARM
# firmware images to avoid wasting tablet storage on an unused guest target.
cp -a "$ROM_SOURCE"/. "$APP_ROMS"/
rm -f "$APP_ROMS/QUBE_ARM_EFI.fd" "$APP_ROMS/QUBE_ARM_VARS.fd"

test -s "$APP_JNI/libqemu-system-x86_64.so"
test -s "$APP_JNI/libqube.so"
test -s "$APP_JNI/libcompat-qube.so"
test -s "$APP_ROMS/QUBE_x86_EFI.fd"
test -s "$APP_ROMS/QUBE_x86_VARS.fd"

echo "QubeVM ARM64 host / x86_64 guest engine staged for Android packaging."
du -h "$APP_JNI"/*.so "$APP_ROMS/QUBE_x86_EFI.fd" "$APP_ROMS/QUBE_x86_VARS.fd"
