# Gameplay Systems Audit

## 30 July 2026 implementation reconciliation

| System | Current implementation | Remaining verification | Priority |
|---|---|---|---|
| Map protection | `MapActionRegionPolicy` now drives place, break, ability, and water-flow decisions from each runtime instance's authored `GameMapDefinition`; the old origin-radius fallback is removed. `/anni debug region here` exposes the exact decision. | Live-check every authored protected region after publishing a workshop map. | P0 implemented |
| Water and farmland | Player/dispenser water placement and water-bottle filling are blocked in arenas. Existing water flows only through ordinary playable, unprotected blocks. Farmland trampling is cancelled for players and entities. | Verify unusual waterlogged blocks and piston/environment interactions on Paper. | P1 partial |
| Spawn protection | Four seconds by default; a valid same-game enemy melee/projectile attack revokes the attacker's protection. | Live-check attributed class-damage entry points that deliberately use the common combat pipeline. | P1 implemented |
| Crop growth | Wheat, carrots, potatoes, and beetroot receive one configurable 50% extra age step after natural growth. Nether Wart is excluded and maximum age is respected. | Confirm the owner-selected crop set and rate under a live farm load. | P2 implemented |
| Class item ownership | Ability items cannot be dropped, merged, container-moved, or emitted as death drops. Owned recall items use inventory then the existing stash. | Live-check full inventories and unusual container plugins. | P1 implemented |
| Modern locator bar | Match worlds disable the vanilla locator bar, preventing enemy and cross-instance player dots. | Paper 1.21.11 exposes a world gamerule but no supported per-viewer teammate-only dot filter; teammate-only dots remain unimplemented. | P3 platform-limited |

This reconciliation implements the owner-specified polish prompt and does not
claim that its unpublished numerical kit tuning is current official Shotbow
behavior. Existing official-source findings below remain the research ledger.

## July 2026 correction update

The plugin now replaces loaded arena Diamond Ore with Cobblestone until Phase 3, enforces matching pickaxe/shovel/axe/hoe and cobweb tools while exempting logs/planks/Nexuses, locks 64 Blaze Powder into brewing fuel slots, displays phase/time in a boss bar, permits timed concurrent adult boss spawns, uses a 15-second recent-hostile-damage fallback for potion/effect deaths, and provides persistent physical-currency Weapon/Brewing sign shops with the Phase-4 and Phase-5 stock gates. Diamond nodes are still discovered by loaded-chunk scanning until the map definition contains authored middle-mine locations; shop signs persist in block entities but are not yet typed map-package anchors.

Research snapshot: 15 July 2026. This audit deliberately excludes class ability research except where a game-wide system constrains a class. The target is modern public Annihilation after Rising Radium 4.2.0 and the 1.21.10 base update 5.0.0.

## Status and priority legend

- **Implemented**: the core official behavior exists, though presentation may still need live comparison.
- **Partial**: a usable subsystem exists but important official rules are absent or wrong.
- **Incorrect**: the current behavior directly contradicts an official rule.
- **Missing**: no game-wide implementation was found.
- **P0**: match-breaking correctness or a prerequisite for most other systems.
- **P1**: core match parity.
- **P2**: economy, map interaction, and combat-rule parity.
- **P3**: progression and player-facing parity.
- **P4**: polish, cosmetics, or an official detail that still requires live observation.

## Executive result

The plugin is a well-tested class framework inside a two-team match prototype. Its generic `TeamId`, phase flags, Nexus services, class lifecycle, and map bootstrap are reusable. The typed map contract now drives the owner-supplied Siege 1v1 bounds, center, maximum build height, Red/Blue spawns, Nexuses, protection regions, boss portal, and Nexus POIs. The actual match shell remains hard-coded in `AnnihilationPlugin`: only Red and Blue have runtime teams, compass targets, scores, and win state. Four-team match state is therefore still the next architectural prerequisite.

Two current behaviors remain P0 correctness defects independent of that migration:

1. Friendly melee/projectile damage is not cancelled.
2. The reward constants award 5/12 XP per kill, 10 per Nexus hit, 50 per win, and an extra 50 for destroying a Nexus; modern official base rewards are 3 per ordinary kill, 1 team-wide per Nexus damage in Phases 1–4, 2 in Phase 5, and 100 plus remaining-Nexus-health for a win. [XP]

The safest implementation order is: complete the newly introduced map/team
model with verified four-team data, add four-team lifecycle, repair
death/friendly-fire correctness, add official Nexus and phase
events, then economy and map interactables.

## Source reconciliation decisions

| Conflict | Sources | Selected behavior |
|---|---|---|
| Phase 5 Nexus bleed versus double damage | The 2017 Nexus Update introduced bleed; Obvious Osmium 2.16.0 explicitly replaced it with double damage; the current Game Summary also says double damage. [NU] [OS] [GS] | Double Nexus damage. The existing `GamePhase.PHASE_5` value is correct. |
| Combat NPC duration | The March 2020 update says the reconnect lock/NPC despawn was 10 seconds; the newer current Game Summary says an unsafe logout NPC lasts 15 seconds. [CL] [GS] | Official target remains 15 seconds. This deployment uses an explicit owner-requested, configurable 20-second default and records that divergence in `KnownDifferences.md`. A surviving normal-location body restores at its final location/health; a killed body drops eligible snapshot items once and forces base respawn. |
| Phase 3 joining | The original priority-queue post says no new joining from Phase 3; Fresh Lithium added active-premium joining through Phase 3 and the current Game Summary repeats it. [PQ] [CL] [GS] | Normal joining through Phase 2, active-premium joining through Phase 3, and already-queued players may enter later. Standalone premium identity must be an adapter/configuration boundary. |
| Maximum build height | The 2017 Nexus patch introduced per-map limits; the current Game Summary publishes Y=115 without explaining map exceptions. [NP] [GS] | Make height a required map property with an official Coastal/default value of 115. Do not hard-code a global event constant. |
| Boss ownership/reward wording | The Boss Wiki says the physical Boss Buff can be stolen by the team that picks it up and flags itself incomplete; Rising Radium describes kill-team Nexus healing and a highest-damage personal legendary drop. [BOSS] [RR] | Implement 4.2 kill-team healing and highest-damage legendary reward. Keep physical Boss Buff claiming as a separately testable ownership step until live behavior resolves the wording. |
| Boss soulbinding | The older Wiki reward section describes reward items as soulbound; Rising Radium explicitly says the new highest-damage special item is not soulbound. [BOSS] [RR] | Treat the new legendary drop as droppable; model Boss Buff shop items independently according to their current item definitions. |

