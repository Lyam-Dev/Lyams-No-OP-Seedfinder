# Lyam's No-OP Seedfinder

Client-side Minecraft Java Edition seed recovery, with a guided Overworld or Nether survey and no requirement for operator permissions. The original implementation is dedicated to the public domain ([public-domain dedication](LICENSE)).

## Get started

Install the appropriate JAR and mod loader, launch Minecraft, enter your world, and type `/seedfinder start`. Follow the instructions and visual indicators. Use `/seedfinder status` to see progress or `/seedfinder stop` to cancel.

The client collects available world-generation evidence. Supported techniques vary by version: structures, biomes, bedrock, historical dungeon floors, warped fungi, End pillars and additional observations. Modern Nether recovery can use OpenCL acceleration on compatible hardware. No separate seedfinder library or Fabric API is bundled or required.

## Builds

| Minecraft | Java | Loader |
|---|---|---|
| 1.8–1.12.2 | 8 | Ornithe (Fabric) |
| 1.13–1.13.2 | 8 | Ornithe (Fabric) |
| 1.14–1.17.1 | 8 (through 1.16.5), 16 (1.17) | Fabric |
| 1.18–1.21.11 | 17 (through 1.20.4), 21 (1.20.5+) | Fabric |
| 26.1–26.2 | 25 | Fabric |
| 26.3 | 25 | Fabric |
| 26.4+ | 25 | Fabric |

The 26.4+ JAR permits newer releases; tested compatibility extends to 26.4.1, not every future release.

## Build from source

Requirements: Bash, Python 3, JDK 25, and legally obtained local Minecraft and loader runtime libraries. No Minecraft or loader binaries are distributed in this repository.

Set the following paths before running the build:

```bash
export JAVA_HOME=/path/to/jdk25
export MINECRAFT_RUNTIME=/path/to/game-and-loader-libraries
export MINECRAFT_VERSIONS=/path/to/version-libraries
bash build.sh
python3 audit.py
```

`MINECRAFT_RUNTIME` contains the installed Fabric Loader, Mixin, Brigadier, Gson and JNA JARs. `MINECRAFT_VERSIONS` contains subdirectories `26.1/libs/`, `26.3/libs/`, and `26.4/libs/` with the corresponding official Minecraft game JARs (named `minecraft-<version>.jar`) and their standard libraries. See `build.sh` for the exact compile-time library allowlist. Seven release JARs are written to `build/jars/`.

## Tests

The independent algorithm tests use the JDK alone:

```bash
bash tests/dungeon/run.sh
bash tests/fungus/run.sh
bash tests/population/run.sh
```

Additional tests in `tests/release/` and `tests/modern/` use game or mod-loader APIs and require corresponding local runtime libraries and, where relevant, launch fixtures. See [Verification](VERIFICATION.md) for the scope of release testing.

## Limitations

Recovery depends on sufficient trustworthy observations and compatible world generation. Custom generation and mixed-version terrain may cause failures. Some observations require an explicit structure mark when an automatic pattern is unavailable. Modern decorator evidence filters candidates rather than independently enumerating every seed. Real GPU performance and full graphical multiplayer sessions have not been certified. Follow server rules.

## License

The original source is dedicated to the public domain. The installed game, Java runtime, mod loader and optional system OpenCL runtime remain external and retain their own terms.
