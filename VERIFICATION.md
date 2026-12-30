# v1.0 verification

The original eight-edition build compiled and passed the JAR contents audit.
Each edition passed a representative headless initialization probe, although some patch-version runs timed out.
Native chat color, bold formatting and click event tests passed on 16 representative game releases (1.8.9 to 26.4.1).
Dungeon inversion, population inversion, fungus geometry, structure placement, bedrock and seed hash regression tests passed.
OpenCL host and kernel tests used a CPU-reference or simulated runtime, not physical GPU hardware.
The 26.4 and 26.4.1 JARs had identical entries other than version metadata; the combined 26.4+ edition preserves that code and broadens the declared version range.

This is evidence of tested behavior, not a guarantee of every multiplayer world, game patch, GPU or future release.

The repository uses a direct public-domain dedication. Release packaging now uses the same dedication and the metadata identifier LicenseRef-Public-Domain; earlier downloaded JARs retain their original metadata.
