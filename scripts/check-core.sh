#!/bin/sh
set -eu
root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
classes=$(mktemp -d "${TMPDIR:-/tmp}/better-tracking-tests.XXXXXX")
trap 'rm -rf "$classes"' EXIT HUP INT TERM
javac -d "$classes" "$root/src/main/java/dev/bettertracking/PinStore.java" "$root/src/main/java/dev/bettertracking/HudSettings.java" "$root/src/main/java/dev/bettertracking/MarqueeLayout.java" "$root/checks/dev/bettertracking/CoreChecks.java"
java -cp "$classes" dev.bettertracking.CoreChecks
