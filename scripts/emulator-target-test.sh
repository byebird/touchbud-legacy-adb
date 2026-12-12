#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
# Run only against the isolated emulator on this CI runner.
set -euo pipefail
export ANDROID_SERIAL=emulator-5554
: "${EXPECTED_API:?Expected emulator API required}"
mkdir -p emulator-results
test "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = "$EXPECTED_API"
model="$(adb shell getprop ro.product.model | tr -d '\r')"
test -n "$model"
test -f "$HOME/.android/adbkey"
test -f "$HOME/.android/adbkey.pub"
# Maven Central sometimes rate-limits concurrent cold runners (HTTP 429).
built=false
for delay in 0 30 60; do
  sleep "$delay"
  if mvn -B -U test-compile org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath -Dmdep.outputFile=target/emulator-classpath.txt -DincludeScope=test; then
    built=true
    break
  fi
done
if [[ "$built" != true ]]; then
  echo "Infrastructure: Maven dependency/build step failed" | tee emulator-results/native-infrastructure.txt
  exit 1
fi
cp="target/classes:target/test-classes:$(cat target/emulator-classpath.txt)"
# Disconnect the runner's ordinary ADB server before the independent Java client.
# Do not change emulator authentication, enable an external listener, or offer a key.
adb kill-server
timeout 20m java -cp "$cp" io.touchbud.legacyadb.HardwareQualification 127.0.0.1 5555 "$HOME/.android" "$model" false false 1,10,50 100 "$(git rev-parse HEAD)" emulator-results/native-adb-report.md 1024 5
grep -E '^Result: PASS \(11 passed, 0 failed;' emulator-results/native-adb-report.md