## Match, lobby, teams, and maps

| System | Official behavior | Current implementation | Gap / recommendation | Priority |
|---|---|---|---|---|
| Match topology | Four teams—Red, Blue, Yellow, Green—occupy four map quadrants; last team with a living Nexus wins. [GS] | `TeamId` and `GameMapDefinition` support four values, but only verified Red/Blue map teams and runtime state exist. Target lists, scoreboards, readiness, and wins remain two-team. | Verify Yellow/Green anchors, then introduce data-driven per-team runtime state and remove Red/Blue branches incrementally. | P0 |
| Lobby | Players enter an Annihilation lobby, select a running/voting game, class, team, map vote, and preferences. [GS] [CA41] | Explicit main-lobby, current-voting, next-voting, late-staging and active-game routes exist. Phase 3 opens exactly one next-game ballot in the current voting world. Hosted creation supplies isolated protected pregame worlds, visibility/whitelist access and host cancellation. `/lobby` hard-cleans live state; during a running match it retains only instance identity plus a single-use exact rejoin snapshot. TAB visibility isolates main lobby and each Hosted UUID while combining Public voting and active play. | Concurrent Public voting still shares one physical voting world. Live multi-client route/TAB/rejoin verification remains. | P2 |
| Team joining | `/team join <color|player>` and the Nether Star join/queue teams during voting, P1/P2, or P3 for active premium. [GS] [CMD] | `/join red|blue` and the GUI stage ongoing-game entrants through team then accessible kit. Ordinary entry closes after P2; permission-adapted entry closes after P3; previously queued choices may enter later. | Add `/team` compatibility, random selection and four-team UI after verified map support. | P1 |
| Team balancing | Admission maintains team balance; eliminated teams are excluded from balance calculations. Historical official behavior permitted a maximum largest/smallest imbalance of four. [PQ] | Deterministic living-team admission exists, but by owner direction players freely choose either team and the chosen team may lead by two before its queue is used. | Owner override is intentional; retain configuration and do not describe the value as official. | P4 |
| Team queue | Queue max is four per team. Queued players may enter after normal join closes; leaving while queued removes the queue entry. Premium and reconnecting priority was officially ordered. [GS] [CA41] [PQ] | Scope-local per-team FIFO queues retain the exact chosen team, remove leavers, migrate next-vote entries, and admit after the normal phase cutoff. No forced team assignment occurs. Active-match disconnects reserve their existing team independently of this queue. | Historical maximum-four and premium/reconnect priority are intentionally not implemented. | P2 |
| Rejoin grace | Historical priority queue reserves a disconnected player’s team place for 90 seconds. [PQ] | A running participant keeps instance/team ownership and receives a one-use, owner-only snapshot for the life of that server process and game. The local empty-match grace is independently configurable and defaults to 30 seconds. | Add the official queue-priority/90-second admission semantics only after resolving them against the owner-specified 30-second empty-game lifecycle. Combat-NPC state must coexist with the reservation. | P1 |
| Random team | Modern selector offers Random; completing the game on the assigned team earns 50 base XP and tracks random-team games/rewards. [XP] [RR] | Missing. | Add random assignment only after balancing exists; persist whether the player stayed with the assigned team. | P3 |
| Team preferences | `/preferences` is the official settings surface; 5.0 adds sword-block, locator POI, and per-kit layouts. [GS] [V5] | `/prefs` only edits kit layouts. | Add typed preference categories. Do not infer undocumented automatic team-selection semantics. | P3 |
| Map voting | Four maps are offered before a game; `/vote map` or GUI selection can be changed. [MAPS] [CMD] | GUI contains Siege 1v1 only and `getWinningMapVote()` always returns the sole active map. | Add rotation provider, four-candidate ballot, vote replacement, tie policy, and `/vote map`. | P1 |
| Map rotation/rating | Modern rotation uses tiers/seasonal variants; players rate the completed map 1–5. [MAPS] | Missing. | Keep rotation selection behind an interface; add post-match rating after core map loading is safe. | P3 |
| Countdown | Voting presentation includes distinct sounds at two minutes, from 10 through 2 seconds, and while loading the map. [OS] | Match starts after a fixed five-second countdown when every configured Public team has the `lobby.yml` online minimum; the local default is one, so Siege 1v1 starts with one Red and one Blue player. This threshold is an owner-directed test setting, not an official claim. | Make countdown duration configurable and stateful, add documented sound cues, and cancel safely when readiness changes. Official sources audited here do not publish the complete start threshold. | P1 |
| Map loading/reset | The selected immutable template must load and match-specific changes must reset. [MAPS] | Siege 1v1 is bundled, safely installed into `annihilation_siege_1v1`, and loaded/validated against every configured team through `GameMapBootstrap`; tracked block changes are restored. An admin editor can now persist active-map spawn, Defender, Rift, and Nexus anchors with validation and rollback, but it does not yet import/register an arbitrary template. | Add disposable per-match world instances, a versioned import/registration workflow, and four-team/feature validation before enabling a four-team map. | P0 |

