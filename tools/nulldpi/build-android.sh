#!/usr/bin/env bash
set -euo pipefail

# Cross-builds this project's NullDPI CLI (cli/) for Android and writes it as
# app/src/main/jniLibs/<abi>/libnulldpi.so. The app exec's it from
# nativeLibraryDir; the .so suffix is what lets Android extract the binary as an
# executable native library.
#
# The sources are the same ones the command-line and desktop builds use, so the
# Android core cannot drift from the shipped CLI.
#
# Usage:
#   ./tools/nulldpi/build-android.sh
#   NULLDPI_SRC=/path/to/nulldpi/cli ./tools/nulldpi/build-android.sh
#
# GO, NULLDPI_SRC and ANDROID_NDK_HOME override the defaults.

cd "$(dirname "$0")/../.."
PROJECT=$PWD
SRC=${NULLDPI_SRC:-$PROJECT/../cli}
GO=${GO:-go}
OUT=$PROJECT/app/src/main/jniLibs
GRADLE_FILE=$PROJECT/app/build.gradle.kts

[ -s "$SRC/main.go" ] || {
    printf 'NullDPI CLI sources not found: %s\n' "$SRC" >&2
    printf 'Point NULLDPI_SRC at the cli directory before running this.\n' >&2
    exit 1
}
command -v "$GO" >/dev/null 2>&1 || {
    printf 'Go toolchain not found: %s\n' "$GO" >&2
    exit 1
}

MIN_SDK=$(sed -nE 's/^[[:space:]]*minSdk = ([0-9]+).*/\1/p' "$GRADLE_FILE")
[[ "$MIN_SDK" =~ ^[0-9]+$ ]] || {
    printf 'Could not read minSdk from %s\n' "$GRADLE_FILE" >&2
    exit 1
}

if [ -z "${ANDROID_NDK_HOME:-}" ]; then
    SDK_DIR=$(sed -nE 's/^sdk\.dir=//p' "$PROJECT/local.properties" 2>/dev/null | tail -n 1)
    SDK_DIR=${SDK_DIR:-${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}}
    [ -n "$SDK_DIR" ] && [ -d "$SDK_DIR/ndk" ] &&
        ANDROID_NDK_HOME=$(find "$SDK_DIR/ndk" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1)
fi
[ -n "${ANDROID_NDK_HOME:-}" ] && [ -d "$ANDROID_NDK_HOME" ] || {
    printf 'No Android NDK found. Set ANDROID_NDK_HOME.\n' >&2
    exit 1
}
TOOLCHAIN="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"

build() {
    local abi=$1 arch=$2 cc=$3 goarm=${4:-}
    printf 'Building NullDPI CLI for %s...\n' "$abi"
    (
        cd "$SRC"
        env CGO_ENABLED=1 GOOS=android GOARCH="$arch" ${goarm:+GOARM=$goarm} \
            CC="$TOOLCHAIN/$cc$MIN_SDK-clang" \
            "$GO" build -trimpath -buildvcs=false -buildmode=pie \
            -ldflags='-s -w -extldflags=-Wl,-z,max-page-size=16384' \
            -o "$OUT/$abi/libnulldpi.so" .
    )
    ls -lh "$OUT/$abi/libnulldpi.so"
}

build armeabi-v7a arm armv7a-linux-androideabi 7
build arm64-v8a arm64 aarch64-linux-android

printf '%s\n' 'Done. libnulldpi.so was built from this project'"'"'s cli/.'
