#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Run editor, language, punctuation and Echo tests without Android or audio files.
set -euo pipefail
D=$(cd "$(dirname "$0")/../tools/tinyasr" && pwd)
OUT=$(mktemp -d)
trap 'rm -rf -- "$OUT"' EXIT
if [[ -z ${JSON_JAR:-} ]]; then
    JSON_JAR="$OUT/json.jar"
    curl -fsSL --proto '=https' --retry 3 -o "$JSON_JAR" \
        https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar
fi
echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $JSON_JAR" | sha256sum -c -
javac --release 11 -encoding UTF-8 -cp "$JSON_JAR" -d "$OUT" \
    "$D"/java/{Transcript,Engine,LiveEditor,EchoSignal,EchoAudio,EchoLabels,ModelCatalog,ModelStore}.java \
    "$D"/test/{StreamTest,LanguageTest}.java
java -cp "$OUT:$JSON_JAR" local.pixelboard.asr.LanguageTest
java -cp "$OUT:$JSON_JAR" local.pixelboard.asr.StreamTest