## Nexus, phases, and win state

| System | Official behavior | Current implementation | Gap / recommendation | Priority |
|---|---|---|---|---|
| Nexus health/damage | Every Nexus starts at 75 HP and loses one per hit; P1 is invulnerable and P5 doubles each hit. [GS] [OS] | Correct for two Nexuses through `GamePhase`. Any tool can trigger the custom break listener. | Generalize health into per-team state and ensure dead Nexuses cannot be repaired. | P0 |
| Nexus sounds | A hit plays a loud anvil sound near the base and a lighter note-block sound farther away. [GS] | No Nexus hit sound. | Add team-aware near/far sound routing; exact radius/volume remains a live-verification setting. | P2 |
| Nexus announcements | Damage and final hitter are announced with team-colored names; final hit destroys the Nexus block. [OS] | Every hit is globally broadcast, with selectable messages; destruction omits the final hitter from the destruction line. | Avoid chat spam if live behavior only alerts affected players, include the final hitter, and retain cosmetic hook. Verify audience live. | P3 |
| Eliminated team | Destroyed-team survivors remain alive and can attack, but no longer respawn. [GS] | Destroying either Nexus immediately declares the other of two teams winner. | Four-team elimination state must stop respawns without removing living players; win only when one living Nexus remains. | P0 |
| Phase clock | P1–P4 last ten minutes; P5 lasts until a winner. [GS] | Implemented: ten-minute P1–P4 and indefinite P5. | Preserve in a match clock service rather than the monolith. | P1 |
| Phase announcements | Phase changes announce their feature; P3 diamonds/witches, P4 boss/blaze powder, P5 double damage/netherite sword. [GS] | Titles/chat text exist. Only P4 starts prototype boss; P3 features and phase-gated shops do not activate. | Publish phase events and let feature services subscribe idempotently. | P1 |
| Phase 3 resources | Diamonds appear at central configured mine(s), and one Witch area activates per team. [GS] [BOSS] | Existing map diamond ore can be mined in every phase; no witches. | Map definition needs diamond nodes and Witch spawns; hide/replace diamond nodes until P3. | P1 |
| Phase 4 | Random boss/portal activates and blaze powder appears for 15 gold. [GS] [SHOP] | One hard-coded portal and prototype Fairy Warlord Zombie activate. The Brewing Shop hides Blaze Powder until Phase 4, then sells it for 15 physical Gold Ingots. | Replace the prototype boss/portal with map features and the official boss director. | P1 |
| Phase 5 | Nexus damage doubles and a Netherite Sword becomes available for 10 diamonds. [GS] [SHOP] [CA41] | Double damage works, and the Weapon Shop hides then revalidates the native Netherite Sword before charging 10 physical Diamonds in Phase 5. | Live-verify the complete phase transition and purchase presentation. | P3 |
| End condition/rewards | Last living Nexus wins; winners get 100 base XP plus remaining Nexus HP, eliminated teams receive placement XP, and random-team players receive 50. [GS] [XP] | Two-team winner gets 50 XP; no health, placement, or random bonus. | Centralize reward events and use official base values before multipliers/rank points. | P1 |
| Ending phase | Thirty seconds after victory, sneaking players may enter a final boss fight. [OS] | Thirty-second closing bar exists, then all players return to lobby; no final boss opt-in. | Add as P4 parity after ordinary boss system. | P4 |

## Player lifecycle, combat, and restrictions

