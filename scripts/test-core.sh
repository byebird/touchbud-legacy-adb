#!/usr/bin/env sh
# Runs protocol tests without Maven or network dependencies, using JDK 17+.
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT HUP INT TERM
if command -v javac >/dev/null 2>&1; then
    javac --release 17 -d "$out" src/main/java/io/touchbud/legacyadb/LegacyProtocol.java src/test/java/io/touchbud/legacyadb/LegacyProtocolChecks.java
else
    java --add-modules jdk.compiler com.sun.tools.javac.Main -source 17 -target 17 -d "$out" src/main/java/io/touchbud/legacyadb/LegacyProtocol.java src/test/java/io/touchbud/legacyadb/LegacyProtocolChecks.java
fi
java -cp "$out" io.touchbud.legacyadb.LegacyProtocolChecks
