# Configuration Audit

## Purpose and audit gate

This document is the required pre-implementation audit for the modular configuration project. It records the authored runtime surface as it exists before configuration behavior is changed. No runtime code was changed while producing this audit.

Audit date: 2026-07-15  
Plugin version: `0.1.0`  
Current legacy root configuration schema: `config-version: 6`

The audit covered all 350 production Java files, 209 test Java files, `plugin.yml`, `config.yml`, the bundled Coastal map template, and the existing project documentation. Generated build output and binary contents were inventoried but are not authored configuration sources.

## Executive summary

The project has a useful typed configuration foundation for class mechanics, but it is not yet operator-configurable as a whole.

| Area | Current state | Main problem | Target file | Reload |
|---|---|---|---|---|
| Class numeric mechanics | Partly configurable | All classes share one large file; metadata, loadouts, presentation and messages remain in Java | `classes/<class>.yml` | Safe/live for explicitly reloadable values |
| Messages | Hardcoded | Hundreds of `Component.text` calls and legacy strings are scattered through global and class code | `messages.yml` | Safe/live |
| Theme | Hardcoded | Colors, prefixes, status styles, item name/lore styles and common wording are repeated | `theme.yml` | Safe/live |
| Global gameplay | Hardcoded | Lifecycle, Nexus, XP, combat, resources, world rules and boss behavior are constants or literals | Domain files listed below | Mixed |
| Menus | Hardcoded | Titles, size, slots, icons, names and lore are embedded in GUI methods and ability classes | `menus/<menu>.yml` | Safe/live when no viewer has stale state; service must refresh/reopen safely |
| Items | Hardcoded | Materials, slots, names, lore, enchants and policy are constructed in class/global Java | Class and menu files | New rounds/respawns for loadouts; live for presentation previews |
| Maps | Hardcoded | Coastal coordinates, regions and world names are Java constants; only two teams exist | `maps/coastal.yml`, `maps.yml` | Restart/new match |
| Validation | Narrow | Class scalar validation exists; there is no whole-bundle validation or atomic rollback | Configuration module | Command validation live; invalid bundle rejected |
| Reload | Missing | There is no `/anni reload` orchestration or last-known-good snapshot | `config.yml` command policy | Mixed by category |
| Migration | Partial | Only the monolithic main file has four code migrations; no backups or per-file versions | Configuration module | Startup only |

The largest concentration of hardcoding is `AnnihilationPlugin.java` (5,323 lines). It owns command routing, worlds, lifecycle, teams, Nexus, resources, shops, bosses, cosmetics, menus, scoreboard, lobby, messages and much persistence. The refactor should first introduce typed services and migrate one domain at a time; replacing the entry point wholesale would be unnecessarily risky.

## Existing configuration architecture

### What already works

- `ClassConfig`, `ClassConfigService`, `ConfigurationSource` and `BukkitConfigurationSource` expose typed integer, decimal, probability, boolean, text and duration reads under `classes.<id>`.
- Every class with tunable mechanics has a dedicated immutable `*Settings` type built from `ClassConfig`.
- `PluginConfigurationMigrator` versions the existing monolithic `config.yml` and preserves intentionally changed values when updating defaults.
- `ClassItemDefinition` is a typed value object for class-owned items and validates material keys, amounts, names, lore, enchantment levels, policy and potion data.
- Domain services already exist for combat, movement, Nexus health/damage, resources, map/region rules, progression, targeting, teams and visibility. These are appropriate consumers of typed settings.

### Current architectural gaps

- `JavaPlugin#getConfig()` is the only operator configuration root. The class service receives a live Bukkit section instead of an immutable validated snapshot.
- There is no file registry, configuration bundle, cross-file validation, problem report, atomic swap, rollback or reload classification.
- There is no `MessageService`, MiniMessage template compiler, placeholder schema, `ThemeService`, `ItemDefinitionService`, `MenuDefinitionService`, `GameplaySettingsService` or `MapConfigurationService`.
- Player data and stats API data use YAML directly. Player data is persistence and should remain separate from operator configuration. Stats API settings should move into a typed operator configuration file.
- Systems generally construct Adventure components, items and inventories themselves, so presentation cannot be changed centrally.

## Proposed file ownership

| File | Owns | Version key | Reload category |
|---|---|---|---|
| `config.yml` | Schema policy, locale, debug/logging, enabled modules, reload behavior, external API | `config-version` | Mixed; module enablement and bind address restart-only |
| `messages.yml` | Chat, action-bar, title/subtitle, broadcast, validation and command feedback templates | `config-version` | Safe/live |
| `theme.yml` | Named colors/styles, prefixes, separators, status styles, common item/menu styles | `config-version` | Safe/live |
| `gameplay.yml` | Match lifecycle, world rules, general restrictions, respawn, compass, effects policy | `config-version` | Mixed |
| `phases.yml` | Ordered phases, duration, features, Nexus multiplier, announcements and bar presentation | `config-version` | Next match by default; presentation live |
| `nexus.yml` | Health, blocks, damage, rewards, sounds, particles and protection | `config-version` | Next match; presentation live |
| `teams.yml` | Team ids, names, colors, capacity/balance and join policy | `config-version` | Restart/new match |
| `lobby.yml` | Worlds/spawns, countdown, lobby items, voting and queue policy | `config-version` | New lobby/match |
| `combat.yml` | Tagging, friendly fire, attribution, shield policy and damage rules | `config-version` | Safe/live except structural policy |
| `progression.yml` | XP rewards, class prices/ranks, statistics/reward switches | `config-version` | Safe/live |
| `shops.yml` | Shop catalogs, prices, brewing and boss rewards | `config-version` | Safe/live; existing views refreshed |
| `maps.yml` | Enabled maps, vote icons/order, template policy and defaults | `config-version` | Restart/new match |
| `maps/<map>.yml` | World/template, bounds, teams, Nexus, spawn, protected regions and POIs | `config-version` | Restart/new match |
| `classes/<class>.yml` | Metadata, unlock, loadout, item definitions, mechanics and class presentation | `config-version` | Mixed; mechanics live only when safe, loadout next application |
| `menus/<menu>.yml` | Title, rows, slots, decorative filler and menu item presentation | `config-version` | Safe/live |

