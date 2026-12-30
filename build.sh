#!/usr/bin/env bash
# Build all seven distributions exclusively from the source in this directory.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
WORK="$(dirname "$ROOT")"
JDK="${JAVA_HOME:-$WORK/jdk25}"
RUNTIME="${MINECRAFT_RUNTIME:-$WORK/manual/libs}"
VERSIONS="${MINECRAFT_VERSIONS:-$WORK/compat}"
export CLASS_DIR="${CLASS_DIR:-$ROOT/build/classes}"
export JAR_DIR="${JAR_DIR:-$ROOT/build/jars}"
# Always compile into a fresh temporary class directory. This prevents a
# previously removed source file from silently surviving in a later release.
mkdir -p "$CLASS_DIR"
CLASS_DIR="$(mktemp -d "$CLASS_DIR/compile.XXXXXX")"
export CLASS_DIR
trap 'rm -rf "$CLASS_DIR"' EXIT
mkdir -p "$CLASS_DIR"/{shared,legacy,portable}
# These libraries are supplied by the installed game or its mod loader.
# The code and license of those libraries are not included in the output JARs.
CP=$(find "$RUNTIME" -maxdepth 1 -type f \( -name 'fabric-loader-*.jar' -o -name 'sponge-mixin-*.jar' -o -name 'brigadier-*.jar' -o -name 'gson-*.jar' -o -name 'jna-*.jar' \) -printf '%p:' )
"$JDK/bin/javac" --release 8 -proc:none -d "$CLASS_DIR/shared" $(find "$ROOT/shared/src" -name '*.java')
"$JDK/bin/javac" --release 8 -proc:none -cp "$CP:$CLASS_DIR/shared" -d "$CLASS_DIR/legacy" $(find "$ROOT/legacy/src" -name '*.java')
"$JDK/bin/javac" --release 17 -proc:none -cp "$CP:$CLASS_DIR/shared" -d "$CLASS_DIR/portable" $(find "$ROOT/compat/src/main/java" "$ROOT/src/main/java" -name '*.java')
for release in 26.1 26.3 26.4; do
    G="$VERSIONS/$release/libs"
    # Only the vanilla game and the standard game libraries needed to resolve
    # its public generation API are visible to the compiler.
    GAME_CP=$(find "$G" -maxdepth 1 -type f \( -name "minecraft-$release.jar" -o -name 'datafixerupper-*.jar' -o -name 'guava-*.jar' -o -name 'fastutil-*.jar' -o -name 'gson-*.jar' -o -name 'slf4j-api-*.jar' -o -name 'jspecify-*.jar' -o -name 'annotations-*.jar' \) -printf '%p:')
    D="$CLASS_DIR/modern-$release";mkdir -p "$D"
    "$JDK/bin/javac" --release 25 -proc:none -cp "$GAME_CP:$CLASS_DIR/portable" -d "$D" $(find "$ROOT/modern/src" -name '*.java')
done
python3 "$ROOT/package_independent.py"
