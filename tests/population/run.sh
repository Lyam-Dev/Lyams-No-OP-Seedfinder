#!/bin/bash
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
j="${JAVA_HOME:+$JAVA_HOME/bin/}"
"${j}javac" --release 8 -d "$out" "$root/shared/src/seedfinder/math/PopulationSeed.java" "$root/tests/population/PopulationSeedTest.java"
"${j}java" -Xmx512m -cp "$out" PopulationSeedTest
