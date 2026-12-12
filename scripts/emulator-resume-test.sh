#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
set -euo pipefail
export ANDROID_SERIAL=emulator-5554
: "${EXPECTED_API:?Expected emulator API required}"
pkg=io.touchbud.legacyadb.tester
mkdir -p emulator-results
# Preserve the app exception and UI diagnostics on failure, before native ADB restarts.
trap 'rc=$?; if [[ $rc -ne 0 ]]; then timeout 20 adb logcat -d -s LegacyAdbTester:E AndroidRuntime:E >emulator-results/resume-errors.txt 2>&1 || true; cat emulator-results/resume-errors.txt || true; fi' EXIT
timeout 240 adb wait-for-device
for i in $(seq 1 90); do
  if [[ "$(timeout 10 adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi
  sleep 3
done
test "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1
test "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = "$EXPECTED_API"
adb shell getprop ro.build.version.release | tee emulator-results/android-version.txt
adb shell input keyevent 82
adb shell wm size 1080x1920
adb shell wm density 160
adb install android-tester/app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n "$pkg/.MainActivity"
# Use the actual UI button rather than a test-only API that bypasses app startup.
coords=""
for i in $(seq 1 12); do
  # Older system images may report a successful dump to an unavailable SD card.
  # The shell-owned scratch directory does not depend on external storage mounts.
  if timeout 20 adb shell uiautomator dump /data/local/tmp/legacy-ui.xml && adb pull /data/local/tmp/legacy-ui.xml emulator-results/ui.xml; then
    coords="$(python3 - <<'PY'
import re, xml.etree.ElementTree as ET
for node in ET.parse("emulator-results/ui.xml").iter("node"):
    if node.get("text") == "Run local resume test (no ADB)" and node.get("enabled") == "true":
        x1,y1,x2,y2 = map(int,re.findall(r"\d+",node.get("bounds","")))
        if x2>x1 and y2>y1:
            print((x1+x2)//2,(y1+y2)//2)
            break
PY
)"
    if [[ -n "$coords" ]]; then break; fi
  fi
  sleep 2
done
test -n "$coords"
read -r x y <<<"$coords"
adb shell input tap "$x" "$y"
# Debug APK only; run-as accesses its own reports without root.
for i in $(seq 1 60); do
  name="$(adb shell run-as "$pkg" ls files/reports 2>/dev/null | tr -d '\r' | grep -E '^resume-report-[A-Za-z0-9-]+\.md$' | head -n 1 || true)"
  if [[ -n "$name" ]]; then
    adb shell run-as "$pkg" cat "files/reports/$name" | tr -d '\r' >emulator-results/report.md
    if grep -q '^Result: ' emulator-results/report.md; then break; fi
  fi
  sleep 3
done
cat emulator-results/report.md
grep -Fx "Source commit: $(git rev-parse HEAD)" emulator-results/report.md
grep -E "^Host Android: .* / API $EXPECTED_API$" emulator-results/report.md
grep -Fx 'Result: PASS' emulator-results/report.md
grep -F 'PASS: resumed with two reused chunks, two newly sent chunks; full file matches' emulator-results/report.md
grep -F 'PASS: scoped staging cleanup' emulator-results/report.md