| System | Official behavior | Current implementation | Gap / recommendation | Priority |
|---|---|---|---|---|
| Friendly fire | Teams cooperate; class/team targeting and the objective assume teammates cannot damage one another. [GS] | Same-team direct/projectile attacks are allowed by the monolithic listener. Class damage uses team services independently. | Cancel player-attributed friendly damage before combat tags/effects; add melee/projectile tests. | P0 |
| Death drops | Normal gear drops; soulbound/class items do not transfer. Fresh-spawn kills are excluded from XP/stats for roughly 30 seconds. [CL] [NU] | Ability/default starter items are removed from drops; ordinary gear drops. Fresh-spawn service exists for classes but generic rewards ignore it. | Introduce one item policy and one anti-farm reward eligibility service. | P1 |
| Respawn | Living-Nexus players respawn at team spawn with selected class; eliminated-team players leave play when they die. [GS] | Red/Blue always respawn while RUNNING, even if their Nexus would be dead (the game currently ends first). | Gate respawn on team Nexus state; dead-team players become lobby/spectator according to match policy. | P0 |
| Spawn protection | Official PvP immunity lasts five seconds and ends when the player leaves spawn or deals damage. [CL] | Implemented for initial match spawn, late entry and respawn. Enemy damage is cancelled; attacking or leaving the configured own-base protection region revokes it. `FreshSpawnService` remains separate. | Live-verify exact region boundary presentation and projectile attack timing. | P3 |
| `/kill` | Allows deliberate respawn and should not award ordinary combat credit; official updates have class-specific exclusions. [OS] | Implemented, with special stats handling based on a five-second combat tag. | Reconcile attribution and inventory with the unified death service; do not count an untagged `/kill`. | P2 |
| Combat tagging | Unsafe combat logout leaves an attackable NPC; enemies, not teammates, can kill it. [NU] [CL] [GS] | Five-second timestamps only affect Scout/class checks and `/kill` stats. No NPC. | Implement a combat session and NPC ownership service independent of class cooldowns. | P0 |
| Safe logout | `/hub`, `/al`, or `/logout` preserve the player’s map location. Unsafe disconnect creates a 15-second NPC; surviving NPC returns player to that location, killed NPC drops loot and forces base respawn. [GS] [CL] | Implemented through the existing one-use rejoin reservation. Untagged normal-location leaves retain the exact safe snapshot without an NPC. Combat-tagged leaves create one 20-second configurable `[LOGGER]` body; a valid same-instance enemy kill drops eligible stored items once and changes rejoin to normal kit respawn, while survival restores the body's final location and health. Enemy-base/Nexus leave behavior follows the later owner specification: untagged leaves lose gear without a body; tagged bodies can be looted only by a valid enemy kill, but survival still deletes gear and forces kit respawn. Disconnect, kick and `/lobby` share the same path; terminal cleanup never drops loot. | Process-restart persistence is intentionally absent. Live multiplayer checks remain for rendering, client interaction, chunk retention and simultaneous final-hit/reconnect timing. | Complete (owner duration override) |
| Combat system | Current base runs custom old-style PvP principles; 4.0 changed overlapping hits so a later higher-damage hit adds the remaining damage. 5.0 restores optional sword blocking for 50% reduction. [MCU] [V4] [V5] | Uses Paper combat plus class-specific final-damage utilities. `BlockingItemService` exists for a class, not generic sword blocking. | Treat full combat emulation as a dedicated, high-risk module; first add optional sword blocking and test damage attribution. | P2 |
| Enchanted golden apple | Gives Absorption IV 2:00, Regen III 0:30, Fire Resistance 5:00, Resistance I 3:00; three uses within three minutes trigger a two-minute lockout. Cannot be off-hand. [GS] [CL] | Vanilla consumption unrestricted. | Intercept consume/off-hand placement and own a rolling-window limiter/effect normalization. | P2 |
| Ender Pearls | Ten-second cooldown; cannot enter enemy protection but may leave it or enter own protection; projectile expires after 90 seconds. [SHOP] [OS] [CA41] | Vanilla pearls unrestricted. | Add throw cooldown, projected destination validation, owner/team region checks, and timed projectile removal. | P2 |
| Off-hand/items | Historical current rules restrict off-hand to food and, at that time, shields; shields were later removed from spawn kits. 5.0 allows a preference tradeoff between sword blocking and off-hand eating. [CL] [OS] [V5] | Common class loadout still includes a Shield and arbitrary items can be moved off-hand. | Resolve the common-loadout Shield discrepancy and enforce the modern preference/item policy centrally. | P2 |
| Spectators | Eliminated/dead players must not affect combat, rewards, bosses, or map state; 5.0 fixed boss loot reaching lobby players. [GS] [V5] | No explicit match spectator model; non-team lobby players are protected from PvP but can coexist with match state. | Add `MatchParticipantState` (`ALIVE`, `ELIMINATED_ALIVE`, `SPECTATING`, `LOBBY`) and gate every match event. | P1 |

## Resources, building, and world rules

| System | Official behavior | Current implementation | Gap / recommendation | Priority |
|---|---|---|---|---|
| Adventure/tool rules | Players use Adventure mode and need the matching tool category; Nexus is the exception and protected Nexus land is unbreakable. [GS] | Arena players are forced to Survival. Only ores have pickaxe-tier checks; most blocks use vanilla Survival behavior. | Add a central harvest-policy listener before changing game mode to Adventure; cover shovel, pickaxe, axe, shears/sword mappings. | P1 |
| Infinite resources | Mine and food resource nodes regenerate instead of depleting. [GS] | Ores become Cobblestone and respawn by hard-coded material timers; melons respawn after 10 seconds; logs and gravel have custom drops but generic removed blocks do not regenerate. | Define map resource nodes/types and source-backed timers. Current exact ore timers are locally invented and must remain documented until official/live verification. | P1 |
| Raw ore drops | Iron/Gold ore drop Raw Iron/Raw Gold; deepslate variants are supported. [CA41] | Implemented. | Add custom Fortune and item-policy integration. | P2 |
| Diamond activation/Fortune | Diamond mines activate in P3. Diamond Fortune uses the official probability table rather than vanilla. [GS] | Diamonds mine in all phases and always award one before class modifiers. | Gate configured diamond nodes and implement the exact Fortune I–III distribution. | P1 |
| Log conversion | Right-clicking held logs converts them into planks. [CL] | Implemented, but placing any log is cancelled and converted too. | Verify whether official placement should remain possible; right-click conversion is authoritative, forced placement conversion is not documented. | P3 |
| Natural mobs | Natural mob spawning is disabled so gunpowder cannot be farmed from Creepers; Witch is an explicit feature. [CL] | Complete global automatic-spawn prevention: spawn flags/game rules plus pre-spawn and creature-event guards cover hostile, passive, chunk-generation, patrol, raid, jockey and related automatic reasons. Explicit plugin/command/egg sources remain available for bosses and the future Witch. | Live-verify no Paper spawn reason bypasses the guard during a complete match. | P3 |
| Void/map border | Maps are surrounded by void; some maps deliberately expose void inside the playable border. Fluids/building must not extend outside allowed map space. [GS] [OS] | Siege's configured rectangular bounds cancel outward fluid and placement, but the supplied build world contains ordinary terrain outside those bounds. | Support non-rectangular/inside-border void maps and eventually crop or void-fill disposable runtime instances. | P1 |
| Build height | Current published cap is Y=115; older official patch supports per-map heights. [GS] [NP] | Map definition supplies 115 and ordinary block placement now enforces it. Fluid growth and class-generated blocks do not yet share the rule. | Route every world mutation through the same per-map height policy. | P1 |
| Protection zones | Nexus/base land is protected. Enemy pearls cannot enter; several classes/items have special own/enemy-zone rules. [GS] [OS] | Verified Red/Blue rectangles now come from typed per-team map regions; an erroneous legacy 200-block sphere around world origin still affects all plugin worlds. | Expand typed region roles (`NEXUS`, `SPAWN`, `BASE`, `BUILD_DENY`), add team ownership, and remove the origin sphere. | P0 |
| Weather/time | Dynamic rain/snow uses non-vanilla timing, extinguishes fire, affects invisibility visibility, and enables Riptide; lobby remains clear. [GS] [CA41] | Arena weather cycle is vanilla-enabled; time is fixed noon. Lobby/voting clear. | Add dynamic weather scheduler and integrations; exact duration distribution is unpublished and must be configurable/live-verified. | P2 |

