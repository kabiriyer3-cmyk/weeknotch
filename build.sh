#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

SDK="${WN_ANDROID_JAR:-$PWD/toolchain/android-35/android.jar}"
TOOLS="${WN_BUILD_TOOLS:-$PWD/toolchain/android-15}"
BUILD="$PWD/build"
DIST="$PWD/dist"
SIGNING="${WN_SIGNING_DIR:-$PWD/signing}"
MANIFEST=src/main/AndroidManifest.xml
# aapt2 takes both version fields directly from the manifest.
version=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$MANIFEST")
[[ $version =~ ^[0-9][0-9A-Za-z._-]*$ ]] || { echo 'Invalid versionName' >&2; exit 1; }
APK="$DIST/Weeknotch-$version.apk"
[[ -f "$SDK" && -x "$TOOLS/aapt2" ]] || { echo 'Android SDK not found. See README.md.' >&2; exit 1; }
[[ -s "$SIGNING/weeknotch.jks" && -s "$SIGNING/key-pass.txt" ]] || { echo 'Missing signing files. See README.md.' >&2; exit 1; }

mkdir -p "$BUILD" "$DIST"
rm -rf "$BUILD/classes" "$BUILD/dex" "$BUILD/gen"
mkdir -p "$BUILD/classes" "$BUILD/dex" "$BUILD/gen"
"$TOOLS/aapt2" compile --dir src/main/res -o "$BUILD/resources.zip"
args=()
if [[ -d src/main/assets ]]; then args+=(-A src/main/assets); fi
"$TOOLS/aapt2" link -I "$SDK" --manifest "$MANIFEST" --custom-package com.weeknotch.app \
  --java "$BUILD/gen" "${args[@]}" -o "$BUILD/resources.apk" "$BUILD/resources.zip"
find src/main/java build/gen -type f -name '*.java' -print > "$BUILD/java-sources.txt"
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -encoding UTF-8 \
  -bootclasspath "$TOOLS/core-lambda-stubs.jar:$SDK" -classpath "$SDK" \
  -d "$BUILD/classes" @"$BUILD/java-sources.txt"
mapfile -d '' -t classes < <(find "$BUILD/classes" -type f -name '*.class' -print0)
"$TOOLS/d8" --lib "$SDK" --min-api 26 --output "$BUILD/dex" "${classes[@]}"
cp "$BUILD/resources.apk" "$BUILD/unaligned.apk"
(cd "$BUILD/dex" && zip -q "$BUILD/unaligned.apk" classes*.dex)
"$TOOLS/zipalign" -f -p 4 "$BUILD/unaligned.apk" "$BUILD/aligned.apk"
WN_KEY_PASS="$(<"$SIGNING/key-pass.txt")" "$TOOLS/apksigner" sign \
  --ks "$SIGNING/weeknotch.jks" --ks-key-alias weeknotch \
  --ks-pass env:WN_KEY_PASS --key-pass env:WN_KEY_PASS \
  --out "$APK" "$BUILD/aligned.apk"
"$TOOLS/apksigner" verify --verbose --print-certs "$APK"
"$TOOLS/zipalign" -c -p 4 "$APK"
"$TOOLS/aapt" dump badging "$APK" > "$BUILD/badging.txt"
sed -n '1,10p' "$BUILD/badging.txt"
unzip -t "$APK" | tail -1
(cd "$DIST" && sha256sum "${APK##*/}" | tee "${APK##*/}.sha256")
