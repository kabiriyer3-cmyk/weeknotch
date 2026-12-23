#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="$PWD/toolchain/android-35/android.jar"; TOOLS="$PWD/toolchain/android-15"; BUILD="$PWD/build"; DIST="$PWD/dist"
mkdir -p "$BUILD" "$DIST"; rm -rf "$BUILD/classes" "$BUILD/dex" "$BUILD/gen"; mkdir -p "$BUILD/classes" "$BUILD/dex" "$BUILD/gen"
"$TOOLS/aapt2" compile --dir src/main/res -o "$BUILD/resources.zip"
args=(); if [[ -d src/main/assets ]]; then args+=(-A src/main/assets); fi
"$TOOLS/aapt2" link -I "$SDK" --manifest src/main/AndroidManifest.xml --custom-package com.weeknotch.app --java "$BUILD/gen" --min-sdk-version 26 --target-sdk-version 35 --version-code 20 --version-name 1.3.2 "${args[@]}" -o "$BUILD/resources.apk" "$BUILD/resources.zip"
find src/main/java "$BUILD/gen" -type f -name '*.java' -print > "$BUILD/java-sources.txt"
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -encoding UTF-8 -bootclasspath "$TOOLS/core-lambda-stubs.jar:$SDK" -classpath "$SDK" -d "$BUILD/classes" @"$BUILD/java-sources.txt"
find "$BUILD/classes" -type f -name '*.class' -print0 | xargs -0 "$TOOLS/d8" --lib "$SDK" --min-api 26 --output "$BUILD/dex"
cp "$BUILD/resources.apk" "$BUILD/unaligned.apk"; (cd "$BUILD/dex" && zip -q "$BUILD/unaligned.apk" classes*.dex)
"$TOOLS/zipalign" -f -p 4 "$BUILD/unaligned.apk" "$BUILD/aligned.apk"
WN_KEY_PASS=$(cat signing/key-pass.txt); export WN_KEY_PASS
"$TOOLS/apksigner" sign --ks signing/weeknotch.jks --ks-key-alias weeknotch --ks-pass env:WN_KEY_PASS --key-pass env:WN_KEY_PASS --out "$DIST/Weeknotch-1.3.2.apk" "$BUILD/aligned.apk"
unset WN_KEY_PASS
"$TOOLS/apksigner" verify --verbose --print-certs "$DIST/Weeknotch-1.3.2.apk"; "$TOOLS/zipalign" -c -p 4 "$DIST/Weeknotch-1.3.2.apk"
"$TOOLS/aapt" dump badging "$DIST/Weeknotch-1.3.2.apk" > "$BUILD/badging.txt"; sed -n '1,60p' "$BUILD/badging.txt"
unzip -t "$DIST/Weeknotch-1.3.2.apk" | tail -1; sha256sum "$DIST/Weeknotch-1.3.2.apk"
