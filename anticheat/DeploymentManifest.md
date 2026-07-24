# Deployment Version Manifest

Validated on 24 July 2026 for Paper 1.21.11 and Java 21.

| Component | Version | Origin | Integrity |
|---|---|---|---|
| AnnihilationPlugin | 0.1.0 | local build | current verified build SHA-256 `ff30321a404bd30635ed507449240308b927d1fd4bab4ea8a7ede146de50b47a` |
| AnnihilationAnticheatBridge | 0.1.0-SNAPSHOT | local build | current verified build SHA-256 `4f4dbe4d3811d12f8a0820b5c3cd1d4ebc64ce9767068295e0f3fa6c8df4ad41` |
| GrimAC Bukkit | 2.3.73 | [official Modrinth artifact](https://cdn.modrinth.com/data/LJNGWSvH/versions/1FIGlM6Q/grimac-bukkit-2.3.73.jar) | SHA-256 `a095331a8ba47286b27bdb9b51f0d35ae4a227632a2c50b25cedba85439f1810` |
| GrimAPI | 1.2.4.0 | Grim embedded runtime / official Grim repository | compile-only; not staged separately |
| PacketEvents | Grim-embedded | included by the official GrimAC Bukkit jar | no standalone jar |

Grim source corresponding to the binary is tag
[`v2.3.73`](https://github.com/GrimAnticheat/Grim/tree/v2.3.73),
commit `879d566c05bc6b03918c5f24bb5da1a209352b99`.

The expected final `plugins` directory for this subsystem contains:

```text
AnnihilationPlugin-0.1.0.jar
AnnihilationAnticheatBridge-0.1.0-SNAPSHOT.jar
grimac-bukkit-2.3.73.jar
```

Other independently verified server plugins may remain, but the old
`AnnihilationAnticheat-*.jar` and every standalone `PacketEvents*.jar` must be
absent. Generated secrets, plugin data, build output, and third-party jars are
not repository artifacts.

Local project hashes identify the exact binaries used in the smoke test and
will legitimately change after another source build. Regenerate and record
them for each hosted release.
