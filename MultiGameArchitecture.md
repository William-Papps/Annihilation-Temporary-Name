# Multi-Game Architecture

## Purpose

This document is the implementation contract for migrating the existing
single-match Annihilation runtime to isolated Public and Hosted game instances.
The migration follows the milestone order in the owner specification. A
milestone is not described as complete until its implementation and isolation
tests pass.

## Repository audit

The audit was performed before Milestone 1 changes.

| System | Current owner | Current constraint | Migration boundary |
|---|---|---|---|
| Match lifecycle | `AnnihilationPlugin` and its `RoundState` | One waiting/countdown/running/ending match | `GameInstance.lifecycle()` becomes authoritative per match |
| Phase state | `ClassFramework` owns one `GamePhaseState` | One phase timeline for the server | Each `GameInstance` owns a distinct phase state; class queries resolve the player's owning instance |
| Nexus state | Two plugin integer fields | Red/Blue only and globally shared | `GameNexusState` owns starting/current health per configured team |
| Teams | Main Bukkit scoreboard teams | Membership is server-global | `GameTeamState` is authoritative; Bukkit teams become presentation only |
| Kits | One established `ClassFramework` | Runtime services and active-player maps are global | Do not rewrite kits; resolve phase, team, Nexus and map access through the owning instance while retaining exclusive player ownership |
| Kit unlocks and kit XP | YAML-backed maps in `AnnihilationPlugin` | Reward calls are not category-aware | All match reward entry points consult `GameRewardPolicy` |
| Rank XP | `RankMatchService` and YAML `rank_xp` | One active rank match | Public instances may run rank sessions; Hosted instances never do |
| Lobby and voting | One `lobby` world, one `voting` world, one vote map | Cannot stage multiple games | Milestones 3 and 4 introduce explicit player contexts and voting instances |
| Scoreboards | Rebuilt by `AnnihilationPlugin` | Read singleton phase/Nexus/team state | Instance presentation reads an owning instance; lobby presentation reads registry summaries |
| Maps and worlds | `MapConfigurationSettings`, `GameMapBootstrap` | One mutable active map world | Milestone 2 adds a template registry and disposable world copies |
| Inventory transitions | Direct clears and kit/lobby grants | No typed context transition | Milestones 3–5 introduce a routing service and rejoin snapshots |
| Disconnect/reconnect | Quit removes team and aborts the round | No rejoin session | Milestone 5 adds instance-owned rejoin sessions and abandonment grace |
| Persistence | `playerdata.yml`, schema 4 | Category player aggregates and completed session journal | Legacy flat totals migrate into Public only; every new write has a mandatory category |
| Stats API and Discord | Embedded schema-2 `/stats` HTTP endpoint and bot `/stats` command | Explicit Public/Hosted query | Clients reject stale or cross-category payloads |
| Commands and GUIs | Plugin executor plus internal `InventoryHolder` types | Most menus are nested in the plugin | New menus use dedicated holders/services and validate owner, instance and revision |
| Tests | JUnit, MockBukkit, pure service tests | Strong kit/map/rank coverage; no instance tests | Each milestone adds pure isolation tests before Paper integration tests |

## Target ownership

`GameInstance` is the aggregate root for one match. It owns its identity,
category, lifecycle, world identifier, map identifier, host/visibility, phase,
participants, spectators, teams, Nexuses, kit rules, modifiers, whitelist,
timestamps, voting-unlock state, and scheduled-task scope.

`GameInstanceManager` is the only registry and player-ownership authority. It
rejects duplicate UUIDs, display IDs and active world IDs. One player cannot be
claimed by two instances. Removing an instance removes all indexes and cancels
only that instance's tasks.

`GameRewardPolicy` is selected solely from the explicit `GameCategory`:

- `PUBLIC` awards rank XP, kit XP and progression and records Public stats.
- `HOSTED` awards no persistent rewards and records Hosted stats only.

World names and host presence never determine the category.

## Migration milestones

1. **Instance foundation:** category and reward policies, instance aggregate,
   registry, exclusive player ownership, isolated phase/Nexus/team/kit/modifier
   state, and task scopes. Adapt the existing Public match without changing its
   gameplay.
2. **World instances (implemented):** map-template registry, validated
   immutable templates, unique disposable world copies, bounded cleanup and
   failure rollback.