All files should be shipped as commented defaults. A missing generated file is copied from the plugin resource. Unknown keys produce warnings; missing keys inherit shipped defaults. The complete candidate bundle must validate before replacing the active immutable snapshot.

## Reload categories

| Category | Meaning | Examples |
|---|---|---|
| `LIVE` | May be atomically swapped while a match is running | Message templates, theme, sound/particle presentation, future cooldown definitions |
| `NEXT_APPLICATION` | Used the next time the affected object is created or kit is equipped | Item/loadout definitions, menu layout, shop inventory contents |
| `NEXT_MATCH` | Accepted now, activated when no round is running | Phase order/durations, Nexus health, team balance, resource tables |
| `RESTART` | Requires world/server/plugin restart | World names/templates, HTTP bind host/port, enabled map set when worlds are loaded |

`/anni reload` must report each changed key by category, reject the entire candidate bundle on error, retain the last known good snapshot, and never partially apply files.

## Validation rules

| Type | Required validation |
|---|---|
| Duration | Finite and non-negative; strictly positive where scheduling would otherwise spin; accept documented units only |
| Count/amount | Integer in an explicit range; item amounts `1..max-stack` unless the item is virtual |
| Probability | Finite `0.0..1.0` |
| Multiplier | Finite and non-negative; explicit upper guard where unsafe |
| Material/entity/effect/sound/particle/enchantment | Namespaced registry key exists for the running Paper version |
| MiniMessage | Parses successfully; configured placeholders are from the template's allowed set |
| Menu | Rows `1..6`; slot in bounds; no duplicate semantic action unless explicitly allowed |
| Item | Valid material, amount, enchantment levels, potion data, flags, model data and item policy |
| Location/region | Existing map id; finite coordinates; min <= max; team/POI references resolve |
| Phase | Unique id, ordered, positive duration except explicitly terminal phase; referenced features exist |
| Cross reference | Class, team, menu, map, message and item ids resolve before activation |

An empty message value disables that emission. A missing message key uses the bundled default. MiniMessage templates must declare an allowed placeholder set; unknown or missing required placeholders fail validation with `file:path` context.

## Global hardcoded behavior inventory

### Bootstrap, worlds and map

| Current behavior/default | Location | Configurable now | Proposed key | Validation | Reload |
|---|---|---:|---|---|---|
| Arena world `annihilation_coastal`; lobby `lobby`; voting `voting` | `AnnihilationPlugin:185-189` | No | `maps/coastal.yml world.name`; `lobby.yml worlds.*` | Nonblank safe world id; unique | Restart |
| Only map is `Coastal`; voting always returns it | `AnnihilationPlugin:188,4548-4573` | No | `maps.yml maps`, `default-map`; map vote definitions | At least one enabled valid map | New match |
| Bundled template `maps/coastal.zip` | `CoastalMapBootstrap` | No | `maps/coastal.yml template.resource` | Resource/file exists; zip safety limits | Restart |
| Coastal center, bounds, max build Y, Red/Blue spawn, Nexus and protection cuboids | `CoastalMapDefinition` | No | `maps/coastal.yml center`, `bounds`, `max-build-y`, `teams.*` | Finite coordinates; regions valid/in bounds | Restart/new match |
| Red/Blue only; Yellow/Green unsupported | `NexusTeam`, map/team methods | No | `teams.yml teams`; map team entries | 2-4 unique teams; all map references resolve | Restart/new match |
| Boss portal cuboid `x=-1573..-1571,y=10,z=284..286`, purple glass | `AnnihilationPlugin:218-223` | No | `maps/coastal.yml points.boss-portal` | Valid region/material | New match |
| Missing worlds are created; load failure only logs | `AnnihilationPlugin:4725-4732` | No | `config.yml worlds.failure-policy` | Enum | Restart |
| World template safety caps 128 MiB/10,000 entries | `WorldTemplateInstaller` | No | Keep internal safety invariant | Not operator tunable | Internal |

### Match lifecycle and world policy

| Current behavior/default | Location | Configurable now | Proposed key/default | Validation | Reload |
|---|---|---:|---|---|---|
| Lobby capacity 120 | `AnnihilationPlugin:190` | No | `lobby.yml capacity: 120` | `1..server max` | New lobby |
| A round becomes ready with at least one Red and one Blue player | lifecycle methods in `AnnihilationPlugin` | No | `lobby.yml start.minimum-per-team: 1` | Positive, <= team cap | Next match |
| Countdown 5 seconds | countdown scheduler | No | `lobby.yml countdown-seconds: 5` | Positive duration | Next countdown |
| Five phases, each 600 seconds | `AnnihilationPlugin:210`, `GamePhase` | No | `phases.yml phases.*.duration-seconds: 600` | Positive duration/order | Next match |
| End-game close delay 30 seconds | end-game scheduler/bar | No | `gameplay.yml match.end-delay-seconds: 30` | Non-negative | Next match |
| Player quitting an active team can end/reset the round | quit handling in `AnnihilationPlugin` | No | `gameplay.yml logout.round-policy` | Enum; document destructive policy | Next match |
| Respawn is applied on the next tick with no configurable delay | death/respawn handling | No | `gameplay.yml respawn.delay-seconds: 0` | Non-negative | Live |
| Players reset to survival; lobby/voting flight allowed; Acrobat exception | `AnnihilationPlugin:4789-4798` | No | `lobby.yml flight`, `gameplay.yml player-mode` | Enum/boolean | New transition |
| Daylight cycle off, time 6000, natural mobs/patrols/traders/wardens off | `GlobalGameplaySettings`, `WorldEnvironmentPolicy` | Yes | `gameplay.yml worlds.*.game-rules`, `fixed-time: 6000`, `worlds.environment.*` | Typed booleans; time `0..23999` | Environment rules live; dimensions restart |
| Nether/End loading and travel, vanilla advancements, and fire spread disabled | `WorldEnvironmentPolicy`, `Start-Annihilation.ps1` | Yes | `gameplay.yml worlds.environment.*`; matching Paper/Bukkit/Spigot startup keys | Typed booleans; authored portal exceptions only | Runtime rules live; dimension loading restart |
| Weather cycles only in arena; lobby/voting are clear | same | No | `gameplay.yml weather.*` | Durations non-negative | Live/new world |
| Lobby/voting item and mob entities are removed | `AnnihilationPlugin:4735-4749` | No | `lobby.yml cleanup.entity-types` | Registry keys | New cleanup |

