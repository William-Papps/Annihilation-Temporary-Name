# In-game map workshop

The map workshop lets an administrator build or edit maps on the Paper server
without modifying the running match world or opening a single-player save.
Every command requires `annihilation.admin.mapsetup` (operators receive it by
default).

WorldEdit 7.3.19 is installed and checksum-verified by `start.bat`. On a hosted
server, upload the same official Bukkit WorldEdit JAR separately; the
Annihilation JAR does not bundle third-party plugins.

## Create and enter a workshop

Create an entirely empty world and enter it in Creative mode:

```text
/annimap workshop void <draft-id> [2|4]
```

Examples:

```text
/annimap workshop void coastal-edit 4
/annimap workshop void duel-map 2
```

The world contains no generated terrain. Use WorldEdit to create a floor,
paste a schematic, or build the arena. A default draft has bounded provisional
coordinates; see `KnownDifferences.md`.

Create an isolated editable copy of an existing registered map:

```text
/annimap workshop clone <map-id> <draft-id>
```

Example:

```text
/annimap workshop clone siege-1v1 siege-edit
```

Cloning reads the same merged, validated map definition used by gameplay. This
matters when an older operator YAML predates a newly required anchor: packaged
defaults supply the missing value without rewriting the source file. The draft
definition is fully decoded before the workshop is registered or loaded. If
creation fails, its partial metadata and world are removed so the draft ID can
be tried again safely.

Other navigation commands:

```text
/annimap workshop list
/annimap workshop enter <draft-id>
/annimap workshop leave
```

Leaving restores the administrator's pre-workshop location, game mode, and
flight state. The same restoration runs on disconnect and plugin shutdown.

To replace every block in the workshop you are currently standing in with a
fresh copy of another registered map:

```text
/annimap workshop copy <map-id> confirm
```

The explicit `confirm` is required because this discards the workshop's current
terrain and map anchors.

## Set playable anchors

Run these while standing at a safe location in the workshop:

```text
/annimap setspawn <red|blue|yellow|green> [1|2|3|4]
/annimap setdefender <red|blue|yellow|green>
/annimap setrift <red|blue|yellow|green>
```

Each team can have up to four ordinary spawn points. Slot 1 remains the
backward-compatible primary spawn. Slots 2-4 initially copy slot 1 when first
authored, and match start/respawn chooses uniformly from all four configured
slots. The short aliases also accept a slot, for example:

```text
/setredspawn 1
/setredspawn 2
/setredspawn 3
/setredspawn 4
```

For a Nexus, get a selector and right-click the team's End Stone:

```text
/annimap nexuswand <red|blue|yellow|green>
```

Moving a Nexus also moves the existing X/Z protection box by the same amount.
Use this to keep the default safe zone centered on the authored Nexus. Check
the current values with:

```text
/annimap status
```

A publish is rejected unless all configured spawns and Rift/Defender
destinations are inside the map bounds with solid floor and two clear body
blocks. Every configured Nexus must be supported End Stone.

## Set class and boss portals

Portal wands now edit whichever map owns the world you are standing in. When
used inside a workshop, they update that draft's `map.yml`; they do not change
the running match.

For each configured team, build and light the complete Nether Portal, then run:

```text
/portalwand class <red|blue|yellow|green>
```

Right-click any purple Nether Portal block with the given wand. The complete
connected portal interior is saved as that team's class-changing portal.

For boss entries, build two vanilla-shaped End Portal Frame rings: each ring is
a 5-by-5 footprint with 12 End Portal Frame blocks around a 3-by-3 interior.
The four outer corners remain empty. Then run:

```text
/bosswand portal 1
/bosswand portal 2
```

Right-click any block in each 3-by-3 interior. Portal 1 is stored as
`central`; portal 2 is stored as `secondary`. The wand detects the ring's true
center even when a corner of the interior is clicked. At Phase 4 the boss
system fills exactly those saved 3-by-3 interiors with portal blocks.
Additional predetermined entrances can still use another enabled portal ID
from `gameplay.yml`.

The boss destination is a separate normal void world, not the End. If you do
not already have a supplied boss arena world, create or load it with:

```text
/bosswand arena create
```

After building or pasting the arena there, save the destination anchors into
the active map or a workshop draft. When you are preparing a workshop clone,
include the draft ID:

```text
/bosswand playerspawn <draft-id>
/bosswand bossspawn <draft-id>
/bosswand arena-pos1 <draft-id>
/bosswand arena-pos2 <draft-id>
```

`/bosswand spectatorspawn <draft-id>` is optional. Use
`/bosswand status <draft-id>` to see whether portal 1, portal 2, the boss
world, and the required boss-world anchors are ready.

Use `/annimap status` to confirm which workshop or active map is receiving
edits. Portal definitions are stored with the workshop and publication
automatically rewrites their world references to the playable arena world.

## Set protected boxes

Map-wide protected boxes block normal break and place attempts in the active
arena after the map is reloaded, published, or activated. They are useful for
spawn structures, decorations, portal frames, or any authored area that should
not belong to one team's base protection.

Get the selector:

```text
/annimap protect wand
```

Left-click a block for pos1 and right-click a block for pos2, then save the
inclusive X/Z footprint:

```text
/annimap protect save <id>
```

The clicked blocks only choose the horizontal corners. Saving expands the
protection through every possible Y level, so you do not need to select the
bottom and top of the Nexus tower separately.

You can also set positions from where you are standing:

```text
/annimap protect pos1
/annimap protect pos2
/annimap protect save <id>
```

Remove a box from the map you are standing in with:

```text
/annimap protect remove <id>
```

Protection IDs use lower-case letters, numbers, `_`, or `-`. Workshop saves
stay in that draft until publication; active-map saves hot-reload the current
typed map settings.

## Publish and activate

Save a validated draft as an official operator-owned playable map:

```text
/annimap workshop publish <draft-id> <map-id> [display name]
```

For example, this replaces the operator copy of Siege while keeping the
running match untouched:

```text
/annimap workshop publish siege-edit siege-1v1 Siege 1v1
```

Publication unloads the workshop briefly, strips player-specific world state,
creates `plugins/AnnihilationPlugin/map-templates/<map-id>.zip`, writes the
matching `maps/<map-id>.yml`, registers the map, and validates the complete
configuration. Previous files are kept in bounded timestamped backup
directories. The administrator is returned to the reopened workshop when the
background packaging finishes.

Select the published map for the next boot:

```text
/annimap workshop activate <map-id>
```

Then stop and start Paper cleanly. Do not use `/reload`. At startup, an
operator-published external template takes precedence over a same-named
template bundled in the plugin JAR.

## WorldEdit basics

WorldEdit and Annihilation admin setup commands are session-gated by
`/adminmode`. Keep admin mode off during normal playtesting so a wooden axe can
mine wood normally instead of acting as the WorldEdit wand. Before map editing,
run:

```text
/adminmode on
```

When you are done editing or returning to gameplay, run:

```text
/adminmode off
```

`/adminmode` does not grant new permissions or op; it only unlocks admin tools
for players who already have the relevant admin permissions.

WorldEdit provides its normal selection, copy/paste, schematic, brush, and
replacement commands inside workshop worlds once admin mode is enabled. Refer to
the official
[WorldEdit 7.3.19 release](https://modrinth.com/plugin/worldedit/version/2YDdVDmG)
and linked documentation for its current command set. Only grant WorldEdit
permissions to trusted map administrators.
