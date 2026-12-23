#!/usr/bin/env bash
# Builds test-only classes/resources from the real Weeknotch source. No app signing or device is needed.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CACHE="${WN_QA_CACHE:-${XDG_CACHE_HOME:-$HOME/.cache}/weeknotch-android-qa}"
SDKROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
ANDROID_JAR="${WN_ANDROID_JAR:-$ROOT/toolchain/android-35/android.jar}"
BUILD_TOOLS="${WN_BUILD_TOOLS:-$ROOT/toolchain/android-15}"
if [[ ! -f "$ANDROID_JAR" && -n "$SDKROOT" ]];then ANDROID_JAR="$SDKROOT/platforms/android-35/android.jar";fi
if [[ ! -x "$BUILD_TOOLS/aapt2" && -n "$SDKROOT" ]];then BUILD_TOOLS="$(find "$SDKROOT/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)";fi
[[ -f "$ANDROID_JAR" && -x "$BUILD_TOOLS/aapt2" ]] || { echo "Install Android SDK platform 35 and build-tools, or set WN_ANDROID_JAR and WN_BUILD_TOOLS." >&2; exit 2; }
APIS="${WN_QA_APIS:-35}";case "$APIS" in 35|32|32,35|35,32);; *) echo 'WN_QA_APIS must be 35, 32, or 32,35' >&2;exit 2;;esac
DEPS="$CACHE/deps"; SDKS="$CACHE/sdks"; mkdir -p "$DEPS" "$SDKS"; TMP="$(mktemp -d "$CACHE/run.XXXXXXXX")";trap 'rm -rf "$TMP"' EXIT
[[ ! -f "$DEPS/robolectric-4.15.1.jar" ]] && {
 MVN="${MVN:-mvn}"; "$MVN" -B --no-transfer-progress -f "$ROOT/qa/android/pom.xml" org.apache.maven.plugins:maven-dependency-plugin:3.7.1:copy-dependencies -DoutputDirectory="$DEPS";
}
for aar in "$DEPS"/*.aar;do f="$DEPS/$(basename "$aar" .aar)-classes.jar";[[ -s "$f" ]] || unzip -p "$aar" classes.jar > "$f";done
fetch_android() { local ver="$1" digest="$2" name="android-all-instrumented-$1.jar"; local dest="$SDKS/$name";
 if [[ ! -s "$dest" ]];then curl --fail --location --retry 2 -o "$TMP/$name" "https://repo.maven.apache.org/maven2/org/robolectric/android-all-instrumented/$ver/$name"; mv "$TMP/$name" "$dest";fi
 echo "$digest  $dest" | sha256sum --check --status || { echo "Invalid Android dependency checksum for $dest" >&2;exit 2; }
}
# Compile and resources are API 35 even when running API 32.
fetch_android 15-robolectric-12650502-i7 33c2d7cc4186d4605269d5d411fa1818972c5b30a9f70bfbbd3d430b076af52f
if [[ "$APIS" == *32* ]];then fetch_android 12.1-robolectric-8229987-i7 4bcf8fde62de31d0c6d6b98bd667abc9da526d46848d31284b5238ca6192c3ca; fi
CLASSES="$TMP/classes";GEN="$TMP/gen";mkdir -p "$CLASSES/com/android/tools" "$GEN"
"$BUILD_TOOLS/aapt2" compile --dir "$ROOT/src/main/res" -o "$TMP/res.zip"
ASSET=();if [[ -d "$ROOT/src/main/assets" ]];then ASSET=(-A "$ROOT/src/main/assets");fi
"$BUILD_TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest "$ROOT/src/main/AndroidManifest.xml" --custom-package com.weeknotch.app --java "$GEN" "${ASSET[@]}" -o "$TMP/res.apk" "$TMP/res.zip"
cat > "$CLASSES/com/android/tools/test_config.properties" <<EOF
android_resource_apk=$TMP/res.apk
android_merged_manifest=$ROOT/src/main/AndroidManifest.xml
android_merged_resources=$ROOT/src/main/res
android_custom_package=com.weeknotch.glass
EOF
find "$ROOT/src/main/java" "$GEN" -name '*.java' -print > "$TMP/source-list"
JAVAC=(java -m jdk.compiler/com.sun.tools.javac.Main)
"${JAVAC[@]}" -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$BUILD_TOOLS/core-lambda-stubs.jar:$ANDROID_JAR" -d "$CLASSES" @"$TMP/source-list"
CP="$CLASSES";for jar in "$DEPS"/*.jar;do CP="$CP:$jar";done
"${JAVAC[@]}" -encoding UTF-8 -classpath "$CP:$ANDROID_JAR" -d "$CLASSES" "$ROOT/qa/android/GlassInteractionTest.java" "$ROOT/qa/android/DockGeometryTest.java" "$ROOT/qa/android/SubjectPlannerFlowTest.java" "$ROOT/qa/android/HeldSwitchGeometryTest.java" "$ROOT/qa/android/AppearanceFlowTest.java" "$ROOT/qa/android/SubjectShelfVisualTest.java" "$ROOT/qa/android/InAppChromeVisualTest.java" "$ROOT/qa/android/NavGlyphFamilyTest.java" "$ROOT/qa/android/NeutralPlannerVisualTest.java" "$ROOT/qa/android/ContextSelectorVisualTest.java" "$ROOT/qa/android/DockCollisionTest.java" "$ROOT/qa/android/ConnectedQuickAddTest.java" "$ROOT/qa/android/DockOpticalSequenceTest.java" "$ROOT/qa/android/PlannerMotionTest.java" "$ROOT/qa/android/PageMotionTest.java"
EXTRA=();if [[ -n "${WN_QA_PNG_DIR:-}" ]];then EXTRA=("-DWN_QA_PNG_DIR=$WN_QA_PNG_DIR");fi
java -Xmx1200m -DWN_QA_BASELINE_ONLY="${WN_QA_BASELINE_ONLY:-false}" -ea -Djava.awt.headless=true -Drobolectric.dependency.dir="$SDKS" -Drobolectric.enabledSdks="$APIS" "${EXTRA[@]}" -cp "$CLASSES:$DEPS/*:$SDKS/android-all-instrumented-15-robolectric-12650502-i7.jar" org.junit.runner.JUnitCore ${WN_QA_SUITE:-com.weeknotch.app.GlassInteractionTest com.weeknotch.app.DockGeometryTest com.weeknotch.app.SubjectPlannerFlowTest com.weeknotch.app.HeldSwitchGeometryTest com.weeknotch.app.AppearanceFlowTest com.weeknotch.app.SubjectShelfVisualTest com.weeknotch.app.InAppChromeVisualTest com.weeknotch.app.NavGlyphFamilyTest com.weeknotch.app.NeutralPlannerVisualTest com.weeknotch.app.ContextSelectorVisualTest com.weeknotch.app.DockCollisionTest com.weeknotch.app.ConnectedQuickAddTest com.weeknotch.app.PageMotionTest com.weeknotch.app.PlannerMotionTest com.weeknotch.app.DockOpticalSequenceTest}