### Phases and feature gates

| Phase | Current hardcoded behavior | Proposed path |
|---|---|---|
| 1 | Nexus protected; damage multiplier 1; no diamonds, witch, boss/shop or netherite | `phases.yml phases.phase-1.*` |
| 2 | Nexus damage enabled at 1 | `phases.yml phases.phase-2.*` |
| 3 | Diamonds and witch enabled | `phases.yml phases.phase-3.*` |
| 4 | Boss and boss reward shop enabled | `phases.yml phases.phase-4.*` |
| 5 | Nexus damage multiplier 2; netherite enabled | `phases.yml phases.phase-5.*` |

Phase ids, display names, duration, feature flags, Nexus multiplier, announcement template, boss-bar color/style and transition sounds must be typed. Feature ids must resolve to registered phase features. Structural phase changes are `NEXT_MATCH`; text/theme is `LIVE`.

### Nexus

| Current behavior/default | Location | Configurable now | Proposed key | Validation | Reload |
|---|---|---:|---|---|---|
| 75 maximum health | `AnnihilationPlugin:200` | No | `nexus.yml maximum-health: 75` | Positive integer | Next match |
| Active End Stone; destroyed Cracked Stone Bricks | `AnnihilationPlugin:201-202` | No | `nexus.yml blocks.active/destroyed` | Valid block materials | Next match |
| Own Nexus cannot be damaged; protected in phase 1 | Nexus event handling | No | `nexus.yml damage.own-team`, phase feature | Boolean/feature reference | Next match |
| Damage multiplier comes from hardcoded phase; phase 5 doubles it | `GamePhase`/Nexus handling | No | `phases.yml ... nexus-damage-multiplier` | Positive integer | Next match |
| Damage/destroy/heal messages and sounds are embedded | Nexus handlers | No | `messages.yml nexus.*`, `nexus.yml presentation.*` | Template/sound validation | Live |
| `/nexusreset` resets both blocks | command handler/plugin.yml | No | `nexus.yml admin-reset.*`, command permission | Permission/string | Live |

### Teams, lobby, queue and voting

| Current behavior/default | Location | Configurable now | Proposed key | Validation | Reload |
|---|---|---:|---|---|---|
| Scoreboard ids `annihilation_red`, `annihilation_blue`; display colors red/blue | constants/sidebar methods | No | `teams.yml teams.<id>.scoreboard-id/name/color` | Unique valid ids; valid MiniMessage color | New match |
| `/join red|blue`; no general team registry | command routing | No | `teams.yml teams`, `messages.yml commands.join.*` | Team references | New match |
| Team GUI 9 slots; Red slot 2, Blue slot 6 | `AnnihilationPlugin:4529-4545` | No | `menus/team-selector.yml` | Slots/actions valid | Live/new view |
| No genuine balancing, queue or preference algorithm beyond readiness/current team checks | team/lobby code | No | `teams.yml balance.*`, `lobby.yml queue.*`, `player-preferences.*` | Coherent caps/ratios | Next match |
| Lobby hotbar names/actions and fixed slots are embedded | lobby item methods | No | `lobby.yml items.*` | Slot/material/action | New grant |
| Map voting GUI is 9 slots, Coastal at slot 0 | `AnnihilationPlugin:4548-4568` | No | `menus/map-vote.yml`, `maps.yml` | Enabled maps/actions | Live/new view |

### Combat, death and restrictions