3. **Main lobby (implemented):** protected PDC navigation items, game browser,
   lobby scoreboard and configured display address.
4. **Public routing (implemented):** Phase-3 next-vote opening, late join,
   staging, chosen-team queues, team/kit selection and spawn protection.
5. **Rejoin (implemented):** one-use state snapshots, safe restoration and
   zero-player abandonment grace.
6. **Hosted creation (implemented):** revision-checked expiring draft wizard,
   configured limits/cooldown, visibility, instance whitelist, unique
   per-game voting-lobby/map/boss world identities, reconnect grace and
   host-scoped controls.
7. **Hosted rules and runtime (implemented):** per-team
   Nexus HP, temporary kit access, host/captain kit bans, captains, late-join
   preference, modifier registry/hooks, complete start validation and isolated
   phase/Nexus/combat/resource/presentation/terminal gameplay ownership.
8. **Statistics and Discord (implemented):** strictly separated
   Public/Hosted persistence and a versioned, idempotent API/bot contract.

## Milestone 2 world lifecycle

`MapTemplateRegistry` builds an immutable restart-scoped catalogue from
`maps.yml` and every configured map document. A template owns the stable map
ID, display name, safe archive resource, availability and canonical
coordinates. The canonical definition is never rewritten with a runtime world
name.

`GameWorldManager` is the server-thread owner of mutable match worlds. It:

- derives a unique `anni_<map>_<game>` world ID for each instance;
- extracts the selected archive through the bounded, traversal-safe
  `WorldTemplateInstaller`;
- loads and validates the clone against a runtime-retargeted definition;
- refuses loaded folders, existing folders and duplicate ownership;
- evacuates remaining players before unload;
- deletes files only after Paper confirms the world is unloaded;
- retains failed cleanup for a bounded retry during shutdown; and
- rolls back partial folders after load or validation failure.

`GameInstanceProvisioner` is the transaction boundary between this world owner
and `GameInstanceManager`. A game is registered only after its world loads and
validates. Registration failure removes the clone; destruction closes the
instance task scope, unloads/deletes the world, then removes browser/registry
indexes. If Paper refuses unload, deletion is refused and the registered game
remains diagnosable and retryable.

The existing Public match now runs in a disposable clone instead of the
canonical `annihilation_siege_1v1` folder. Map coordinates and map-authored
class/boss portal metadata are retargeted in memory to the clone. The separate
boss dimension is deliberately not retargeted. Completing the Public match or
disabling the plugin unloads and deletes the clone.

Hosted pregame lobbies and running Hosted matches use this boundary.
`HostedAuxiliaryWorldManager` additionally clones the configured voting lobby
and any installed authored boss source to unique `anni_lobby_<game>` and
`anni_boss_<game>` folders. Starting a second match therefore creates another
pregame, arena and available boss clone; no mutable world, phase, Nexus or
task scope is shared.

## Milestone 3 lobby presentation

`LobbyNavigationItems` is the sole factory and router for the main-lobby Game
Selector and Create Custom Game items. Both carry a protected-item PDC marker
plus a typed action marker. `LobbyItemProtectionListener` runs before the
legacy gameplay listener and blocks drops, inventory movement and swaps,
container storage, crafting, block placement, consumption and automated
inventory transfers. Context transitions continue to clear inventories, so
entering voting or gameplay removes the main-lobby items and returning to the
main lobby creates fresh tagged copies.

`GameBrowserDirectory` converts the authoritative `GameInstanceManager`
registry into a viewer-specific immutable snapshot. Public lobby/countdown
instances appear as Voting; running/ending Public instances appear as Public
games; and Hosted entries are filtered through instance visibility before
rendering. `GameBrowserController` uses an owner-bound custom
`InventoryHolder`, PDC action and instance UUIDs, an immutable slot snapshot,
and a registry/lifecycle/visibility recheck at click time. All browser clicks
and drags are cancelled, including player-inventory shift and number-key
paths. A removed or changed instance makes the icon stale and non-actionable.
Open browsers are registered by exact inventory identity and re-render their
current page in place when a visible game is created, removed or changes
visibility, population or lifecycle.

The browser represents and revalidates authorized Hosted instances. Milestone
6 routes `LOBBY` entries to the configured voting coordinates in that game's
private pregame clone while preserving its Hosted instance target in the route
ledger. Running entries begin the
validated late-join team/class transaction when enabled, while an
owner-specific rejoin row restores a retained match snapshot.

