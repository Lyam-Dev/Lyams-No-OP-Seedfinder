#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
if [[ -n "${JAVA_HOME:-}" ]]; then
  javac="$JAVA_HOME/bin/javac"
  java="$JAVA_HOME/bin/java"
else
  javac=javac
  java=java
fi
"$javac" --release 8 -d "$out" "$root"/shared/src/seedfinder/dungeon/*.java "$root"/shared/src/seedfinder/math/PopulationSeed.java "$root"/tests/dungeon/*.java
"$java" -Xmx512m -cp "$out" DungeonLatticeTest

"$java" -Xmx512m -cp "$out" BoundedDrawTest

"$java" -Xmx512m -cp "$out" BoundedInversionTest

"$java" -Xmx512m -cp "$out" IntegratedFloorTest