| Current behavior/default | Location | Configurable now | Proposed key | Validation | Reload |
|---|---|---:|---|---|---|
| Friendly fire disabled | damage handling/team service | No | `combat.yml friendly-fire: false` | Boolean | Live |
| Combat tag 5 seconds | `AnnihilationPlugin:208` | No | `combat.yml tag.duration-seconds: 5` | Non-negative | Live |
| Combat logout body/restricted rejoin policy | `CombatLogoutService`, `CombatLogoutSettings` | Yes | `combat.yml combat-logout.enabled`, `.lifetime-seconds`, `.restricted-rejoin.enabled`, `.enemy-nexus-radius` | Positive lifetime; finite non-negative radius | Live |
| Effect/projectile attribution expires by embedded rules | damage attribution/death handling | No | `combat.yml attribution.*` | Positive duration/source policy | Live |
| Kill feed, bow detection, void/environment wording and cosmetic variants embedded | death/cosmetic methods | No | `messages.yml death.*`, `menus/cosmetics.yml` | Placeholder schema | Live |
| Plugin `/kill` works only during active game | `AnnihilationPlugin:547-555` | No | `gameplay.yml commands.kill.*` | Boolean/permission | Live |
| Non-Tank shields blocked; shield reduction 50%, 90-degree arc | `BlockingItemService` | No | `combat.yml shields.*` | Percent `0..1`, angle `0..180`, class id resolves | Live |
| Block breaking requires desired tools; swords can cut leaves/cobweb; logs/planks/Nexus exemptions | block event/tool mapping | No | `gameplay.yml blocks.tool-rules.*` | Material/tag/tool references | Next match |
| Maximum build height and map bounds enforced from Coastal definition | block events/map | No | `maps/<map>.yml bounds/max-build-y` | Region validation | Next match |
| Soulbound/class item move, drop, stack and break restrictions are policy code | class item listeners/global events | Partly | `gameplay.yml items.soulbound.*`, per-item `policy` | Policy enum/coherence | New item/live enforcement |
| Enchanted golden apple, pearl, brewing and other item restrictions are embedded | inventory/consume/craft handlers | No | `gameplay.yml item-restrictions.*`, `shops.yml brewing.*` | Material/phase/policy | Live |
| Spawn/fall/knockback/movement immunity timings are spread across services/classes | movement/combat/class settings | Partly | `combat.yml immunity.*`, class files | Non-negative durations | Live |

### Resources, economy and brewing

| Current behavior/default | Location | Configurable now | Proposed key | Validation | Reload |
|---|---|---:|---|---|---|
| Logs respawn after 10s, reward matching oak-form material, 1 XP; held logs convert to 4 matching planks | log resource handlers/services | No | `gameplay.yml resources.logs.*` | Materials/tags, amount, duration | Next match |
| Gravel respawns after 10s; 65% reward, 1-4 Flint/Bone/Feather/String, 1 XP | resource handlers | No | `gameplay.yml resources.gravel.*` | Weighted table/chance/amount | Next match |
| Melons respawn after 10s and drop 4-9 slices | resource handlers | No | `gameplay.yml resources.melon.*` | Range/material | Next match |
| Coal 10s; iron 15s; gold/redstone/lapis 20s; diamond/emerald 30s | ore resource handlers | No | `gameplay.yml resources.ores.<ore>.respawn-seconds` | Positive duration | Next match |
| Ore rewards and auto-smelt mapping embedded | `OreRewardService`/plugin handlers | No | `gameplay.yml resources.ores.<ore>.drops` | Valid item table | Next match |
| Ore local XP: coal 5, iron/gold/redstone/lapis 10, diamond 15, emerald 17 | resource XP handler | No | `progression.yml rewards.ores.*` | Non-negative integer | Live |
| Before phase 3 middle diamonds appear as cobblestone | phase/resource handler | No | `gameplay.yml resources.ores.diamond.locked-material`, phase feature | Valid block/phase | Next match |
| Brewing stands receive protected virtual 64 blaze powder | brewing listeners | No | `shops.yml brewing.fuel.*` | Valid fuel/amount/policy | Live/new inventory |
| Shop catalogs, prices, brewing recipes and Ender Furnace behavior are embedded or incomplete | shop/brewing/furnace handlers | No | `shops.yml shops.*`, `brewing.*`, `ender-furnace.*` | Catalog/recipe validation | New view/match |

### Progression, statistics and cosmetics

| Current behavior/default | Location | Configurable now | Proposed key | Validation | Reload |
|---|---|---:|---|---|---|
| Kill 5 XP, bow kill 12, Nexus hit 10, destroy 50, win 50 | `AnnihilationPlugin:203-207` | No | `progression.yml rewards.*` | Non-negative integer | Live |
| Lifetime Rank XP rewards, repeat scaling, assist/activity eligibility, Nexus/overall caps and promotion presentation | `rank/*`, authoritative match/Nexus/death hooks | Yes | `progression.yml rank-xp.*` | Typed non-negative rewards, percentages, durations, scales, sound key | Live presentation; policy next match |
| Standard purchasable class price 15,000 XP; rank unlocks embedded in metadata | class constructors/`LegacyClassCatalog` | No | `classes/<class>.yml unlock` | Typed unlock expression | Live/new purchase |
| Stats fields and menu layout are embedded | player data and `openStatsGui` | No | `progression.yml statistics.*`, `menus/stats.yml` | Known statistic ids | Live/new view |
| Cosmetics contain only fixed default/lightning, thunder, two message variants | enums/menu/event methods | No | `menus/cosmetics.yml`, `messages.yml cosmetics.*`, typed cosmetics catalog | Unique ids/valid effects | Live |
| Stats API defaults enabled, `0.0.0.0:8765`, API key/resource URL via separate raw config | stats API bootstrap | Partly | `config.yml stats-api.*` | Host, port `1..65535`, secret policy, URL | Restart |
| Player YAML stores ownership, XP, stats, preferences and cosmetics | player data methods | Persistence | Keep in versioned data store, not operator config | Migration/data integrity | Startup |

### Bosses and boss loot

| Current behavior/default | Location | Configurable now | Proposed key | Validation | Reload |
|---|---|---:|---|---|---|
| Boss spawn check interval 30s; max health 50; multiple-boss state managed in plugin | `AnnihilationPlugin:209,211`, boss methods | No | `gameplay.yml bosses.*` | Duration, positive health, entity id | Next match |
| Fairy Warlord entity, baby prevention, buffs, portal and spawn messages embedded | boss methods | No | `gameplay.yml bosses.fairy-warlord.*`, map POI | Entity/effect/map validation | Next match |
| Boss Loot menu 27; Fairy submenu 54; fixed slots | `AnnihilationPlugin:522-544` | No | `menus/boss-loot.yml` | Menu validation | Live/new view |
| Eight Fairy Netherite items with model data `100001..100008` | `BossLootItem` enum | No | `shops.yml boss-rewards.fairy-warlord.items.*` | Item/model/enchant validation | Next drop/live preview |
| Sword Blessing, Axe Reprieve, Pickaxe Touch/Haste, Bow Lift, armor Bulwark values embedded | boss loot handlers/enum lore | No | `shops.yml boss-rewards...abilities.*` | Typed cooldown/effect/damage values | Live where safe |
| Blessing/Reprieve 30s, Haste 20s, bow target immunity 15s; armor +5 health and -2.5% damage per piece | constants `212-217` | No | Same boss reward ability paths | Duration/finite multipliers | Live |