`ServerPresentationSettings` loads an explicit public display name and address
from `config.yml` and rejects blank, multiline or overlong values. It never
reads the Paper bind address, a machine interface, tunnel configuration or
proxy backend. The configured identity is used by main-lobby, voting and
current Public-game sidebars. `LobbyScoreboardRenderer` displays a compact
registry summary: active Public status, voting population, publicly joinable
Hosted count, online population and the public address. Existing meaningful
lifecycle, phase, team, join/quit, vote and configuration events rebuild the
sidebar; there is no per-tick scoreboard task.

## Milestone 4 Public routing

`PlayerRoutingService` records an explicit main-lobby, current-voting,
late-staging, active-game, or spectator context with an optional target ID.
`PublicVotingService` permits exactly one next-Public ballot and opens it once
when the active Public match reaches Phase 3. Its participants, votes and team
choices are separate from active-game late staging, then promote into the
replacement Public instance without exposing a second gameplay runtime.

`PublicGameJoinService` owns one-use staging sessions. Ordinary players may
start through Phase 2; the optional
`annihilation.public.latejoin.phase3` adapter permits Phase 3. A committed team
queue entry may be admitted later. A player receives no class loadout and no
active-match route until both a valid living team and an accessible class have
been selected.

Team choice is not replaced with forced balancing. `TeamAdmissionPolicy`
allows either chosen team until it would become more than two players larger
than the other. `TeamQueueService` then retains that exact choice in a
scope-local FIFO queue. Leaving removes the entry and next-vote queues migrate
to the replacement game. The window and queue toggle are typed configuration.

`SpawnProtectionService` supplies five seconds of PvP immunity for match start,
late entry and respawn. It ends early when the protected player attacks or
leaves their own configured base-protection region.

## Milestone 5 rejoin and low-population lifecycle

`GameRejoinState` belongs to one `GameInstance` and stores immutable,
player-keyed reservations only for that instance. A running participant's
disconnect retains domain membership and team ownership while removing the
online Bukkit-team entry and deactivating the class lifecycle. The reservation
contains team, selected class, cloned storage/armor/offhand, health,
absorption, hunger, saturation, level/progress/total XP, fire ticks, held slot,
game mode, potion effects, view direction and arena coordinates.

The Game Browser adds a viewer-specific Rejoin entry beside the running game.
The click path revalidates the live instance and world before atomically
consuming the reservation. It selects and activates the saved class without
calling the starter-loadout path, then replaces the live inventory and player
state. A saved location is reused only inside the current playable arena with
passable feet/head and solid footing; a foreign, deleted or obstructed stand
falls back to that team's configured spawn. Terminal instances clear all
reservations, so stale icons and repeated clicks fail closed.

`GameAbandonmentService` watches only the current running Public instance. One
online participant is sufficient to continue indefinitely. Zero active online
participants starts one configurable deadline, defaulting to 30 seconds. A
successful rejoin cancels it; merely reconnecting into the main lobby does
not. Expiry transitions the instance to `ABANDONED`, cancels instance work and
reuses normal Public cleanup and next-vote promotion.

## Milestone 6 Hosted creation and pregame lifecycle

The main-lobby Blaze Rod and `/hostgame create` open a registry-backed
map/visibility/review wizard. A host owns one inactivity-expiring draft. Every
GUI item carries its action, draft UUID and expected revision in PDC; final
confirmation revalidates limits and creates the disposable world
transactionally. Failed provisioning rolls back the game and world.

Confirmed games are explicit `HOSTED` instances and therefore inherit the
no-progression reward policy. Public instances are visible to everyone;
whitelisted instances are visible/joinable only to their host, invited UUIDs,
or `annihilation.hosted.whitelist.bypass`. This list is process-local instance
state and is unrelated to Paper's global whitelist.

The host and authorized guests enter their Hosted game's private voting-lobby
clone in Adventure mode. Their targeted route, scoreboard and protected items
identify only that Hosted game, and Public voting population counts exclude
them. Both host and
guests can select their own Hosted team and class; the host remains a normal
participant while also receiving controls to toggle visibility, manage the
whitelist and cancel with a confirmation screen. Cancellation evacuates
participants before transactional destruction of its pregame, arena and
available boss clones. An explicit `/lobby` leave destroys an unstarted game
when its final member is released. An offline host retains
the unstarted lobby for the configured five-minute grace; reconnecting cancels
the instance-owned task.

