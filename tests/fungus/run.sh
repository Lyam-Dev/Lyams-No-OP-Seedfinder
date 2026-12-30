#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
javac="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
"$javac" --release 8 -d "$out" "$root"/shared/src/seedfinder/dungeon/*.java "$root"/shared/src/seedfinder/math/PopulationSeed.java "$root"/shared/src/seedfinder/fungus/*.java "$root"/tests/fungus/*.java
"$java" -Xmx512m -cp "$out" FungusEvidenceTest
"$java" -Xmx512m -cp "$out" HistoricalFungusTest