## Player-facing presentation inventory

All entries below are currently hardcoded and must move behind services. Defaults must preserve the present wording and visual result exactly unless a separately documented gameplay fix changes it.

### Messages and channels

| Surface | Current locations/examples | Proposed namespace | Reload |
|---|---|---|---|
| Command feedback | `AnnihilationPlugin` command handlers, `AdminXpCommand`, `TransporterPortalCommand`; usages, permission denial, player-only, missing player | `messages.yml commands.*` | Live |
| Lobby/team/map | Join/leave/running/full/team/map vote/countdown/start messages and action bars | `messages.yml lobby.*`, `team.*`, `map-vote.*`, `match.*` | Live |
| Nexus/phase/boss | Protection, hit, destroy, heal, phase announcements, boss spawn/defeat/loot | `messages.yml nexus.*`, `phase.*`, `boss.*` | Live |
| Combat/death | Kill feed, projectile/effect attribution, `/kill`, restrictions and cosmetic message forms | `messages.yml combat.*`, `death.*`, `restrictions.*` | Live |
| Progression | XP balance/grant/reward, purchase, unlock, rank and statistics feedback | `messages.yml progression.*`, `stats.*` | Live |
| Resources/items | Tool required, protected zone, height/bounds, log conversion, soulbound/drop/stack/enchant/brew errors | `messages.yml resources.*`, `items.*`, `enchanting.*`, `brewing.*` | Live |
| Classes | Ability ready/cooldown/status/failure/targeting feedback spread through class implementations | `classes/<class>.yml messages.*` or shared `messages.yml class.common.*` | Live |

There are approximately 50 chat sends, 252 action-bar sends, 14 broadcasts, one explicit title call and 454 direct `Component.text` constructions in production Java. Some action bars are per-tick status displays. A message key therefore requires a channel and update policy, not only text.

Supported template context should include, as applicable: `<player>`, `<target>`, `<killer>`, `<victim>`, `<team>`, `<enemy_team>`, `<class>`, `<ability>`, `<item>`, `<map>`, `<phase>`, `<seconds>`, `<time>`, `<cooldown>`, `<health>`, `<maximum_health>`, `<damage>`, `<amount>`, `<xp>`, `<balance>`, `<cost>`, `<votes>` and `<count>`. Each key must whitelist only its valid placeholders.

### Theme

| Hardcoded theme behavior | Location | Proposed key |
|---|---|---|
| Repeated red error, yellow warning, green success, gray lore, class/team colors | Global and class Java (`NamedTextColor` used 483 times) | `theme.yml colors.*`, `styles.*` |
| Item names white/non-italic and lore gray/non-italic | `ClassItemFactory`, menu item helpers | `theme.yml items.name`, `items.lore` |
| Sidebar title `Annihilation`, divider, labels and status colors | sidebar methods | `theme.yml sidebar.*`, `messages.yml sidebar.*` |
| Phase boss-bar title/color/style and ending bar | phase/end methods | `theme.yml boss-bars.*`, `messages.yml boss-bars.*` |
| Team prefixes/display names and chat/kill-feed color assembly | team/chat/death methods | `theme.yml teams.*` with team-specific colors from `teams.yml` |

`ThemeService` should expose named styles/components, not raw color strings. Systems should request semantic roles such as `ERROR`, `SUCCESS`, `ITEM_NAME`, `ITEM_LORE`, `TEAM_NAME`, `COOLDOWN_READY` and `COOLDOWN_ACTIVE`.

### Scoreboard, boss bars, titles and tab

| Current hardcoding | Location | Proposed file/key | Reload |
|---|---|---|---|
| Objective id `annihilation_nexus`, sidebar title/lines/order/status strings | constants/sidebar methods | `theme.yml sidebar`, `messages.yml sidebar.*` | Live |
| Starting, phase timer, running, ending, waiting formats | status formatter | `messages.yml status.*` | Live |
| Red/Blue Nexus, HP/status, map votes, boss and player-count lines | sidebar methods | `messages.yml sidebar.lines.*` | Live |
| Phase bar titles and colors; `Phase 5 - Final Phase`; ending countdown | phase bar methods | `phases.yml presentation`, `theme.yml boss-bars` | Live presentation |
| Tab list/action-bar/title content is assembled directly or absent as a dedicated abstraction | plugin/classes | `theme.yml tab/action-bar/title`, domain messages | Live |

### Sounds and particles

Production code contains at least 70 sound and 41 particle references. They are all Java enums/literals. Proposed representation:

```yaml
presentation:
  sound:
    key: minecraft:entity.enderman.teleport
    volume: 0.9
    pitch: 1.25
  particle:
    key: minecraft:electric_spark
    count: 12
    offsets: [0.25, 0.25, 0.25]
    extra: 0.02
```

Validate registry keys, finite non-negative volume/count/spread, and pitch in the supported range. Empty/`enabled: false` disables an effect. Global effects belong to the relevant domain file; class effects belong to each class file. These are `LIVE`.

