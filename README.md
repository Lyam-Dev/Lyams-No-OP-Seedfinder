# Lyam's No-OP Seedfinder (Seed Cracker/Reversal)

Lyam's No-OP Seedfinder is a free, open-source, client-side **Minecraft Java Edition seed cracker** for versions **1.8 through 26.4.1**, using Fabric and Ornithe. It uses mathematical seed reversal and naturally generated world features to calculate possible world seeds without operator (OP) permissions, access to the `/seed` command, or server-side installation.

**[Download on CurseForge](https://www.curseforge.com/minecraft/mc-mods/lyams-no-op-seedfinder-seed-cracker-reversal)** · [All seven version-specific JARs](https://www.curseforge.com/minecraft/mc-mods/lyams-no-op-seedfinder-seed-cracker-reversal/files/all?page=1&pageSize=20&showAlphaFiles=hide)

The original source code is dedicated to the public domain ([public-domain dedication](LICENSE)).

## Features

- **No OP required:** calculate candidate seeds from observable world-generation evidence.
- **Client-side:** install the mod on your Minecraft client only.
- **Guided seed cracking:** colored chat instructions, interactive choices and in-world visual indicators where supported.
- **Multiple techniques:** structures, biomes, bedrock formations, historical dungeon floors, warped fungi, End pillars and other supported observations.
- **Overworld and Nether methods:** choose a route appropriate to your Minecraft version and access to the Nether.
- **CPU and optional GPU processing:** compatible OpenCL acceleration for modern Nether bedrock cracking.
- **No additional mod dependencies:** a compatible mod loader is required, but a separate seed-finding library or Fabric API is not.

## How to install

1. Check your Minecraft Java Edition version in the compatibility table below.
2. Install the appropriate Fabric or Ornithe loader and select the corresponding Java runtime.
3. Download the matching JAR from the official CurseForge files page.
4. Place only that version's Seedfinder JAR in your Minecraft instance's `mods` folder.
5. Launch the modded profile and join a world or a server where seed cracking is permitted.

## How to crack a Minecraft world seed

1. Type `/seedfinder start` in Minecraft chat.
2. Choose the Overworld or Nether route when offered.
3. Follow the chat instructions and any available visual indicators to collect evidence. Some observations may require manual marking.
4. Use `/seedfinder status` to check progress and `/seedfinder results` to review calculated seed candidates.

### Overworld seed cracking

The Overworld route uses supported structures and terrain patterns encountered while exploring, with techniques that vary by version. This route does not require a Nether portal and is available on older Minecraft versions.

### Nether seed cracking

Where supported, the Nether route uses world-generation evidence such as warped fungi or modern bedrock formations. Modern Nether bedrock processing can use compatible OpenCL hardware acceleration. Which route is faster depends on the game version, available evidence and hardware.

## Commands

| Command | Description |
|---|---|
| `/seedfinder start` | Begin the guided seed-cracking workflow |
| `/seedfinder start overworld` | Select the Overworld route |
| `/seedfinder start nether` | Select the Nether route where supported |
| `/seedfinder status` | View progress |
| `/seedfinder rescan` | Rescan available terrain |
| `/seedfinder results` | View candidate seeds |
| `/seedfinder stop` | Stop seed cracking |

## Supported Minecraft versions, Java and mod loaders

| Minecraft Java Edition | Java runtime | Mod loader | JAR version suffix |
|---|---|---|---|
| 1.8–1.12.2 | 8 | Ornithe (Fabric) | `1.8-1.12.2` |
| 1.13–1.13.2 | 8 | Ornithe (Fabric) | `1.13-1.13.2` |
| 1.14–1.16.5 | 8 | Fabric | `1.14-1.17.1` |
| 1.17–1.17.1 | 16 | Fabric | `1.14-1.17.1` |
| 1.18–1.20.4 | 17 | Fabric | `1.18-1.21.11` |
| 1.20.5–1.21.11 | 21 | Fabric | `1.18-1.21.11` |
| 26.1–26.2 | 25 | Fabric | `26.1-26.2` |
| 26.3 | 25 | Fabric | `26.3` |
| 26.4–26.4.1 | 25 | Fabric | `26.4+` |

Seven JAR builds cover these version ranges. The 26.4+ JAR permits newer releases; compatibility extends to 26.4.1 as of this release, not a guarantee for future versions or every snapshot.

## Frequently asked questions

### Can I find a Minecraft server seed without OP?

Yes, on compatible worlds with sufficient generation evidence. The mod calculates possible seeds locally instead of requesting the server's seed through the restricted `/seed` command. A successful result is not guaranteed; follow the server's rules.

### Does the server need to install Seedfinder?

No. It is a client-side Java Edition mod. The player installs the appropriate JAR and mod loader.

### Does it work on Minecraft Bedrock Edition?

No. The mod is for Minecraft Java Edition. Bedrock formations are one source of evidence in compatible Java Edition worlds, not support for Bedrock Edition itself.

### Do I need Fabric API or a GPU?

No additional mod libraries, including Fabric API, are required. CPU processing is supported; compatible GPU acceleration is optional for applicable methods.

### Can I crack a seed without going to the Nether?

Yes. Use the Overworld method. The availability of particular techniques depends on your Minecraft version.

### How long does seed cracking take?

There is no fixed time. Results depend on the amount and quality of observations, version, world generation, selected method and hardware.

### Why am I not finding a seed?

More evidence may be necessary. Custom generation, mixed-version chunks or modified generation settings can also prevent successful seed cracking. Check the chat guidance and make sure the JAR matches your game version.

### Is Lyam's No-OP Seedfinder free and open source?

Yes. The original source is dedicated to the public domain, as explained in the [license file](LICENSE).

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

Additional tests in `tests/release/` and `tests/modern/` use game or mod-loader APIs and require corresponding local runtime libraries and, where relevant, launch fixtures.

## Limitations

Seed cracking depends on sufficient trustworthy observations and compatible world generation. Custom generation and mixed-version terrain may cause failures. Some observations require an explicit structure mark when an automatic pattern is unavailable. Modern decorator evidence filters candidates rather than independently enumerating every seed. Real GPU performance and full graphical multiplayer sessions have not been certified. Follow server rules.

## Public domain

The original source is dedicated to the public domain. See [LICENSE](LICENSE) for the dedication. The installed game, Java runtime, mod loader and optional system OpenCL runtime remain external and retain their own terms.
