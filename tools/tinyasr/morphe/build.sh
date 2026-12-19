#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Build the local MPP from unmodified upstream dependencies, without an APK or private key.
set -euo pipefail
export LC_ALL=C.UTF-8 PYTHONDONTWRITEBYTECODE=1
D=$(cd "$(dirname "$0")/.." && pwd)
ROOT=$(cd "$D/../.." && pwd)
A=$(realpath "$TINYASR")
SDK=$ANDROID_HOME
API="$SDK/platforms/android-34/android.jar"
NDK="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
B="$BUILD_TOOLS"
P="$ROOT/tools/patcher.jar"
ASM=$(realpath "$ASM_JAR")
R8=$(realpath "$R8_JAR")
# scripts/build.sh exported the two pinned trees using isolated indexes.
[[ $(sha256sum "$P" | cut -d' ' -f1) == 82a0df2ff881d83d5ca8b4f9a6ce196bd4ac3b87ff147fe37845c296b436806c ]]
[[ $(sha256sum "$ROOT/patches/PixelBoard.mpp" | cut -d' ' -f1) == b38e919a4430ebd4e47b04c694817ffffe1314f7fe91062fe8a4fc17aa425026 ]]
[[ $(sha256sum "$ASM" | cut -d' ' -f1) == 8cadd43ac5eb6d09de05faecca38b917a040bb9139c7edeb4cc81c740b713281 ]]
[[ $(sha256sum "$R8" | cut -d' ' -f1) == 1b6a1ae2e088c7821256c71e1e5df7b0d0b1e4ed397bede779bfe116754895ac ]]
OUT="$ROOT/output/TembrBoard-1.4.1-tb9.1.mpp"
mkdir -p "$ROOT/output"
W=$(mktemp -d)
trap 'rm -rf -- "$W"' EXIT
mkdir "$W"/{classes,dex,tools,generated,add,android}
source "$D/compile-runtime.sh"
javac --release 17 -encoding UTF-8 -cp "$ASM:$P" -d "$W/tools" "$D/morphe/Registry.java" "$D/BuildExtension.java"
export TB_ASM="$ASM" TB_PATCHER="$P"
python3 "$D/morphe/bundle.py" stage "$W" "$A"
javac --release 17 -encoding UTF-8 -cp "$P:$W/base.jar" -d "$W/add" "$W"/generated/*.java "$D/morphe/TembrBoard.java"
python3 "$D/morphe/bundle.py" classes "$W" "$A"
java -cp "$R8" com.android.tools.r8.D8 --min-api 26 --lib "$API" --classpath "$P" --output "$W/android" "$W/all.jar"
python3 "$D/morphe/bundle.py" finish "$W" "$A"
cp "$W/final.mpp" "$OUT"
sha256sum "$OUT"