Current sound/particle families include Acrobat wind/chime, Archer bow/potion/dust, Bloodmage wither/soul/witch, Builder composter/electric/guardian, Enchanter table/orb/enchant, Engineer TNT/explosion/smoke/electric, Farmer eat/husk/heart/composter, Hunter UI/firework/explosion/block/end-rod, Immobilizer slime, Lumberjack anvil/shield/crit, Neptune trident/glass, Ninja snowball/firework/smoke/crit/witch, Pyro blaze/flame, Scorpio snowball/crit, Scout fishing retrieve/item break, Spider vine/cobweb/snowball, Swapper teleport, Tank shield/flame, Tinkerer beacon, Transporter smoke/glass, Warrior crit/heart and Wizard per-spell sounds/particles.

## Menu and item inventory

### Global menus

| Menu | Current fixed behavior | Proposed file |
|---|---|---|
| Boss categories/Fairy loot | 27/54 slots; category at 13; back at 49; sequential loot slots | `menus/boss-loot.yml` |
| Kit selector | Dynamic size; registry order; title `Choose Kit` | `menus/class-selector.yml` |
| Preferences class selector | Dynamic size; title and edit lore | `menus/preferences.yml` |
| Per-class layout | 36 slots; template items; instructional chat | `menus/class-layout.yml` |
| Kit shop | Dynamic size; class icon/name/cost/owned lore | `menus/kit-shop.yml` |
| Custom enchants | Removed by the July kit-polish milestone; `/enchants` and its menu file are no longer shipped | None |
| Cosmetics overview/category | 54 slots; category buttons 0-3, overview 13/31, back 8, options 20/24 | `menus/cosmetics.yml` |
| Stats | 27 slots; player 4, combat 10, bow 12, Nexus 14, games 16 | `menus/stats.yml` |
| Team selector | 9 slots; Red 2, Blue 6 | `menus/team-selector.yml` |
| Map vote | 9 slots; Coastal 0 | `menus/map-vote.yml` |

Class menus also have embedded sizes/slots/content: Alchemist tome (9; rewards 3-5), Bard song selection, Builder resource/cache views (27/18), Engineer charge selection, Hunter trap selection, Rift Walker (54; capacity 45; previous 45/info 49/next 53), and Wizard spell selection. These belong under `menus/class-<id>-<menu>.yml`, with semantic action ids resolved by the class.

### Common and class items

| Current behavior | Location | Configurable now | Proposed ownership |
|---|---|---:|---|
| Wooden sword slot 0, pickaxe 1, axe 2, shovel 3, Nexus compass 8, leather armor | `CommonLoadoutFactory` | No | `gameplay.yml loadouts.common` and class overrides |
| Class item name white and lore gray, both non-italic | `ClassItemFactory` | No | `theme.yml items.*` |
| Item stacking identity/policy is encoded by PDC and event logic | class item package/listeners | Partly | Per-item `stacking`, `soulbound`, `drop`, `move`, `consume`, `durability` |
| Icons and metadata are constructed by every `*Class` | class constructors | No | `classes/<class>.yml metadata` |
| Materials, amounts, slots, names, lore, enchants, potions and unbreakable state are embedded | class constructors/loadouts | No | `classes/<class>.yml loadout/items` |
| Item flags, glint override, custom model data, tooltip visibility and leather color are not fully modeled by `ClassItemDefinition` | item package | No | Extend typed `ItemDefinition` |

An item definition must support material, amount, slot, display name, lore, enchantments, stored enchantments, potion base/effects/color, leather color, durability/unbreakable, item flags, glint, custom model data, hide tooltip, attributes, soulbound policy, stacking identity and action id. Invalid items reject the candidate configuration rather than silently becoming air.

## Per-class configuration audit

All current scalar mechanic paths under `classes.*` are validated through a class-specific `*Settings` type unless noted. Every row still has hardcoded metadata, unlock text/rules, icon, loadout/items, ability messages, menu/presentation and most sound/particle choices in the listed implementation package. The target is one independent `classes/<id>.yml` per row with `config-version`, `enabled`, `metadata`, `unlock`, `loadout`, `mechanics`, `messages` and `presentation` sections.

