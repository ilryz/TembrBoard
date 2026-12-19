#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Build from immutable upstream Git objects. Never modify a user's checkout.
set -euo pipefail
export LC_ALL=C.UTF-8
ROOT=$(cd "$(dirname "$0")/.." && pwd)
export ANDROID_HOME=${ANDROID_HOME:-"$HOME/Android/Sdk"}
export ANDROID_NDK_HOME=${ANDROID_NDK_HOME:-"$ANDROID_HOME/ndk/28.2.13676358"}
export BUILD_TOOLS=${BUILD_TOOLS:-"$ANDROID_HOME/build-tools/35.0.0"}
for file in "$ANDROID_HOME/platforms/android-34/android.jar" "$BUILD_TOOLS/d8" \
    "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android29-clang"; do
    [[ -f "$file" ]] || { echo "Missing $file. See BUILD.md." >&2; exit 1; }
done
for command in python3 git cargo rustc java javac sha256sum; do
    command -v "$command" >/dev/null || { echo "Missing $command" >&2; exit 1; }
done
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
base="$tmp/PixelBoard"
asr="$tmp/tinyasr"
mkdir "$base" "$asr"

# Only export the required files from the pinned commits. No APK, no signing key.
extract() {
    local src=$1 url=$2 ref=$3 dst=$4
    shift 4
    if [[ -z "$src" ]]; then
        src="$dst.git"
        git init -q "$src"
        git -C "$src" remote add origin "$url"
        git -C "$src" config remote.origin.promisor true
        git -C "$src" config remote.origin.partialclonefilter blob:none
        git -C "$src" fetch -q --no-tags --filter=blob:none --depth=1 origin "$ref"
    fi
    # Older Git versions prefetch every model when archiving a partial clone.
    # An isolated index limits both checkout and prefetch to the allowlist.
    local index="$dst.index"
    git -C "$src" ls-tree -rz "$ref" -- "$@" |
        GIT_INDEX_FILE="$index" git -C "$src" update-index -z --index-info
    GIT_INDEX_FILE="$index" git -C "$src" -c core.autocrlf=false checkout-index --all --prefix="$dst/"
}

extract "${PIXELBOARD_DIR:-}" https://github.com/Akshayykadam/PixelBoard.git \
    9b9ea97014d8dc1073dd05d6fff780b566a58d19 "$base" \
    patches/PixelBoard.mpp tools/patcher.jar pixelboard-patches/extensions/extension/src/main/java
extract "${TINYASR:-}" https://github.com/dkaraush/tinyasr.git \
    27a9038d667b49350b529dfcadb45c210f98be75 "$asr" \
    Cargo.toml LICENSE README.md include src models/en-ru-uk.tzf.gz models/silero_vad.onnx.gz

if [[ -z ${ASM_JAR:-} ]]; then
    ASM_JAR="$tmp/asm.jar"
    curl -fsSL --proto '=https' --retry 3 -o "$ASM_JAR" \
        https://repo.maven.apache.org/maven2/org/ow2/asm/asm/9.7.1/asm-9.7.1.jar
fi
if [[ -z ${R8_JAR:-} ]]; then
    R8_JAR="$tmp/r8.jar"
    curl -fsSL --proto '=https' --retry 3 -o "$R8_JAR" \
        https://dl.google.com/dl/android/maven2/com/android/tools/r8/9.6.3/r8-9.6.3.jar
fi
export TINYASR="$asr" ASM_JAR R8_JAR
cp -R "$ROOT/tools/tinyasr" "$base/tools/"
bash "$base/tools/tinyasr/morphe/build.sh"
mkdir -p "$ROOT/output"
out=TembrBoard-1.4.1-tb9.1.mpp
cp "$base/output/$out" "$ROOT/output/$out"
(cd "$ROOT/output" && sha256sum "$out" | tee "$out.sha256")
echo "Built $ROOT/output/$out"