By explicit owner direction, ordinary Nether/End dimensions and travel,
vanilla Minecraft advancements, fire spread/block consumption, and natural
creature spawning are disabled server-wide. This is private-server environment
policy rather than a newly claimed Shotbow rule. Authored class and boss
portals remain exceptions because they route to normal plugin-owned worlds.
Paper configuration basis:
[global configuration](https://docs.papermc.io/paper/reference/global-configuration/),
[Bukkit configuration](https://docs.papermc.io/paper/reference/bukkit-configuration/),
and [Spigot advancement configuration](https://docs.papermc.io/paper/reference/spigot-configuration/).
| Round cleanup | Player blocks, temporary features, entities, and resource replacements must reset for the next template match. [MAPS] | Ordinary block changes and several class objects restore; scheduled ore tasks can outlive local maps until their callbacks, and many future features have no shared lifetime. | Add match-scoped world mutation registry and cancelable resource tasks. | P1 |

## Economy, shops, brewing, and map interactables

| System | Official behavior | Current implementation | Gap / recommendation | Priority |
|---|---|---|---|---|
| Gold economy | Mine/smelt Raw Gold into ingots and spend ingots at in-map shops; Netherite Sword uniquely costs diamonds. [SHOP] [CA41] | Persistent sign shops now consume exact physical Gold Ingots across storage; the Netherite Sword consumes Diamonds. The existing `/shop` remains the separate XP class shop. Payment/reward is an atomic simulated inventory snapshot. | Live-verify rapid concurrent interaction and official feedback presentation. | P3 |
| Weapon shop | Official stock/prices: iron armor 3/5/5/3, sword 1, Bow 1, 16 arrows 1, 10 steak 5, cake 1, cobweb 1, three XP bottles 2, Pearl 35, milk 5, Team Door 10, Sponge 5, Delaying Block 20, P5 Netherite Sword 10 diamonds. [SHOP] | Exact stock, quantities, physical prices, fixed 54-slot layout, persistent sign entry, overflow rejection, and Phase-5 hiding/revalidation are implemented. Team Door and Delaying Block intentionally return named vanilla placeholders until their global mechanics exist. | Replace the two localized reward providers when the game-wide objects are complete; type shop anchors in map manifests. | P2 |
| Brewing shop | Official ingredient/bottle/private-stand prices; Blaze Powder appears in P4 for 15 gold. [SHOP] | Exact ingredient/bottle stock, fixed 36-slot layout, persistent sign entry, physical prices, and Phase-4 Blaze Powder hiding/revalidation are implemented. The purchased stand is still an ordinary stand. | Implement the official private Brewing Stand ownership/placement rules and type shop anchors in map manifests. | P2 |
| Enchanting level charge | The audited official sources do not yet publish current fractional-progress/full-level charging semantics. | Owner-directed compatibility rule now charges the complete displayed requirement from the pre-enchant level snapshot; a level-30 enchant leaves a level-30 player at zero and clears bar progress. | Live-compare fractional progress and event ordering against Shotbow before presenting the rule as official. | P3 |
| Potion recipes | Vanilla-style ingredients are sold; gunpowder/glowstone are normally Witch/map/Alchemist-only. Splash Health II is not brewable; enhanced potions are Alchemist-specific. [SHOP] [CL] | Paper vanilla brewing plus Alchemist class behavior; no global recipe restriction. | Add brewing policy and recipe tests before shops expose ingredients. | P2 |
| Private brewing stand | Costs 10 gold, only owner may use it; enemies can break it; cannot be placed within 30 blocks of a Nexus. [SHOP] [NP] | Missing. | Implement placed-object ownership using the existing class object-index patterns, but with match lifetime. | P2 |
| Ender Furnace | One per team; only own team’s block opens a private inventory, shows particles/message, and smelts 40% faster plus 10% each phase to 80% in P5. [GS] [CA41] | Missing. | Map feature plus per-player persistent match inventory and phase-aware furnace scheduler. | P1 |
| Class portals | One or two Nether Portals per base; only own team portal works and changes class. [GS] [CL] | Own-team portals are registered per instance from map-template block regions, retargeted to each clone, validated for Nether Portal blocks and resolved through the player's owning game. The owner-directed interaction requires an uninterrupted 20-tick dwell, exits the portal before opening the selector, and permits immediate retry after an unselected close. Connected interiors authored in the active map/workshop survive publication. Normal `/kit` is disabled; an explicit operator testing permission remains. | Live-verify the one-second dwell, stable selector, and enemy/no-team behavior in simultaneous Public/Hosted clones. The exact modern official warm-up duration remains uncaptured. | P2 |
| Boss portals | Two, rarely more, predetermined map locations open in P4 and point to the selected boss arena. [BOSS] | Two standard validated 3-by-3 End portal anchors (`central` and `secondary`), exact block restoration, and travel to the isolated configured boss world are implemented. Frame-ring anchors and boss-world destination anchors can be authored in the active map or a workshop and survive publication. | Add official queue behavior and live-verify concurrent entry/return presentation. | P1 |
| Launch pads | Stone pressure plate over Iron/Redstone Lamp/Diamond launches forward at 2x/3x/4x. Multiple players may use one simultaneously. Five-second fall immunity and pad lockout. [GS] [OS] [CA41] | Missing globally. | Reuse timed fall immunity; identify structure on pressure activation and apply configurable vectors. | P2 |
| Jump pads | Stone pressure plate over Emerald/Gold launches upward at 1.2x/1.4x with same five-second immunity/lockout. [GS] [CA41] | Missing globally. | Implement beside launch pads as data, not separate event branches. | P2 |
| Team Doors | Placed Iron Door becomes two team-colored glass panes; teammates pass, enemies can break/collect and receive Mining Fatigue for five seconds per hit; spacing is three blocks. Teammate break returns it to placer. [SHOP] | The Weapon Shop sells a named vanilla Iron Door through a localized placeholder reward provider; placement mechanics remain missing. | Generalize placed defense ownership/spacing/drop policy, then replace only the shop reward provider. | P2 |
| Delaying Blocks | Enemy breaking within five blocks receives Mining Fatigue II (Engineer I); spacing eight friendly/three enemy; ownership/drop return mirrors Team Doors. [SHOP] [OS] | Builder has its class implementation; the Weapon Shop currently sells the requested named vanilla Sea Lantern placeholder through a localized provider. | Extract/reuse the game-wide item factory and replace only the placeholder provider. | P2 |
| Sponge | Weapon shop sells Sponge for five gold. Official audited sources do not define an extra custom mechanic. [SHOP] | The Weapon Shop sells an ordinary Sponge for five physical Gold Ingots. | No extra mechanic should be added without a newer official source. | P3 |

## Bosses and Witch

| System | Official behavior | Current implementation | Gap / recommendation | Priority |
|---|---|---|---|---|
| Boss selection | P4 randomly selects Celariel, Firwen, Wither, or Tarus and announces the selection/timer. [BOSS] [RR] | Owner-directed milestone roster is exactly The Wither, Celariel, and Firwen; it prevents consecutive duplicates and permits one active encounter. Tarus remains an inactive catalogue source, not spawnable. | Final roster reconciliation remains blocked on the later boss-map/AI milestone. | P1 |
| Boss phases/queue | Since 4.2 bosses enter a harder second phase below 50% HP; scoreboard and boss messaging expose selection/timer, and a boss queue system coordinates attempts. [BOSS] [RR] | Isolated arena state, boss bar, bounded forced chunks, exact portal lifecycle, five-minute respawn cooldown, removal recovery, and cleanup are implemented. Advanced phases and queue semantics are not. | Add boss-specific AI/phases and queue policy without replacing the lifecycle state machine. | P1 |
| Boss rewards | Kill team receives team benefit; highest damage gets a random boss-specific, non-soulbound legendary; boss drops enough vanilla eXP for level 30. [RR] | Encounter-local overkill-clamped damage chooses one deterministic top contributor and rolls exactly one fixed-pool Legendary to inventory or `/stash`. Physical claim-star pickup gives each eligible online teammate one unique one-choice Boss Buff token. Vanilla boss XP remains disabled by milestone requirement. | Add the separately audited official level-30 eXP only if the owner supersedes the current zero-vanilla-drop staging rule. | P1 |
| Nexus boss heal | Boss victory heals team Nexus by +5 below 5 HP, +4 from 6–15, +3 from 16–25, +2 above 25, max 75 and max 10 healed per game. [RR] | Missing; one prototype pickaxe can heal during enemy Nexus hits. | Implement in boss reward service and track per-team game cap. | P1 |
| Boss Buff shop | Claim gives every teammate one Boss Buff to open special armor/weapon/potion shop; overflow goes to `/stash`. [GS] [BOSS] | Complete: fixed 54-slot one-choice shop, unique match/team tokens, atomic full-fit redemption, 16 factory rewards, secure GUI, and implemented normal-item abilities. | Live multiplayer GUI, potion, armor-break, and OCM interaction verification remains. | P3 |
| Witch miniboss | P3 spawns a vanilla Witch at one designated area per team; it returns if it wanders, drops either one Glowstone Dust or one Gunpowder, and respawns 30 seconds after death with lightning. [BOSS] [NU] | Missing; natural spawning is disabled. | Add one `WitchFeature` per team in map definition and deterministic respawn ownership. | P1 |

### July 2026 boss milestone status

The prior table describes the removed prototype. The plugin now has a
match-scoped single-encounter director, typed placeholder factories, multiple
validated End-portal anchors, an isolated configured boss world, a
player-attributed and overkill-clamped damage ledger, exact boss-specific
Legendary pools and abilities, a physical atomic team-claim star, unique
one-choice team tokens, the fixed Boss Shop, and the reusable `/stash`
overflow path. Phase-two boss abilities, the official modern four-boss roster,
Nexus healing, boss queue semantics, and the official level-30 vanilla
experience reward remain open. Sources and their conflicts are unchanged:
[BOSS] and [RR] remain the official basis; this milestone's The
Wither/Celariel/Firwen roster, detailed item specification, and
zero-vanilla-drop rule are owner-directed staging requirements.

Own-team class portals are also implemented through the normal Nether-portal
warm-up. Portal class changes reuse the established class lifecycle, retain
earned state, and exchange only PDC-tagged class starter items. Portal
locations are map-authored rather than inferred from arbitrary Nether portals.

## UI, chat, statistics, and progression

| System | Official behavior | Current implementation | Gap / recommendation | Priority |
|---|---|---|---|---|
| Scoreboard | In match, team Nexus state, phase/time, and modern boss timer/state are visible. [GS] [RR] | Shotbow-inspired main/voting/team-selection/active/spectating sidebars render configured teams and instance-owned Nexus/phase state. Phase/boss/end bars have per-instance viewer indexes and require matching route plus approved arena/boss world. Public boss names/states and absolute `MM:SS` cooldowns are authoritative. | Connect a per-Hosted-game boss lifecycle before displaying Hosted boss names or cooldowns; those viewers currently receive the honest public-safe unavailable state in P4+. Exact pixel spacing still needs live comparison. | P2 |
| Tab list | Team-aware Annihilation tab presentation exists; official 2.16 specifically fixed cross-mode TAB output. [OS] | Viewer-specific TAB scope and instance-prefixed scoreboard teams isolate player visibility and nametag colours between Public, Hosted and main-lobby contexts. No dedicated header/footer/order. | Add exact header/footer/order after live modern capture. | P3 |
| Titles/action bars/sounds/particles | Phase/start/end titles, countdown/map-load sounds, Nexus alerts, feature particles, and interaction feedback are part of official presentation. [GS] [OS] [CA41] | Public start/phase/kill/Nexus/boss messages and titles are instance-audienced. Tagged ability items display only green `Ready` or yellow whole-second cooldown. Many prototype particles remain; countdown and Nexus sounds are absent or wrong. | Continue extracting presentation ports fed by domain events and live-verify exact sounds/particles. | P3 |
| Chat formatting | Default chat is team-only; prefix `!` sends global chat. Team-colored names appear in objective announcements. [CMD] [OS] | No chat listener; server default is global. | Implement team/global audiences, dead/spectator policy, and cancellation-safe formatting. | P1 |
| Kill feed | Enemy kills broadcast with selectable message/sound/visual cosmetics. [COS] | Global custom kill message, three local cosmetic categories, and some effects exist. | Preserve, but feed from authoritative kill attribution and anti-farm state. | P3 |
| Compass/locator | Classic class compass cycles enemy Nexuses. In 5.0 the locator bar shows configurable map POIs—Nexuses, coal/iron/gold by default—and `/find <type>` focuses the closest requested POI, including boss portal. [V5] | Shared class Nexus Compass cycles Red/Blue. No locator POI registry or `/find`. | Map definition must expose typed POIs; add locator presenter with client-version fallback and four Nexus targets. | P2 |
| Stats | `/stats show <online player>` exposes current/lifetime statistics including per-Nexus damage, heals, boss kills, random-team games; modern lobby has monthly/lifetime leaderboards. [CMD] [NU] [OS] [RR] | Local YAML tracks kills, bow kills, deaths, wins/losses, Nexus hits/final blows/heals; GUI and HTTP API exist. Values are not official event semantics and no monthly boards. | Define stat IDs/event ledger, migrate local fields, add `dado`, boss/random stats, monthly aggregation. | P3 |
| XP rewards | Official base table covers kills, defend/rush/avenge kills, team-wide Nexus damage, placement, win, health bonus, boss, and random team. Multipliers round up. [XP] | Existing spendable kit XP retains the older local actor-centric values. A separate owner-specified Rank XP policy now rewards validated kills/assists/defence, actual Nexus health/destruction, active minutes and eligible results with repeat/cap protection. | Do not represent the owner-specified Rank XP amounts as Shotbow's account-XP table. Complete missing official kit-XP reward events separately without coupling the ledgers. | P2 |
| Rank progression | Rank points equal base XP before multiplier and unlock classes/cosmetics/clan milestones at documented thresholds; promotion has message, broadcast, sound, and reward. [RANK] | Functional owner-specified 22-rank lifetime `rank_xp` system: `/rank`, offline profiles, `/rankadmin`, configurable promotion presentation, events, versioned persistence, match sessions, rank class access and tests. Its thresholds/rewards intentionally differ from the audited official ladder. | Live-verify event ingestion and decide explicitly whether a future official-mode profile should coexist with or replace this private-server ladder. | P3 |
| Achievements/cosmetics | Modern documented meta progression is ranks, statistics/leaderboards, random-team milestones, and purchasable/unlocked kill/Nexus cosmetics. No separate current Annihilation achievement catalogue was found in the audited official category. [RANK] [COS] [RR] | Small local cosmetic catalogue; no achievement engine. | Do not invent achievements. Implement explicitly documented rank/random/cosmetic unlocks first and revisit only with an official current source. | P4 |
| Soulbound/item restrictions | Starter/class items and many Boss Buff items are soulbound; they cannot be dropped/transferred or inserted into containers such as decorated pots. Extracted/modern legendary items can explicitly be non-soulbound. [BOSS] [CA41] | Ability items cannot drop; default kit items are deleted on drop/death. Container transfer is not governed by one global policy. | Add namespaced `ItemPolicy` with drop, death, inventory, container, class, and round lifetimes. | P1 |
| End-of-game persistence | Stats/rewards save at match end; lobby leaderboards and `/stats show` expose them. [RR] | YAML is saved frequently and at game end; HTTP stats service exists. Rank XP uses per-player result idempotency in the active match and saves every accepted ledger mutation. | Persist full match identity/result commits before restart recovery is introduced; current administrative abort/restart never replays a result. | P2 |

## Required map feature contract

Do not recreate maps yet. A map loader must be able to represent and validate the following before additional official templates are added:

| Feature | Required data | Source |
|---|---|---|
| Identity/template | Stable map ID, display name, template resource/version, rotation tier/seasonal tags, author/rating metadata | [MAPS] |
| Bounds | Playable region(s), build region(s), intentional internal voids, maximum build Y, arena center | [GS] [NP] [OS] |
| Teams | Four team IDs; spawn points/facing; Nexus block and protected Nexus/base/spawn regions; Ender Furnace; class portals; shop anchors | [GS] [SHOP] |
| Resources | Typed regenerating nodes, original block, phase gate, drop/respawn policy; central diamond mine groups | [GS] |
| Witch | One spawn/containment point per team, return radius, lightning presentation | [BOSS] [NU] |
| Boss | Two or more portal anchors, boss arena/instance target, queue entry/exit, POI | [BOSS] [RR] |
| Movement | Optional prebuilt and player-built launch/jump pad support; region rules used by movement classes | [GS] [CA41] |
| Points of interest | Nexuses, coal/iron/gold mines, boss portals, and extensible typed POIs for locator bar and `/find` | [V5] |
| Validation | Every configured block/region is in the expected world, four spawns and Nexuses have solid anchors, feature references are unique, required team features exist | Project safety requirement derived from the official feature set |

`GameMapBootstrap` validates every team declared by `GameMapDefinition`, while Siege 1v1 deliberately declares only verified Red/Blue coordinates. Template selection and the boss activation pad are configuration-driven. Per-team respawn, Defender Warp, Rift enemy-land, Nexus, class-portal, and boss-entry anchors can now be authored in an active map or isolated workshop; nested portal world references are retargeted during publication. The generic feature contract and POI types exist; resource, typed shop, furnace, Witch, and complete boss-arena feature validation remain incomplete. Unsupported or unknown features must fail validation or remain explicitly disabled.

## Implementation sequence

1. **P0 map/team foundation (started)** — immutable map, team, region, portal, and POI definitions now own the verified Siege 1v1 anchors, map bounds, build cap, and existing coordinate queries. Feature-specific definitions and a separate verified four-team map remain.
2. **P0 four-team match state** — per-team Nexus/alive/player state, four scoreboard teams, joining/readiness, elimination, respawn gate, and last-Nexus win condition. Do not invent Yellow/Green anchors for the intentionally two-team Siege arena.
3. **P0 lifecycle correctness** — friendly-fire cancellation, persistent match membership, rejoin reservation, combat sessions/NPC, safe logout, reconnect outcome.
4. **P1 phases/resources** — phase events, P3 diamond/Witch activation, map-scoped resource nodes and cleanup.
5. **P1 Nexus/rewards** — sounds, final hitter, official XP/rank/placement/health rewards, idempotent match results.
6. **P1 shops/furnace/portals** — physical gold shops, brewing rules, Ender Furnace, own-team class portals.
7. **P1 boss director** — map portals/queue, four-boss registry, second phases, damage ledger, Nexus healing, team/personal rewards.
8. **P2 universal items/movement** — Pearls, apples, Team Doors, Delaying Blocks, pads, Fortune, soulbound/container policy.
9. **P3 presentation/progression** — team/global chat, tab, POI locator and `/find`, stats/leaderboards, promotions, cosmetics.

## Official sources

[GS]: https://wiki.shotbow.net/Annihilation_Game_Summary "Annihilation Game Summary"
[SHOP]: https://wiki.shotbow.net/Annihilation_Shops "Annihilation Shops"
[MAPS]: https://wiki.shotbow.net/Annihilation_Maps "Annihilation Maps"
[BOSS]: https://wiki.shotbow.net/Annihilation_Bosses "Annihilation Bosses"
[CMD]: https://wiki.shotbow.net/Server_Commands "Server Commands"
[XP]: https://wiki.shotbow.net/Shotbow_XP "Shotbow XP"
[RANK]: https://wiki.shotbow.net/Annihilation_Ranking_System "Annihilation Ranking System"
[COS]: https://wiki.shotbow.net/Annihilation_Cosmetics "Annihilation Cosmetics"
[CAT]: https://wiki.shotbow.net/Category:Annihilation "Annihilation category"
[CA41]: https://shotbow.net/forum/threads/annihilation-update-chunky-arsenic-4-1-0.429121/ "Chunky Arsenic 4.1.0"
[RR]: https://shotbow.net/forum/threads/annihilation-update-rising-radium-4-2-0.431767/ "Rising Radium 4.2.0"
[V5]: https://shotbow.net/forum/threads/annihilation-base-1-21-10-update-5-0-0.432382/ "Annihilation Base 1.21.10 Update 5.0.0"
[V4]: https://shotbow.net/forum/threads/annihilation-base-1-20-4-update-4-0-0.426994/ "Annihilation Base 1.20.4 Update 4.0.0"
[OS]: https://shotbow.net/forum/threads/annihilation-update-obvious-osmium-2-16-0.415696/ "Obvious Osmium 2.16.0"
[PQ]: https://shotbow.net/forum/threads/priority-queue.391198/ "Priority Queue"
[CL]: https://shotbow.net/forum/threads/annihilation-update-changelog.399721/ "Official consolidated Annihilation changelog"
[NU]: https://shotbow.net/forum/threads/nexus-update.378994/ "Nexus Update"
[NP]: https://shotbow.net/forum/threads/nexus-update-patch.380350/ "Nexus Update patch"
[MCU]: https://shotbow.net/forum/threads/major-combat-update.390673/ "Major Combat Update"