| Class | Current configurable mechanics | Hardcoded metadata/icon/unlock default | Additional hardcoded behavior needing extraction | Reload notes |
|---|---|---|---|---|
| Acrobat | Jump cooldown/velocity, food threshold | Feather; 15,000 XP | jump item/passive rules, wind/chime sounds, ready/cooldown action bar | mechanics live; loadout next equip |
| Alchemist | Tome timing/count/weights, stand speed, enhanced potion durations | Brewing Stand; rank 5,000 or 15,000 XP | reward material tables, private stand/tome items, menu slots/text, recipes/fuel feedback | reward table next use |
| Archer | Rain/poison timing, range, counts and cloud | Bow; rank 500 | Infinity arrow, ability selection/status, projectile visuals/sounds | live where sessions snapshot values |
| Assassin | Leap timing, reduction and velocity | Potion; 15,000 XP | Leap potion definition, vanish/equipment behavior, messages/presentation | next activation |
| Bard | Radius, effects, periods and cooldowns | Jukebox; 15,000 XP | song catalog, menu, jukebox material/audio/notes, placement/removal messages | catalog next placement |
| Berserker | Health progression, armor scaling, Will and per-victim timings | Chain Chestplate; 15,000 XP | blocked effect set, item, status/action bars and effects | new life/session |
| Bloodmage | Poison, Corrupt and Terraform values | Fermented Spider Eye; 15,000 XP | mutation block/material tables, items, wither/soul presentation and messages | new zone/session |
| Builder | Resource drop, placement XP, cache and delaying block | Bricks; 15,000 XP | resource reward table/materials, menu, cache blocks, messages/presentation; obsolete replication item remains represented in code/tests | next activation; remove dead definition in implementation stage |
| Civilian | None | Crafting Table; default | common kit plus Craft-o-Matic chest permanence/recipe/item behavior | next equip |
| Dasher | Blink distance/rate and preview settings | Purple Dye; 15,000 XP | forbidden landing materials, item, preview colors/messages | live for new preview |
| Defender | Nexus passive, warp and alert presentation counts | Prismarine Shard; 15,000 XP | warp/alert items, marker lifetime/material, alert messages/sound/particles | next marker/session |
| Enchanter | XP, Intensifier, upgrade/shield and particles | Enchanting Table; 15,000 XP | item/particle/sound definitions, custom enchant tables/messages | next enchant/session |
| Engineer | Bunker values and Martyrdom | TNT; 15,000 XP | charge catalog/menu/materials, Evertool transformation table, explosions/presentation | next charge/session |
| Farmer | Feast/Famine, food, harvest and grass probabilities | Golden Carrot; 15,000 XP | crop maturity/material/drop table, ability items, crop restore behavior, particles/sounds/messages | harvest tables next break |
| Handyman | Per-phase Nexus repair chances | Anvil; rank 40,000 | item loadout and repair presentation/messages | live |
| Healer | Area/direct healing, cooldowns, XP and display | Popped Chorus Fruit; rank 10,000 | Blood Bag item, effect types/levels and health-display format | next cast/live display |
| Hunter | Trap/Flurry timing, effects and physics | Lead; 15,000 XP | trap catalog/menu/blocks, entity/particle/sound choices, messages | next trap/session |
| Immobilizer | Range, hold scaling, immunity, area and cooldown | Slime Ball; 15,000 XP | item, fixed effect types/levels, particles/sound/messages | next cast |
| Lumberjack | Log chance, axe damage and Brute armor damage | Stone Axe; 15,000 XP | log/tag tables, axe/Brute item and effects/presentation | next break/cast |
| Mercenary | Mark range/duration/immunity/cooldown/damage | Skeleton Skull; rank 20,000 or 15,000 XP | mark item, glow/status/messages | next mark |
| Miner | Double/triple/coal chances, Rush, furnace interval | Gold Nugget; rank 250 | ore reward integration, Rush item/effects, Blast Furnace recipe/material | next break/activation |
| Neptune | Freeze geometry/lifetime, Tidebringer/curse/swimming | Ice; 15,000 XP | water/lava-to-block mappings, trident/lily items, effect/sound definitions | next cast/session |
| Ninja | Smoke and shuriken mechanics; Ascension removed by owner direction | Firework Star; 15,000 XP | mode catalog/items, smoke/effect/particle/sound choices | next activation |
| Pyro | Melee/bow fire and Firestorm values | Fire Charge; 15,000 XP | Firestorm item, effect/sound/particle presentation | next hit/cast |
| Rift Walker | Channel, travelers, penalties, destination search and particles | Blaze Rod; 15,000 XP | 54-slot paging menu, destination icons/text, channel presentation | menu live; active rift snapshots |
| Robin Hood | Steed health/speed/jump/remount/death; Aerial values | Leather Horse Armor; 15,000 XP | horse variant/equipment/ownership/despawn item and messages/presentation | next horse/session |
| Scorpio | Hook, delay/landing/fall, ally launch and passive | Nether Star; 15,000 XP | hook item/projectile/presentation and targeting messages | next throw |
| Scout | Speed, grapple timing/combat/fall/durability | Fishing Rod; rank 50,000 or 15,000 XP | hook item/projectile retrieval, velocity formula, sounds/messages/action bar | next throw |
| Sniper | Shot and durability settings | Arrow; 15,000 XP | compound bow/arrows, draw/status presentation/sounds | next shot |
| Spider | Climb scan/vines, web and landing grace | Cobweb; 15,000 XP | climbable/full-block rules, nexus/void exclusion, web/vine materials and sounds | next scan/throw |
| Spy | Vanish/backstab/Flee mechanics | Potion; 15,000 XP | concealment presentation, clone equipment/skin behavior, Flee item/messages | new vanish/session |
| Succubus | Execute and health-display settings | Red Dye; 15,000 XP | Drain item, fixed damage/effects and display/messages | next cast |
| Swapper | Range/immunity/effects/cooldown | Cat Music Disc; 15,000 XP | invalid-origin material set, item, fixed amplifiers, 1s knockback immunity and sounds | next cast |
| Tank | Stance, Edge and Shield Charge mechanics | Shield; 15,000 XP | shield/charge items, fixed effects, stamina action bar/presentation | next stance/cast |
| Thor | Radius/damage/resistance/cooldown | Golden Axe; 15,000 XP | hammer item, lightning/effect/presentation | next cast |
| Tinkerer | Pad durations, XP | Redstone Block; 15,000 XP | pad material/effect catalog, crafting books, placement/cleanup and sounds/messages | next pad |
| Transporter | Travel cooldown, XP, particles and naming | Quartz; 15,000 XP | portal materials/shape/link rules, menu/messages, particles/break sound | next portal/use |
| Vampire | Passive, Sense, Dispatch and death-bat values | Blocks Music Disc; 15,000 XP | day/night definitions, bat type, items/effects/messages | next activation/life |
| Warrior | Frenzy timing/healing | Stone Sword; rank 2,000 | Frenzy item/effects/sounds/particles/messages | next activation |
| Wizard | Range, global/target cooldown, all five spell mechanics | Stick; 15,000 XP | spell catalog/icons/colors/slots, wand/book items, sounds/particles/messages | catalog next selection/cast |

Class ids and semantic ability/item ids remain code-level contracts. Operators may disable a class or change its presentation/mechanics, but renaming ids at runtime would break saved data, cooldown keys, menus and event routing.

## Commands and permissions