Controls now expose live teams/captains plus a seven-option Hosted-rules
screen. Draft and game revisions, stable holder identity and PDC action metadata
protect every mutation. The event-driven Hosted GUI registry refreshes all
viewers of the affected instance in place and coalesces same-tick updates;
there is no polling task. Nexus controls, rule toggles, review and start
validation update immediately without close/reopen. The paginated kit-ban GUI is shared by hosts
and captains, displays global ownership/progress and revalidates every toggle
and confirmation.
Hosts can use the matching `/hostgame` commands for custom HP, exact team and
captain assignment, kit names, and modifier IDs. Captains select globally
unique bans with `/hostgame ban [kit]` and confirm with
`/hostgame confirmbans`.

Start validates every instance-owned prerequisite before calling a typed
runtime gateway. The production gateway now owns an isolated phase clock,
Nexus state, modifier tasks, event routing, presentation and terminal
transaction for each Hosted instance. A rejected start leaves the instance in
`LOBBY`; a successful start locks rules and never mutates Public match state.
The start adapter removes host setup items before applying the normal class
loadout, making the host an ordinary active participant. Visibility, teams,
captains, Nexus HP, kit access/bans, modifiers, late joining and cancellation
remain immutable while running. Only the host's add/remove/list operations on
the instance admission whitelist remain available.

## Milestone 8 statistics and external contract

`GameStatisticsLedger` stores one aggregate per player per mandatory
`GameStatisticsCategory`. Kill, death, assist, Nexus, kit-XP and rank-XP
writes accept an owning game and derive their category from
`GameRewardPolicy`; no write API accepts a free category. Its active-game
rows become a completed `GameSessionRecord` at most once per game UUID.
Public completion counts every retained team assignment, including a player
with a live reconnect reservation, rather than only currently online players.

`GameSessionRecord` is schema 1 and contains safe delivery metadata: category,
map, optional host, visibility, timestamps, end reason, winner, starting
Nexus health, modifiers, banned kits, captains and per-player team/result
statistics. UUID is canonical identity. Player names are mutable presentation
metadata outside the session. Instance whitelist membership has no field and
cannot leak through persistence or API presentation.

`GameStatisticsYaml` upgrades `playerdata.yml` to schema 4. The old flat
`players.<uuid>.stats` object is interpreted as historical Public data only;
Hosted totals start at zero. Both category aggregates and completed game IDs
survive restart, preserving completion-delivery idempotency.

The embedded `/stats` API is schema 2 and requires an explicit response
category, with Public as the backwards query default. It returns category
totals plus only that player's recent games in the same category. The Discord
slash command adds a Public/Hosted choice and rejects mismatched schema or
category payloads. Plugin and bot therefore need to be deployed together when
moving from the legacy flat response.

Playable Hosted completion now populates only the Hosted ledger. Win,
cancellation, failure and abandonment are idempotent terminal records, and
participant team history keeps players who left before completion in the
session. Public gameplay is never copied into Hosted as a preview.

## Milestone 1 compatibility adapter

The current adapter retains one live Public match, now inside its own
Milestone-2 disposable world. It is registered as an explicit `PUBLIC`
`GameInstance`. Its phase object is the one used by the established class
framework, while its teams, Nexus health, category, lifecycle and task
ownership live in the aggregate.

The Public adapter remains for compatibility, but concurrent Hosted gameplay
now resolves player and world state through each owning instance. Class
implementations remain shared code with exclusive player ownership and
instance-aware phase/Nexus/map adapters rather than duplicated kit registries.
Isolation tests cover independent clocks, worlds, tasks, teams, Nexuses,
modifiers, statistics and terminal cleanup.

## Safety rules

- A mutable world ID may belong to only one registered instance.
- A player UUID may belong to only one registered instance.
- Every match has an explicit category; it is never inferred.
- Hosted reward policy cannot award rank XP, kit XP, progression or Public
  statistics.
- Instance collections are copied at API boundaries.
- Ending/removing one instance cancels only its own tracked tasks.
- No new listener may process a player or world without resolving its owning
  instance once multi-world routing is enabled.
- Established class behavior is not changed by this migration.
