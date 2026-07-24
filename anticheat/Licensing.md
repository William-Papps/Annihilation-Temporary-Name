# Licensing and Third-Party Deployment

This is an engineering record, not legal advice.

## Project status

No licence has been selected for `AnnihilationAnticheat`. This change does not
select or alter one.

## GrimAC

- Project: `https://github.com/GrimAnticheat/Grim`
- Licence: GNU GPL v3
- Selected binary: official Modrinth Bukkit release `2.3.73`
- Source tag: `v2.3.73`

Grim remains a separately installed server plugin. Its source is not copied,
forked, modified, shaded, or committed here. The deployment documentation
links operators to the official artifact and corresponding source.

## GrimAPI

- Project: `https://github.com/GrimAnticheat/GrimAPI`
- Licence: MIT
- Compile-only version used by Grim `2.3.73`: `1.2.4.0`
- Maven repository: `https://repo.grim.ac/snapshots`

The API is `compileOnly`; Grim provides it at runtime. It is not shaded into
the bridge.

## PacketEvents

Grim's stable Modrinth `2.3.73` Bukkit artifact already contains a relocated
PacketEvents build. The generated metadata does not declare an external
PacketEvents dependency. The new bridge does not compile against PacketEvents,
and the deployment must not add a second PacketEvents jar for Grim.

The old research plugin used a separately installed PacketEvents `2.13.0`.
That requirement applies only to the non-deployed legacy engine.

## Redistribution

The repository and locally built bridge jar do not contain Grim or
PacketEvents binaries. If an operator redistributes Grim, they are responsible
for retaining its licence notices and satisfying GPL source obligations. The
safest documented installation downloads Grim directly from its official
Modrinth project.