`plugin.yml` hardcodes descriptions and usages for `/join`, `/lobby`, `/nexusreset`, `/kit`, `/shop`, `/xp`, `/givexp`, `/cosmetics`, `/c`, `/stats`, `/prefs`, `/preferences`, `/kill`, `/portal` and `/bossloot`. Bukkit requires command declarations at plugin load, so command names/aliases remain restart metadata in `plugin.yml`; all runtime feedback and help templates move to `messages.yml`.

The target administrative surface is `/anni reload`, `/anni validate`, and optionally `/anni config status`. Register `annihilation.admin.reload` as op by default. `/givexp` retains `annihilation.admin.givexp`. Command execution must never mutate active configuration until validation succeeds.

## Hardcoded values that should remain internal

Not every literal is useful or safe operator configuration.

| Value/category | Location | Decision |
|---|---|---|
| Id regexes for class, ability and item ids | `ClassId`, `CooldownKey`, `ClassItemId`, metadata/item definitions | Keep internal schema invariant |
| Floating-point epsilons and binary-search step counts | physics/damage/resource helpers | Keep implementation detail |
| PDC keys and semantic action/ability ids | framework/item/listener code | Keep compatibility contract |
| Scheduler tick conversion (`20 ticks/second`) | scheduling code | Keep platform invariant; expose human durations |
| Zip entry and expansion safety caps | `WorldTemplateInstaller` | Keep security boundary |
| Air sentinel and packet equipment slot ordering | visibility package | Keep protocol implementation detail |
| Test-server exception fallbacks | visibility/menu/effect code | Keep test compatibility behavior |
| Menu holder classes and event routing action ids | GUI classes | Keep code contracts; configure layout/presentation only |

## Test and migration audit

The test suite is broad (209 Java test files, 208 suites) and covers class settings, mechanics, Bukkit listeners, domain services, map definitions, configuration migration and integration behavior. Many tests instantiate class constructors with in-memory configuration and some assert exact item names/lore/messages. Migration must preserve these seams while adding bundle-level tests.

Required new coverage:

- Default resource extraction creates every file and all 40 class files without overwriting operator changes.
- Every shipped file parses and validates as a complete bundle.
- Invalid YAML, unknown registry keys, range failures, bad placeholders, duplicate menu slots and broken cross-references yield precise `file:path` diagnostics.
- Reload is atomic: one invalid file leaves all active settings and services on the previous snapshot.
- Reload classification reports live, next-application, next-match and restart-only changes correctly.
- Empty messages/effects are disabled; missing values use bundled defaults.
- MiniMessage parsing and placeholder whitelists reject injection/unknown tokens.
- Item/menu factories produce exact default materials, slots, names, lore, enchants, policies and actions.
- Each class typed configuration reproduces current defaults and rejects invalid values.
- Migration backs up old files, migrates legacy monolithic class values into per-class files, upgrades the root schema through `config-version: 6`, preserves customized values and is idempotent.
- A full clean Gradle build remains green after every migration stage.

Migration design:

1. Back up all existing operator files to a timestamped `backups/config-<timestamp>/` directory before writing.
2. Parse the old monolithic `config.yml` and its version.
3. Generate the new default bundle in a staging directory.
4. Copy existing `classes.<id>.*` leaves into the matching `classes/<id>.yml mechanics` paths using an explicit migration map.
5. Preserve unknown old keys in a migration report; never silently discard them.
6. Validate the staged bundle completely.
7. Atomically move staged files into place and write a migration marker only after success.
8. Retain the old file and backup for rollback.

## Recommended implementation priority

| Priority | Stage | Reason/exit condition |
|---:|---|---|
| 0 | Preserve this audit and baseline build | No runtime change before the audit exists; baseline remains reproducible |
| 1 | Configuration bundle, typed snapshots, diagnostics and file generation | Foundation required by every later extraction; shipped bundle validates |
| 2 | MessageService, MiniMessage templates and ThemeService | Removes the broadest duplication with low gameplay risk; all global text routes through services |
| 3 | Extract class/global messages, scoreboards, bars, titles, sounds and particles | Completes presentation configuration without changing mechanics |
| 4 | Typed global gameplay/phase/Nexus/team/lobby/combat/progression settings | Removes high-impact constants; each domain receives typed objects |
| 5 | Generic item and menu definitions/factories | Enables nontechnical loadout/shop/GUI edits; existing layouts reproduce exactly |
| 6 | Split all 40 class files and migrate metadata/unlocks/loadouts/presentation | Preserve existing typed `*Settings`; avoid rewriting ability logic |
| 7 | Map configuration and map registry | Replace Coastal Java coordinates and one-map voting; activate only on new match/restart |
| 8 | Atomic `/anni reload`, diff/classification, rollback and status | Safe operational control after all consumers use snapshots |
| 9 | Versioning, backups and v4-to-bundle migration | Protect existing installations and customized class values |
| 10 | Configuration guide, architecture/project docs, exhaustive tests/final scan | No unexplained operator-facing literal remains in gameplay code |

## Acceptance criteria for the final audit

- Gameplay and class systems depend on typed immutable settings, semantic message ids, item definitions and menu definitions—not raw YAML paths.
- Raw operator YAML access exists only inside the configuration module.
- No player-facing text is constructed as an unexplained Java literal; dynamic data uses validated placeholders.
- All 40 classes have independent documented files and retain present default behavior.
- Global lifecycle, phase, Nexus, team, lobby, combat, resource, progression, boss, shop and map defaults are represented in commented configuration.
- Invalid reloads cannot partially alter a live server and always retain the last known good state.
- Restart-only and next-match changes are clearly reported.
- Default configuration reproduces the current plugin's behavior and presentation.
- `ConfigurationGuide.md`, `PROJECT.md` and `Architecture.md` explain ownership, validation, reload and migration.
- Clean build and complete test suite pass.
