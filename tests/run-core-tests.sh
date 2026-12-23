#!/bin/sh
# Offline JVM tests. Run from any path with: sh tests/run-core-tests.sh.
# android-json is TEST ONLY and never packaged in the app. If not cached, supply
# ANDROID_JSON_JAR pointing to com.vaadin.external.google:android-json:0.0.20131108.vaadin1
# (SHA256 dfb7bae2f404cfe0b72b4d23944698cb716b7665171812a0a4d0f5926c0fac79).
set -eu
root="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
out="${OUT_DIR:-$root/build/core_tests}"
src="$root/src/main/java/com/weeknotch/app"
json="${ANDROID_JSON_JAR:-$out/android-json-test.jar}"
mkdir -p "$out/engine" "$out/store"
compile() {
    if command -v javac >/dev/null 2>&1; then javac "$@";
    else java -m jdk.compiler/com.sun.tools.javac.Main "$@"; fi
}
compile -encoding UTF-8 -source 8 -target 8 -Xlint:-options -d "$out/engine" \
    "$src/ScheduleEngine.java" "$root/tests/ScheduleEngineTest.java"
java -cp "$out/engine" com.weeknotch.app.ScheduleEngineTest
compile -encoding UTF-8 -source 8 -target 8 -Xlint:-options -d "$out/engine" "$src/DockMetrics.java" "$root/tests/DockMetricsTest.java"
java -cp "$out/engine" com.weeknotch.app.DockMetricsTest
compile -encoding UTF-8 -source 8 -target 8 -Xlint:-options -d "$out/engine" "$src/FoldMotion.java" "$root/tests/FoldMotionTest.java"
java -cp "$out/engine" com.weeknotch.app.FoldMotionTest
if [ ! -f "$json" ]; then
    printf '%s\n' 'Storage tests require test-only android-json. Set ANDROID_JSON_JAR (see script header).' >&2
    exit 2
fi
compile -encoding UTF-8 -source 8 -target 8 -Xlint:-options -cp "$json:$out/engine" -d "$out/store" \
    "$root/tests/host_stubs/android/content/"*.java "$src/ScheduleStore.java" "$src/SubjectStore.java" "$src/AppearancePrefs.java" \
    "$root/tests/ScheduleStoreTest.java" "$root/tests/SubjectStoreTest.java" "$root/tests/AppearancePrefsTest.java"
java -cp "$out/store:$out/engine:$json" com.weeknotch.app.ScheduleStoreTest
java -cp "$out/store:$out/engine:$json" com.weeknotch.app.SubjectStoreTest
java -cp "$out/store:$out/engine:$json" com.weeknotch.app.AppearancePrefsTest
