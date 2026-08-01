# Architecture

## Unified map-action policy

`MapActionRegionPolicy` is the authoritative decision layer for placement,
breaking, class abilities, water flow, and ordinary block interaction. It evaluates the active
`GameMapDefinition` rather than a world-origin radius and returns a typed
decision with the denial reason. The definition exposes global protection,
team protection, Nexus ownership, playable bounds, and intentional voids.
Runtime clone coordinates remain relative to their own map definition.

`/anni debug region here` consumes the same policy and prints instance/world,
map/team, absolute and relative block coordinates, region membership, and the
place/break/ability decisions. Debug output therefore explains the production
decision instead of reproducing it with separate geometry.

`LobbyWorldProtectionListener` runs before gameplay block handlers and cancels
block breaks in the configured main lobby, voting lobby, and Hosted staging
worlds. `MapWorkshopService` worlds deliberately remain outside that predicate
so administrators can continue authoring maps there.

## Map packages and Hosted coordinates

`MapTemplateRegistry` owns an immutable definition for every enabled map,
and `GameWorldManager` clones that map's archive for each Hosted or Public
instance. The definition is retargeted only to the disposable world name;
coordinates are never translated. The tracked Siege 1v1 definition and ZIP are
therefore kept as one package and match the published two-team template.
`/nexuswand` may be issued from any permitted context, but an anchor can only
be saved after the wand is used in the active editable map or a workshop; this
prevents a Hosted staging lobby from being mistaken for a map definition.

## Portal class-loadout preservation

`PortalClassLoadoutService` removes only positively tagged items from the
previous class, then adds the new class loadout without clearing ordinary
inventory. `StarterGearReplacementPolicy` suppresses passive tool and armor
entries when the player already carries a stronger equivalent in inventory,
armor, or offhand. It deliberately excludes class items with usable hands, so
unique ability equipment is never lost to an ordinary-equipment comparison.

## Per-instance class state and held-item presentation

Class choice is keyed by `GameInstance` and player UUID. Civilian is assigned
when a player first enters a game; a voting choice is promoted into the
resulting match, same-game re-entry restores that choice, and leaving for a
different instance cannot carry it across. Class portals write through this
boundary.

`HeldClassItemDisplay` is a single one-tick action-bar presenter. It requires a
running game, active participant, team, arena world, current class, and a
tagged ability item whose policy enables status. `AnnihilationClass`
`ownsCooldown` maps non-identical item/cooldown identifiers without a central
class switch. The presenter clears stale output on lifecycle and world
transitions.

## Placed objects, item returns, and crop growth

`DelayingBlockFactory` is the canonical Builder/shop item definition.
`ClassItemReturnService` returns friendly recalled objects to inventory or the
existing per-player stash. Placed Delaying Blocks carry stable placement,
owner, team, original-block-data, and real `GameInstance` identity, so another
runtime clone cannot trigger, space, return, or clean them.

`ClassEnvironment.gameInstanceId` supplies that same identity to class-owned
entities and items such as Neptune's Tidebringer and Bard's Buffbox.
`CropGrowthSettings` owns the arena crop allowlist and an integer growth
multiplier. After an accepted natural growth event, it advances the remaining
configured age steps on the next server tick without recursively delivering
growth events. Farmland trampling is cancelled for both player-interaction and
entity block-change paths.

Ore rewards are inventory resources rather than blocks. Infinite mines and
Farmer's useful-drop table use Raw Iron/Raw Gold, while the arena placement and
item-spawn boundaries reject ore-block items. Programmatic class structures
remain free to render an ore material without making it obtainable.

## Game-instance boundary

`game.instance` is the match-domain foundation for the multi-game migration.
`GameInstance` is one aggregate with an explicit `PUBLIC` or `HOSTED` category,
lifecycle, map/world identity, host and visibility, phase state, participants,
spectators, team assignments, per-team Nexus health, kit rules, modifier IDs,
instance whitelist, timestamps, Phase-3 voting unlock and task scope.

`GameInstanceManager` is the only registry and player-ownership index. It
rejects duplicate UUIDs/display IDs, refuses to register two games against one
mutable world, and prevents one player belonging to two games. Removing a game
clears all indexes and closes only that game's `GameTaskScope`.

Hosted pregame team assignment is host-owned. Guests do not receive a team
selector and the old player-directed `selectTeam` mutation is absent from the
Hosted rule service. The host assigns every staged participant through the
revision-checked Hosted controls or the host-only `/hostgame team` command.

`GameRewardPolicy` is derived only from the explicit category. Public games
permit rank XP, kit XP, progression and Public statistics. Hosted games deny
all persistent rewards and select Hosted statistics. Current kill, Nexus,
repair, win and class kit-XP entry points consult the owning player's policy.
Administrator XP remains a separate explicit command path.

`GameStatisticsLedger` is the statistics write boundary. Every event accepts
its owning `GameInstance` and derives the mandatory statistics category from
that instance's reward policy; callers cannot merge Public and Hosted totals.
It owns category-specific player aggregates, transient per-game rows and an
idempotent completed-game journal. Completion records map, host, visibility,
start/end/result, Nexus starting health, modifiers, kit bans, captains and
player team/result rows, but deliberately has no whitelist field.

`GameStatisticsYaml` persists player data schema 4. Existing flat `stats`
objects migrate once into Public only, while Hosted begins empty.
`StatsApiPresenter` exposes HTTP schema 2 with an explicit category and recent
same-category games. The Discord bot requires that version and category,
making a stale or cross-category response a visible compatibility error.

The current playable match is registered as one Public instance. Its lifecycle
replaces the former plugin `roundState` field; Nexus health and team ownership
are instance state; and countdown, phase, boss and end tasks are registered to
its scope. The established class framework's phase object is attached to that
instance so kit behavior is unchanged.

## Map-template and disposable-world boundary

`MapTemplateRegistry` reads every registered map into an immutable template
catalogue at startup. `GameMapDefinition.inWorld` and
`MapFeatureStore.Snapshot.inArenaWorld` produce runtime-addressed views without
mutating canonical template coordinates. The latter retargets class and boss
entry portals while retaining the separate boss-world anchors.

`GameWorldManager` exclusively owns disposable match folders and Bukkit world
load/unload calls. All lifecycle operations require Paper's server thread.
Creation uses the existing bounded archive installer, rejects shared or
pre-existing mutable folders, validates the loaded clone, and rolls back
partial state on failure. Destruction evacuates players to the configured
lobby, requires successful unload without saving, then performs path-validated
deletion.

`GameInstanceProvisioner` makes world creation and game registration one
transaction. An instance is invisible to registry/browser consumers until its
world is valid. On completion it closes the instance task scope, destroys the
world, and only then removes registry indexes. Cleanup refusal therefore
cannot silently orphan a registered live world.

The current Public adapter receives a unique `anni_<map>_<game>` clone and
replaces it after a completed match. A Hosted aggregate owns three disjoint
world identities: `anni_lobby_<game>`, `anni_<map>_<game>` and
`anni_boss_<game>`. `HostedAuxiliaryWorldManager` snapshots the configured
pregame and authored boss sources once, installs player-data-free disposable
clones, and unloads before bounded deletion. Boss cloning activates when the
configured source exists; it never falls back to the Public boss world.
Provisioning and every terminal path roll back or destroy the whole Hosted
world set rather than only its arena.

The complete audit, invariants and milestone boundaries are in
`MultiGameArchitecture.md`.

## Main-lobby presentation boundary

`LobbyNavigationItems` creates and dispatches the main-lobby Nether Star and
Blaze Rod from PDC action IDs. A separate early
`LobbyItemProtectionListener` enforces the shared protected marker across
inventory, drop, placement, consumption and crafting events; navigation items
are never identified by display text or material.

`GameBrowserDirectory` is a read-only projection of `GameInstanceManager` and
`MapTemplateRegistry`. It applies instance visibility before returning entries
and is the only source for both browser rows and the joinable Hosted count.
`GameBrowserController` owns its custom holder and a per-open slot snapshot.
Every selection compares PDC action/UUID data and then resolves and revalidates
the live registry object, lifecycle and access before delegating routing.

`ServerPresentationSettings` is the validated explicit public identity.
`AnnihilationScoreboardService` is the only Annihilation sidebar owner. It
retains one scoreboard session per viewer, indexes UUIDs by
`ScoreboardContext` and optional `GameInstance` ID, and updates changed
Adventure-component lines in place. `ShotbowSidebarRenderer` is a pure
15-line-safe renderer for main-lobby, voting, team-selection, active and
spectating views. Match state changes target the owning instance; one shared
task touches only sessions currently displaying an absolute boss cooldown.
The address is never inferred from a bind or backend address.

Every rendered viewer scoreboard receives team entries from the route's
authoritative `GameInstance`, using a bounded `anni_t_<game>_<team>` identifier.
This makes nametag colour a viewer/instance projection rather than shared
global team state. `GameBarViewerState`, owned by each `GameInstance`, indexes
phase, boss and ending viewers. Reconciliation starts from that instance's
participants/spectators and requires the matching route plus arena or approved
boss world; lobby, world-change, quit and terminal paths remove viewers
immediately. No bar admission scans the global online-player collection.

`PlayerListVisibilityService` owns viewer-specific Paper TAB-list visibility.
It resolves every player through `PlayerRoutingService` and the authoritative
instance registry, coalesces same-tick route changes, and lists only players in
the same scope. Main lobby is isolated; Public voting and its active arena
share one Public scope; every Hosted game has its own UUID scope. The service
uses `listPlayer`/`unlistPlayer`, so it does not hide same-world entities.

Paper persists the main scoreboard independently of process-local match state.
Plugin-owned legacy and instance-projection team entries are therefore cleared
at startup and shutdown. Join routing never treats a surviving Bukkit team
entry as match membership: only a live `GameInstance` Hosted-lobby assignment
or rejoin reservation can bypass the main-lobby transition. This preserves the
instance registry as team authority after both clean and interrupted restarts.

## Hosted creation and staging boundary

`HostedGameDraftService` owns one short-lived draft per host. Map and
visibility mutations require the draft UUID and current monotonic revision, so
an expired or stale GUI cannot create a game. `HostedGameWizardController`
renders registered maps dynamically and does not allocate a world before the
final review confirmation.

`HostedGameService` is the application boundary for configured global/player
limits, creation cooldown, transactional provisioning, exclusive membership,
instance visibility/whitelist, host reconnect grace and pregame destruction.
Whitelist UUIDs live only in `GameInstance`; the Paper server whitelist is
never read or modified. A host can mutate or cancel only the instance whose
stored host UUID matches the sender.

`HostedGameControlController`, `HostedGameCommand` and `HostedLobbyItems`
provide GUI, command and protected-item adapters over that service.
Hosted `LOBBY` participants physically stage at the configured voting
coordinates inside their game's unique pregame clone.
`PlayerRoutingService` and `GameInstanceManager` index the arena, pregame and
boss world IDs to the same Hosted aggregate. Lobby policies keep each staging
clone non-combat and immutable; `HostedLobbyProtectionListener` also keeps the
already-provisioned arena immutable before start. `/lobby` from an unstarted
game releases domain ownership before routing to the shared main lobby. From a
running game it creates a single-use rejoin reservation and retains only
instance identity while all live player/class/presentation state is detached.
If an explicit pregame leave empties an unstarted Hosted lobby, cancellation
immediately unloads and deletes its auxiliary and arena worlds. A disconnect retains membership only
while another member remains online; the final disconnect immediately destroys
an unstarted lobby, preventing stale host controls on reconnect.

`HostedGuiSessionRegistry` owns one explicit open-inventory session per
viewer, including GUI type, game/draft scope, page/filter state, rendered
revision, timestamps and the stable custom-holder identity. Close and quit events
remove sessions. `HostedGameUiUpdateService` receives typed revisioned changes,
coalesces changes by scope within one server tick and refreshes only affected
sessions on the primary thread. Browser sessions observe game changes through
their viewer-authorized directory projection; draft sessions never receive
unrelated game changes. Render callbacks bind Paper's current wrapper, mutate
the existing top inventory, preserve the cursor, bottom inventory and current
page without close/reopen flicker, and synchronize the result to the client.
Failed refreshes log viewer/type/scope and receive one safe full-
refresh attempt.

`GameInstance.uiRevision` and the existing draft revision are monotonic stale-
click boundaries. Hosted controls, team selection, the creation wizard and
the paginated host/captain kit-ban selector resolve authoritative state and
compare the rendered revision before acting. Rules, membership, teams, class
readiness, captains, bans, whitelist, visibility and lifecycle mutations
advance the game revision and publish a scoped update. Start validation is
recomputed during rendering rather than retained in a long-lived GUI cache.

`HostedGameRuleService` is the single pregame authority boundary for custom
Nexus HP, temporary kit access, host/captain bans, team/captain assignments,
late joining, modifiers, and start validation. `GameKitBanState` owns captain
identity, globally unique selections and confirmation state per instance.
Settings mutate only in `PREPARING`/`LOBBY`; the aggregate locks them after a
successful start. `ClassAccessProvider.canUse` resolves the player's owning
instance after ordinary account access, so registered/enabled, banned,
temporary-all and normal-access checks occur in that order and are enforced
below inventory presentation.

The canonical team command is `/hostgame team <player> <team>`.
`HostedGameCommand` resolves the player case-insensitively, verifies membership
in the sender's current Hosted lobby and delegates the mutation to
`HostedGameRuleService`. Only the owning host or
`annihilation.hosted.admin.team` can assign; the rule service owns lifecycle,
configured-team and two-player-lead validation. A successful authoritative
change advances the game revision, refreshes open Hosted GUIs/counts/readiness,
and causes the viewer-specific scoreboard binding to recolour the nametag.

The transition to `RUNNING` is also the Hosted authority boundary. Setup
controls are removed before the normal class loadout is applied, and every
configuration mutation remains lifecycle-locked. `HostedGameService.allow`
and `disallow` are the sole running host mutations: they update only that
instance's admission whitelist and do not alter active participants or match
rules.

`GameModifierRegistry` contains immutable definitions keyed by
`GameModifierId`. `GameModifierEngine` composes player Nexus damage exactly
once and owns the idempotent, unattributed Phase-5 bleed task in the
instance's `GameTaskScope`. Its damage sink is the Hosted runtime's normal
Nexus-destruction/victory boundary; bleed never enters a player reward path.
Availability, multiplier, interval and bleed damage come from validated root
configuration, while enabled modifier IDs remain locked per game.

Hosted Start validates the map, loaded isolated world, map/team/Nexus
contract, minimum one assigned player per configured team unless the host
explicitly uses the force option, captain completion, kit selections and
configured Nexus bounds. It then calls `RuntimeGateway`. The current Paper
adapter delegates to `HostedMatchRuntimeService`, which owns one phase clock,
empty-player timer and terminal transaction per instance. Its Paper event
adapter resolves combat, Nexus, resources, diamonds, bounds, protection,
respawn, selected class, scoreboards and boss bars from the player's or
world's owning `GameInstance`. Phase 5 remains open-ended; Nexus victory,
administrative cancellation, failure and abandonment cancel instance tasks,
record the correct Hosted session exactly once, return players to the lobby
and destroy the disposable world.

Running Hosted admission is an explicit two-stage team/class transaction.
`HostedGameService` revalidates visibility, ownership and late-join policy;
`HostedGameRuleService` revalidates the selected kit against registration,
temporary access and bans. Rejoin retains the previous team, class and exact
player snapshot. Neither path grants Public progression because
`GameRewardPolicy` derives rewards from the owning instance category.

## Public routing and admission boundary

`PlayerRoutingService` is the explicit context ledger for main lobby, Public
voting, late-join staging, active play and spectating. `PublicVotingService`
owns the single next-game ballot unlocked at Public Phase 3; the browser reads
that session through an immutable external-entry projection, so map voting and
active-game staging never share state.

Public countdown readiness is calculated from the Public `GameInstance` team
assignments and currently-online UUIDs, not the server's shared Bukkit
scoreboard. `lobby.yml` supplies the validated minimum per configured team and
defaults to one, allowing the local two-team test map to begin with one Red and
one Blue player.

`PublicGameJoinService` owns late-join team/class staging and one-use admission.
It withholds the class loadout until both selections validate. Ordinary
admission closes after Phase 2, permission-adapted admission closes after
Phase 3, and an already-queued team choice may be fulfilled later.

`TeamAdmissionPolicy` calculates capacity, living-team eligibility and the
configured team-size window. It never chooses a team. `TeamQueueService` owns
FIFO entries by voting/game scope and chosen team. A choice that would put its
team more than two players ahead waits; it is not rejected or moved to the
other team. Voting queues migrate with their promoted session, while lobby
exit, disconnect and terminal cleanup remove stale entries.

`SpawnProtectionService` is a separate timed combat guard. Match start,
late-entry and respawn grant it; attacking or leaving the configured own-base
protection region revokes it. It does not replace progression anti-farming.

## Rejoin and abandonment boundary

Every `GameInstance` owns a `GameRejoinState`; reconnect data is never stored
in the global lobby route or inferred from a scoreboard team. A running-match
quit or explicit `/lobby` captures one immutable `GameRejoinSession` containing the player's team,
selected class, inventory, armor, offhand, health, hunger, XP, potion effects
and arena location. The player remains an instance participant while the
Bukkit scoreboard entry and active class lifecycle are detached.

`GameBrowserDirectory` projects a viewer-only Rejoin row when that exact
instance still has the viewer's reservation. Selection revalidates the running
instance. Restoration is transactional: cleanup occurs first, the retained
team/class and snapshot are applied without starter items, and only then is
the reservation consumed. A failed restoration returns the player safely to
the lobby with the reservation intact. `RejoinLocationResolver` accepts
the saved stand only when it belongs to the live arena, is inside playable
bounds and has passable feet/head with solid footing; otherwise it selects the
configured team spawn. Restoration activates the saved class without applying
starter gear, then replaces all saved player state and returns the player to
the active route.

`GameAbandonmentService` owns one instance-scoped deadline. It is idle while
any active participant is online inside that instance's arena or associated
boss world, including a one-player match. A stale assignment held by a player
who has returned to the main lobby does not keep disposable worlds alive. At zero it
starts `public-games.abandonment-grace-seconds`; successful restoration
cancels the deadline. Expiry moves the game to `ABANDONED` and uses the normal
world, task, boss, rank and next-vote cleanup path. Reconnecting to the main
lobby without consuming the reservation does not falsely count as returning
to the match.

## Portal, boss, reward, and stash boundary

The boss milestone adds connected services without introducing a second match,
phase, team, or class authority:

- `MapFeatureStore` atomically augments either the active `maps/<id>.yml` or a
  workshop draft with per-team class-portal bounds, multiple boss-portal
  centers, and boss-world anchors. Arena portal locations persist by bounded
  world name rather than a disposable Bukkit world UUID. Runtime arena
  templates remain immutable; only operator metadata is persisted.
- `PortalWandCommand` resolves the clicked world through the same
  `MapSetupTargetProvider` used by `/annimap`. Active-map edits hot-reload the
  live portal services; workshop edits refresh only draft metadata so an
  administrator cannot replace the running match's portal state accidentally.
  Boss selection accepts any block in one unambiguous 3-by-3 interior and
  validates all 12 surrounding End Portal Frames. The command exposes
  `central` and `secondary` as standard portal slots through portal `1` and
  portal `2`, and boss-world anchor commands can write either the active map or
  a named workshop draft. Class selection records the bounded connected Nether
  Portal interior.
- `ClassPortalService` keeps a registration per `GameInstance`. Map-authored
  block coordinates are retargeted to the disposable runtime world at
  provisioning, validated for live Nether Portal blocks and logged with the
  game/team when invalid. Entering a configured Nether Portal block resolves
  the player's owning game and authoritative team, then starts one 20-tick
  uninterrupted dwell. Leaving the portal, changing team/game, logout,
  unregistration or shutdown cancels it. Completion teleports the player out
  before opening the existing class GUI two ticks later, so no subsequent
  portal movement can close that inventory. `PlayerPortalEvent` remains a
  secondary route, but class changing does not depend on vanilla dimension
  travel being enabled. Its short-lived selection context contains the game ID
  and is consumed once; closing the GUI without a valid choice cancels the
  context so entering the portal again can retry immediately.
- `PortalClassLoadoutService` delegates lifecycle cleanup and activation to
  `PlayerClassService`. It removes only `ClassItemTagger`-identified items
  belonging to the previous class, fills empty equipment slots, and sends
  overflow to `ItemStashService`; it never invokes the destructive spawn
  loadout path.
- `BossPortalService` owns enabled 3-by-3 interiors. Opening snapshots exact
  original `BlockData`, verifies all 12 frame blocks, and protects only the
  configured portal blocks. Closing restores the snapshot on death, reset,
  match end, or disable. Only travel from an active recorded interior is
  intercepted.
- `BossLifecycleService` is one state machine for the current match identity.
  It consumes the existing phase number and team resolver, enforces one entity
  and encounter ID, and owns portal timing, boss bars, forced chunks, arena
  bounds, recovery, return teleportation, and cleanup. `BossFactory` is the
  replaceable seam for later custom AI.
- `BossRewardService` owns encounter-idempotent Legendary delivery, the single
  physical claim star, claim-ID consumption, and exactly-once online-team
  token distribution. This keeps inventory and reward policy out of the boss
  state machine while reusing its match and encounter identities.
- `BossDamageTracker` is encounter-local. It accepts the existing
  `PlayerDamageSourceResolver`, clamps final damage to remaining health, and
  applies deterministic total/final-contribution/UUID ordering.
- `SpecialItemRegistry` is the single definition table for all fixed Boss Shop
  and Legendary IDs, slots, sources, active status, catalogue metadata, and
  three equal-weight drop pools. `SpecialItemFactory` creates fresh,
  unique-instance PDC-tagged stacks with unsafe enchantments, exact custom
  potion durations, components, attributes, and explanatory lore.
- `LegendaryDropService` rolls only the defeated active boss's registry pool.
  Tarus and Easter Bunny are catalogue-only `SpecialItemSource` values, never
  `BossType` values. `BossLootCatalogueService` displays immutable factory
  clones and gates only its factory-backed `give` subcommand.
- `BossBuffTokenService` records a unique token UUID plus match, encounter,
  boss, team, and creation provenance. `BossShopService` puts that token UUID in
  the inventory holder, revalidates player/team/match and physical ownership
  at click time, simulates the inventory after removing exactly one matching
  token, inserts a fresh complete reward, then records the UUID as redeemed on
  the server thread. Any failure restores or preserves the token.
- `BossItemRuntime` owns separated armor, equipment-session, melee, active
  weapon, bow, controlled projectile, potion-safety, resource-drop,
  temporary-block, and portable-anvil listeners. Its
  `SpecialItemCooldownService` adapts the existing `CooldownService` with
  player + stable item + ability keys. `SpecialItemContext` reuses existing
  team, participant, region, damage-attribution, and match identities instead
  of creating parallel authorities.
- `TemporaryBlockService` snapshots exact `BlockData` for safe physical
  frost-over-water segments and uses non-mutating logical frost segments on
  land. `CustomProjectileService` advances tagged, AI-disabled Wither
  Skeletons through bounded per-tick block/player ray checks. Both services
  restore/remove all owned state at logout, death, match end, and disable.
- `ItemStashService` is boss-independent. Entries contain exact `ItemStack`
  bytes, absolute timestamps, source and match provenance, and optional
  boss/encounter IDs. `runtime/item-stash.yml` is atomically replaced after
  every mutation. `StashGuiController` treats its inventory as an owner-only
  view and performs a full-fit check plus one persisted check-and-remove claim.

Boss settings are typed by `BossSystemSettings` from `gameplay.yml`.
`BossArenaWorldService` creates or loads the isolated void boss world only from
explicit admin setup or test configuration. A missing world or anchor leaves
the state machine in `CONFIGURATION_BLOCKED`; the runtime checks for an
existing `level.dat` before loading the world and does not auto-create one
during an ordinary match unless `auto-create-test-world` is explicitly enabled.

## Server-wide world environment boundary

`WorldEnvironmentSettings` owns five explicit `gameplay.yml` switches for the
Nether, End, vanilla advancements, fire spread, and automatic creature
spawning. `WorldEnvironmentPolicy` is the single runtime listener for those
rules across every currently loaded or subsequently loaded world.

Ordinary Nether/End portal events, direct teleports into disabled environments,
and entity portal travel are rejected. Disabled dimension worlds are evacuated
to the lobby and unloaded without deleting their folders. The policy accepts a
narrow authored-portal predicate: `ClassPortalService.willHandlePortal`
recognizes configured team portals, and
`BossPortalService.containsActive` preserves an open 3-by-3 boss entrance.
Both destination worlds are normal isolated worlds, not vanilla Nether/End
dimensions.

Paper's cancellable advancement-criterion event blocks the `minecraft`
namespace and existing vanilla progress is revoked on join. Automatic spawn
reasons are rejected at Paper's pre-spawn boundary and again at Bukkit's
creature event; explicit `CUSTOM`, command, egg, and other authored sources are
not blocked. World spawn flags and the modern typed game rules provide a
second prevention layer. Fire spread, lava ignition, and block consumption are
cancelled without disabling intentional flint/fireball ignition or fire damage.

The launcher additionally edits only the canonical startup keys:
`config/paper-global.yml:misc.enable-nether`,
`bukkit.yml:settings.allow-end` and every Bukkit natural spawn limit, plus
`spigot.yml:advancements.disabled`. Paper documents `minecraft` as the
namespace-wide vanilla advancement switch. The launcher retains a sidecar
backup before changing each file; the plugin listener remains authoritative on
hosted servers where only the JAR is deployed.

The launcher also owns the multiplayer-list presentation asset. It validates
that `server-config/server-icon.png` has a PNG signature, an `IHDR` header, and
exactly 64-by-64 dimensions before atomically deploying it as the Paper-root
`server-icon.png`. Invalid or accidentally replaced icon assets fail deployment
before Paper starts.

Before starting Paper, the launcher also applies one-shot local world
replacements staged under `pending-world-replacements/<world-name>`. It runs
only after confirming the configured server port is not already listening,
validates each staged directory has a safe world name and `level.dat`, deletes
the old runtime world, copies the staged world, removes player/runtime data,
and then deletes the pending copy. This is deliberately a local deployment
hook; repository source continues to exclude server world folders.

`LobbySetupCommand` is the operator-facing adapter for `lobby.yml`. It
persists main-lobby and voting-lobby world names plus spawn coordinates through
`LobbySpawnEditor`, which confines writes to the plugin data directory, keeps
bounded timestamped backups under `lobby/backups`, writes through a sibling
temporary file, and restores the previous file if the complete configuration
bundle no longer validates. A successful edit republishes
`MapConfigurationSettings`, loads the configured lobby worlds if needed, and
reapplies lobby/voting world rules.

## Admin Tool Safety

`AdminModeService` is a session-scoped gate for player-run administrative
tools. It listens for command preprocessing and blocks Annihilation admin/setup
commands plus common WorldEdit commands unless the player has explicitly run
`/adminmode on`. While disabled, it applies negative permission attachments for
the common WorldEdit selection, wand, clipboard, history, schematic, brush, and
region permissions so ordinary wooden-axe gameplay does not become a WorldEdit
selection click. Tracked WorldEdit configuration disables OP permission
bypass. Enabling admin mode replaces the negative attachment with an explicit
positive WorldEdit attachment; disabling, quit, and shutdown restore or remove
it. This grants only the tracked WorldEdit permission set, not operator status.

## Discord development log

Discord integration remains outside the Paper runtime under `discord-bot`. The local Node process owns `/stats`, the anticheat feed subscriber, and administrator-only `/devlog status`, `/devlog test`, and `/devlog announce` commands. `/stats` expands the default `both` selection into two independently validated Public and Hosted API requests and renders one category-specific embed for each. Command registration limits `/devlog` to guild administrators and the runtime handler repeats that authorization check before accessing the configured channel.

Repository push delivery is deliberately independent of the Minecraft server and local bot uptime. `.github/workflows/discord-devlog.yml` runs on every pushed branch, reads commit metadata with GitHub's short-lived workflow token, creates one plain-language embed per commit, and sends it through Discord's REST API using the same bot identity. The workflow uses repository secrets for the bot token and destination channel, suppresses Discord mentions, honors `[skip devlog]`, and checks recent channel history by commit URL to avoid duplicate posts on workflow reruns. Commit bodies are authoritative human-readable explanations; a pure, tested formatter falls back to changed-area descriptions when the body is absent.

## Anticheat reporting and targeted prevention

The game has an API-only composite-build dependency on the tracked
`anticheat/` project and declares its bridge as a soft runtime
dependency. The deployed detector is GrimAC 2.3.73; the project bridge cancels
movement and unrelated flag events, while configured Reach and FastBreak events
may complete so Grim can cancel the invalid action. Every Grim command event is
cancelled independently, and per-check permissions deny packet modification to
every other check. Only `Simulation`, `Reach`, and `FastBreak` enter bounded
evidence and alert pipelines. A ten-tick context task publishes
each online player's active class, team, game phase, and per-round match ID
through Bukkit's services manager. The anticheat remains optional from the
game's perspective: if its service is absent, publishing is a no-op and gameplay
continues unchanged. Discord-specific code remains confined to `discord-bot`;
the game, bridge, and Grim have no Discord dependency.

The bridge applies a Discord-only publication policy before aggregation. Real
events must meet the configured severity, which defaults to `MEDIUM`;
`Simulation` must also reach the configured decaying evidence score, currently
16 (roughly four to five closely grouped invalid findings). Local evidence and
LOW staff observations remain available for calibration. Administrator
pipeline tests bypass the real-event gate so a broken integration can still be
diagnosed. The bot converts internal check IDs into non-accusatory plain
language and displays only severity, activity, player and game context,
location, a compact evidence summary, and the shared event ID.

Raw evidence persistence happens before notification aggregation. Staff
defaults use a 10-second duplicate window, a 10-second per-player cooldown, and
a 15-second per-check cooldown. Continuous findings therefore produce an
initial alert and a later count summary rather than one chat line per flag;
Discord applies the same bounded aggregation while local JSON retains every
accepted finding.

## Modular configuration boundary

`ConfigurationManager` owns the complete operator-configuration bundle. It extracts missing packaged defaults, parses every document into a candidate snapshot, runs file-local and cross-file validators, and only publishes the candidate after every error has been resolved. Runtime systems receive immutable typed settings or dedicated services; they do not retain Bukkit `ConfigurationSection` objects and do not read raw YAML paths.

The bundle is divided by ownership rather than by Java package size:

- `config.yml` contains schema, module and process-level settings;
- `messages.yml` and `theme.yml` contain semantic presentation;
- `gameplay.yml`, `phases.yml`, `nexus.yml`, `teams.yml`, `lobby.yml`, `combat.yml`, `progression.yml` and `shops.yml` contain global domain policy;
- `maps.yml` plus `maps/<id>.yml` contain the map registry and immutable match geometry;
- `classes/<id>.yml` contains one class's metadata, unlock, loadout, mechanics, messages and presentation;
- `menus/<id>.yml` contains inventory layout and presentation while Java retains semantic actions.

Every file has an independent `config-version`. Shipped defaults are resources and are copied only when the operator file is absent. Missing keys inherit their packaged default, unknown keys produce diagnostics, and invalid values never silently coerce to an unrelated value.

A `ConfigurationSnapshot` is the immutable, versioned result of one successful bundle load. Reload builds a complete candidate beside the active snapshot. The manager validates MiniMessage templates, placeholders, registry keys, numeric ranges, menu bounds and cross-references before an atomic reference swap. A failed reload returns structured `file:path` problems and leaves the previous snapshot active.

Configuration changes carry one of four activation categories:

- `LIVE` for messages, theme and safe presentation/mechanic values;
- `NEXT_APPLICATION` for newly created items, menus and loadouts;
- `NEXT_MATCH` for phase, Nexus, resource and structural match policy;
- `RESTART` for worlds/templates, listeners, external bind addresses and loaded map sets.

`MessageService` compiles named MiniMessage templates and accepts a typed placeholder context. Empty templates intentionally suppress output. `ThemeService` exposes semantic styles such as error, success, item name and cooldown state. `ItemDefinitionService` and `MenuDefinitionService` create Bukkit objects from validated definitions. Gameplay code depends on these semantic APIs rather than building operator-facing components itself.

The old `config-version: 4` monolithic class tree remains a compatibility input during migration. Its values are mapped explicitly into `classes/<id>.yml`, backed up before writes, validated as a staged bundle and retained for rollback. Player-data YAML is persistence, not operator configuration, and remains outside this boundary.

## July 2026 correction layer

`HeldClassItemDisplay` is the shared action-bar presenter for tagged main-hand ability controllers. It resolves the active class, refreshes every five ticks, and queries player cooldowns through `CooldownService.activeFor`. Only definitions whose `ClassItemPolicy` opts into ability status can publish green `Ready` or a yellow remaining duration; the already-visible held-item name is never repeated. Passive equipment and common usable utilities remain tagged for identity/lifecycle purposes without taking over the action bar. `CooldownFormatter` is the single formatting rule for both this progressive display and rejected-activation feedback: remaining time is rounded up and rendered in whole-second intervals. The presenter clears only status it previously owned when the player selects another item, so it does not repeatedly erase unrelated action-bar output. `ClassItemTagger` assigns every created class item an opaque instance UUID so independently created controllers cannot merge.

`PlayerMatchCleanupService` is the defensive boundary after
`PlayerClassService` has released owned runtime resources. It clears plugin
attribute modifiers, flight/movement and residual
fire/freeze/fall/action-bar state. Hard match/lobby/rejoin boundaries also
clear potion effects; class changes deliberately preserve ordinary brewed
effects because Bukkit does not expose potion ownership. Authoritative ability
cooldown timers are deliberately retained so class change or rejoin cannot
bypass them; only their visible action bar is cleared. `GameWorldStateSnapshot`
captures weather, thunder, time and their durations for each provisioned
runtime world and restores that exact baseline before disposal. Temporary
blocks, portals and boss mutations remain owned by their existing exact
`BlockData` restoration services.

`PlayerClassService.select` also emits `onSelectionChangedAway` when selection moves away from the currently active class. This is separate from `onUnequip` because selection may happen immediately while the replacement loadout waits until respawn. Round objects that must disappear at selection time, currently Tinkerer pads and Bard boxes, use this idempotent hook while retaining their documented death lifetime.

`ConcealedEquipmentSession` is now a viewer-only presentation layer. It never removes, caches, duplicates, or restores inventory items. Paper equipment-change packets show empty armor/off-hand slots, plus main hand for Spy, only to applicable viewers; Spy limits those viewers to current enemies and reasserts the fake equipment every tick and around held-slot changes. Closing a session sends each viewer the owner's current real equipment.

The existing match adapter temporarily owns desired-tool enforcement, locked brewing fuel, phase-locked Diamond Ore snapshots, the phase boss bar, concurrent boss scheduling, and recent hostile-player damage attribution. These stay at the current match boundary until the gameplay-audit roadmap extracts dedicated resource, brewing, phase-display, boss, and attribution services.

Builder now registers Resource Drop, placement experience, and Delaying Blocks only. The Replication Cache implementation remains in source solely as unregistered historical code; it is not in the loadout or listener graph.

## Existing architecture

The plugin currently consists primarily of `me.jadehypixel.annihilation.AnnihilationPlugin`, a `JavaPlugin` that is also the global `Listener` and command executor. The class owns almost every runtime concern:

- world discovery and hard-coded Coastal coordinates;
- waiting, countdown, running, and ending transitions;
- Red and Blue scoreboard teams, spawns, nexuses, and scores;
- player joins, deaths, respawns, inventories, kit selection, kit ownership, and YAML persistence;
- the remaining general game events and compatibility item paths inside shared handlers;
- item factories, menus, shops, cosmetics, resource regeneration, enchanting, boss/fairy drops, and stat submission.

The original kit names still exist in a nested `Kit` enum only as an unreachable compatibility/presentation fallback for old inventory metadata and colors. Authoritative selection, active class, ownership, rank points, inventory layouts, class commands, and menu identity use stable `ClassId` values backed by the registry. Every currently selectable class ability now uses persistent item identity, lifecycle hooks, shared cooldowns, and focused game-service boundaries; no Transporter or Tinkerer event state remains in the monolith. The formal damage service and non-Nexus phase features remain incomplete.

This structure has allowed a prototype to grow quickly, but it makes event ownership ambiguous. A class can leave blocks, effects, tasks, cooldowns, or hidden state behind when a player dies, disconnects, or changes class. Adding 34 more classes directly to these handlers would make those problems substantially harder to test.

## Arena bootstrap and map-definition boundary

`GameMapBootstrap` establishes the configured arena before any class or game service is initialized. It uses `WorldTemplateInstaller` to extract the bundled, immutable map archive into a staged sibling directory and then move it into the server world container. The installer validates world names, rejects archive traversal, limits entry count and uncompressed size, requires `level.dat` plus region data, never overwrites an existing world, and cleans failed staging directories.

The active Siege 1v1 arena is loaded as the dedicated `annihilation_siege_1v1` world rather than the default `world`. This prevents a configured default generator such as `VoidWorldGenerator` from replacing the map terrain. `GameMapDefinition` is the immutable game-facing contract for map identity, world, center, one or more playable regions, maximum build height, per-team spawn/Nexus/protection data, and typed points of interest. `TeamMapDefinition`, `MapRegion`, and the point/POI value objects are Bukkit-independent so map validation and feature routing can be tested without a server.

`maps/siege-1v1.yml` contains only anchors verified from the supplied build world: the playable rectangle and center, the map-specific Y=255 cap required by its elevated terrain, Red/Blue spawn marker stacks, End Stone Nexuses, protected base regions, and the two portal-frame centers. Yellow/Green are deliberately absent because this is a 1v1 arena. `supportsFourTeamMatch()` and `missingRequiredTeams()` expose that state, and startup logs it.

`GameMapBootstrap` validates every configured team rather than embedding Red/Blue
constants. A missing spawn floor, non-End-Stone Nexus, missing Nexus support,
mismatched world, or incompatible template fails plugin enablement clearly
instead of allowing a match over void. The monolithic compatibility layer
resolves spawn, Nexus, bounds, protection, arena-center, and build-cap queries
through the definition. `protected-regions.<id>` adds named map-wide protected
cuboids beside the per-team base regions; `/annimap protect` writes and removes
those cuboids in the active map or a workshop draft, and
`GameMapDefinition.isProtected` makes the normal break/place and class-region
checks consume both sources. `MapPortalDefinition` also owns the active
boss-pad region and material, removing the final Coastal-specific portal
coordinates from runtime code. Resource nodes, shops, Ender Furnaces, Witch
spawns, and locator POIs will be attached to the same contract one audited
system at a time.

`TeamMapDefinition` now separates one to four ordinary respawn points, Defender's safe Warp destination, Rift Walker's enemy-territory landing, and the Nexus block. Existing map YAML keeps its primary `spawn`; an optional three-entry `additional-spawns` list extends it without changing the legacy field type. The packaged compatibility default is an empty list, so an operator-published replacement that reuses a bundled map ID cannot inherit coordinates from the bundled terrain. Match start and respawn request a new uniform random point independently for each player. `MapSetupCommand` is an operator-facing adapter over that same schema. It accepts either `/annimap setspawn <team> [1|2|3|4]` or short team aliases with an optional slot, validates player-position anchors against solid floor and two-block clearance, and gives a persistent-data-tagged Nexus selector stick. `MapDefinitionEditor` confines writes to the plugin data directory, backfills unset alternative slots from the primary spawn, keeps bounded timestamped backups, writes through a sibling temporary file, and rolls back if the complete configuration bundle no longer validates. A successful edit republishes `MapConfigurationSettings` immediately; world/template changes remain restart-only and are outside this command.

`MapWorkshopService` owns disposable administrator editing worlds separately
from both the running arena and immutable published templates. A draft lives in
`map-workshops/<draft>/map.yml` plus a bounded, validated world name. A draft
can start from `VoidMapChunkGenerator` or from a registered map template.
Registered-map clones materialize missing values from the configuration
manager's validated merged snapshot before changing the draft identity. Draft
creation decodes the complete game-map contract before registration and
transactionally removes its metadata and installed world if any subsequent
creation step fails.
Normal game block/interact rules explicitly yield in workshop worlds so
creative and WorldEdit changes remain editing operations rather than match
events. A bounded per-player return session restores the administrator's
original location, game mode, and flight state on explicit leave, disconnect,
or shutdown.

Publication is a two-stage operation. The server thread validates spawn
clearance, bounds, End Stone Nexuses, and support blocks, saves the world,
evacuates players, and unloads it. `WorldTemplatePackager` then performs only
bounded filesystem work asynchronously, excludes player data/statistics,
and atomically replaces an external `map-templates/<id>.zip`.
`MapPublicationFiles` separately owns the matching definition/registry writes,
bounded rollback copies, and activation edits. A complete
configuration candidate, including dynamically discovered `maps/*.yml`
documents, must validate before publication is accepted. Publication retargets
top-level and nested arena world references, including team class portals and
boss entry portals, from the disposable workshop name to the installed arena
world; the separate boss-dimension name is intentionally unchanged.
`MapTemplateRepository`
prefers those operator-owned archives over packaged resources; external active
arenas are reinstalled from their immutable archive on clean startup.

WorldEdit is deliberately not linked through its API. The launcher
installation workflow checksum-pins the official Bukkit JAR, while workshops
expose ordinary worlds that WorldEdit can edit. This keeps map lifecycle and
safety owned by this plugin and selection/brush tooling owned by WorldEdit.

Paper's `Block#getCollisionShape()` returns block-local bounding boxes even for a block at non-zero world coordinates. `ScoutCollisionShapeProvider` is the platform adapter that translates those boxes before the pure grapple-surface rules evaluate distance and contact face. Mock geometry and production geometry must therefore enter the rules in the same world-coordinate system.

### Legacy combat deployment

`server-config/OldCombatMechanics/config.yml` is the shared source of truth for
the owner-supplied pre-1.9 combat setup. `Install-Annihilation.ps1` downloads
OldCombatMechanics 2.5.1 from the official Paper Hangar endpoint, verifies the
exact SHA-256 and `plugin.yml` identity, removes obsolete copies, and then
atomically deploys the tracked configuration. The JAR remains an external
third-party dependency and is not committed. Automatic plugin updates are
disabled to keep the reviewed Paper 1.21.11 binary stable. Source:
https://hangar.papermc.io/kernitus/OldCombatMechanics/versions/2.5.1

`server-config/KnockbackSync/config.yml` separately owns latency
normalization. The installation workflow downloads the self-contained Bukkit build
1.3.6-dev-b141 from the official Modrinth project and verifies its pinned
SHA-256. OCM continues to define the pre-1.9 base vector; KnockbackSync observes
accepted direct player melee and adjusts the victim's vertical velocity when
latency means the client and server disagree about whether the victim has
landed. Player entity tracking remains at Paper's normal interval. Automatic
updates and player-facing update notifications are disabled so the reviewed
combination cannot silently change.

The selected KnockbackSync artifact shades and relocates its own PacketEvents
runtime, so it does not require or share the standalone PacketEvents plugin
removed by the Grim deployment. It is an upstream alpha explicitly listing
Paper 1.21.11. Live tests must cover ordinary ground/sprint/enchantment hits,
air combos at varied ping, and every class action that applies velocity shortly
after melee damage.

https://modrinth.com/plugin/knockbacksync/version/LbfETql3

### Runtime and deployment boundary

`start.bat` is the only server-owner startup command. Its
`Start-Annihilation.ps1` adapter performs bounded runtime validation, applies
already-staged world replacements, avoids duplicate Discord/Paper processes,
starts the optional configured Discord bot, and runs Paper in the foreground.
It contains no build, automated-test, dependency-installation, download, or
slash-registration path.

Development verification and installation are separate, coding-agent-owned
operations. `verify.bat` runs the clean composite Gradle build, Discord tests,
and launcher workflow checks, validates unambiguous production JAR identities,
and writes an ignored SHA-256 manifest only after success.
`install-plugin.bat` refuses changed or unverified artifacts, preserves
timestamped rollback copies, atomically installs stable game/bridge filenames,
removes stale duplicates, installs pinned third-party runtime dependencies and
tracked configuration, registers configured Discord commands, and invokes the
runtime launcher's validation-only path. Failed verification therefore cannot
replace the last working runtime.

## Design goals

The class subsystem will provide:

- one authoritative registration point without a giant behavior switch;
- small class implementations with explicit lifecycle and event ownership;
- shared services for recurring mechanics instead of duplicated maps and schedulers;
- source-traceable, configurable defaults;
- stable identifiers that can be migrated from existing player data;
- deterministic rules that can be unit tested without booting a full game;
- safe coexistence with legacy code during incremental migration.

It will not absorb unrelated game logic merely to achieve a visually tidy package tree.

## Target package layout

```text
me.jadehypixel.annihilation
├── AnnihilationPlugin.java
├── classes
│   ├── AnnihilationClass.java
│   ├── ClassId.java
│   ├── ClassMetadata.java
│   ├── ClassRegistry.java
│   ├── ClassRuntime.java
│   ├── PlayerClassService.java
│   ├── config
│   ├── cooldown
│   ├── event
│   ├── item
│   ├── lifecycle
│   ├── menu
│   ├── unlock
│   └── impl
├── combat
├── game
├── player
├── region
├── resource
├── team
└── world
```

Only packages required by the next migrated class will be introduced. The layout is a direction, not permission for a bulk move.

## Core class model

`ClassId` is a stable lower-case identifier, independent of display text and enum ordinals. Existing names such as `CIVILIAN` are migrated by name. Renames require explicit data aliases.

`ClassMetadata` is immutable and contains:

- identifier, display name, icon, short and long descriptions;
- unlock requirement;
- official source links;
- optional capability tags used for menus and diagnostics, not behavioral branching.

`AnnihilationClass` defines the narrow contract shared by all classes:

```java
public interface AnnihilationClass {
    ClassMetadata metadata();
    ClassLoadout loadout();
    Collection<? extends Listener> listeners(ClassEnvironment environment);

    default void onEquip(ClassPlayer player) {}
    default void onUnequip(ClassPlayer player, UnequipReason reason) {}
}
```

Passive and active mechanics are normally composed from focused listener or ability objects. A class may implement a small event listener directly when composition would obscure rather than simplify it. Bukkit event types are kept at the boundary; pure calculations are moved into ordinary Java rule objects.

`ClassRegistry` owns an insertion-ordered `Map<ClassId, AnnihilationClass>`. Implementations register during plugin startup. Duplicate IDs, missing metadata, and invalid loadouts fail startup with a clear error. Menus, selection, commands, and persistence query the registry; they do not switch on every class.

Class selection, preference, and account-shop GUI entries are built by
`ClassMenuItemFactory`. They carry their class ID in persistent item data instead
of deriving identity from icon material, which permits multiple classes to share
an icon safely and lets the shop render permanently locked classes as barriers
without losing click-to-purchase identity. The factory renders the metadata
short and detailed descriptions in aqua across each menu; account ownership and
temporary game access are separate status lines. The legacy catalog replaces
any of its six adapters with migrated implementations and appends newly
implemented classes in registration order, which allowed Archer to be added
without extending the legacy enum.

Main-lobby and voting spawn authoring is global rather than player-local.
`LobbySpawnEditor` stores exact navigation points in `lobby.yml`; a no-slot
`/setlobbyspawn` writes that one point to every main-lobby random slot, while
an explicit numbered command preserves intentional multi-spawn layouts. Once
validated settings activate, the plugin also writes the primary main-lobby and
the voting point into Paper's native world-spawn settings so vanilla fallback
routes cannot use stale world spawns.

Account class ownership is separate from the match-scoped class selection.
The account shop mutates only owned-class persistence; Public voting always
initializes its own selection to Civilian and later promotes only the class
chosen during that voting session. Farmer reward delivery is a class listener
boundary and intentionally creates world items, avoiding any inventory/stash
side effect.

`DropDestroyableClassItems` is the single explicit policy list for the narrow
exception to soulbound drop protection. The class-policy listener permits only
those IDs through the normal drop event; the plugin immediately removes their
item entity. All other tagged soulbound items continue to be cancelled before
they can leave a player's inventory.
The class-item material is part of the decision for common starter gear, which
lets every tagged wooden tool and leather armor piece break on drop without
mistaking an unrelated named stone or golden weapon for starter gear.

`LobbyWorldProtectionListener` owns the generic lobby/voting safety boundary:
it permits only `Openable` block interaction and cancels construction, buckets,
damage, and hunger. The plugin applies Adventure mode for the same worlds.
Voluntary self-`/kill` commands are marked before execution and consumed by the
death pipeline, which leaves respawn behavior intact while skipping statistics
and rank-reward accounting.

`PlayerClassService` owns selected and active class state and is the only component allowed to transition between them. A transition follows a fixed order:

1. validate availability and round restrictions;
2. invoke the old class's `onUnequip` with a reason;
3. clean class-scoped runtime resources;
4. update active state;
5. apply the new loadout at the appropriate spawn boundary;
6. invoke `onEquip`;
7. refresh menus and persistence.

The reasons include class change, death, disconnect, round end, plugin disable, and administrative reset. Mechanics that officially persist through death declare a narrower lifetime rather than bypassing cleanup ad hoc.

## Loadouts and class items

`ClassLoadout` describes equipment, inventory slots, quantities, enchantments, potion data, and layout categories. General Annihilation equipment—team-colored leather armor, compass, shield, and the current common basic tools—is assembled by a shared base-loadout policy. A class overrides only documented differences.

`ClassItemDefinition` uses a namespaced persistent-data key containing the class ID and item ID. Material and display name are presentation, not identity. This prevents an ordinary blaze powder, quartz, or dye from activating an ability.

Class items expose policies such as:

- soulbound or normally droppable;
- movable in inventory;
- retained or restored after death;
- usable from the main hand, off hand, or either;
- eligible to present ability readiness and cooldown state while held;
- usable while silenced, immobilized, in a protected region, or outside a running game.

Inventory layout remains player-configurable. Saved legacy layout keys will be translated when their class migrates.

## Unlock requirements

Unlock rules are values, not hard-coded menu branches. The initial model contains:

- `DefaultUnlock`;
- `RankUnlock(requiredScore)`;
- `XpPurchase(cost)`;
- `RankOrPurchase(requiredScore, cost)`.

The official common purchase price is 15,000 Shotbow XP. Civilian is default. Miner, Archer, Warrior, Healer, and Handyman are rank-only. Alchemist, Mercenary, and Scout support rank or purchase. The ownership store is abstracted because this standalone server does not have Shotbow's account service; the compatibility policy is documented separately.

## Cooldowns and time

`CooldownService` replaces class-specific timestamp maps. A cooldown key contains a namespace, ability ID, and scope. Supported scopes include player, class, target immunity, placed object, portal pair, and global song/spell group.

Cooldown definitions specify when the timer begins:

- on activation;
- after an active duration ends;
- after a hit or successful target selection;
- when a placed object is broken;
- when a persistent resource is destroyed.

That distinction is required for abilities such as Transporter portals, Assassin Leap, Bard songs, and Tinkerer pads. Runtime durations use server ticks for game behavior and a monotonic clock for service-level tests. Persisted wall-clock timestamps are used only where official behavior explicitly survives a disconnect or restart.

The service provides remaining time, readiness, atomic consume, reduction, reset, and action-bar feedback. It does not decide whether an ability is otherwise legal.

## Event routing and lifecycle resources

Each registered class supplies focused listeners. A `ClassEventRouter` guards player events by active class before invoking class behavior. World objects such as portals, traps, pads, buff boxes, and caches are indexed by their block positions and owning runtime IDs so that interactions do not require scanning all players.

`ClassRuntime` owns resources created by a player or class:

- scheduled tasks;
- temporary blocks and restoration records;
- spawned entities, projectiles, holograms, and fake markers;
- placed persistent objects;
- temporary potion, visibility, movement, and damage modifiers;
- target immunities and active ability sessions.

Every resource declares a lifetime such as ability, life, selected class, round, or explicit persistent-object lifetime. Cleanup is centralized and idempotent. This is essential for Shotbow mechanics that intentionally persist after death, including a complete Transporter portal pair, placed Tinkerer pads, and Bard's Buffbox.

Tinkerer is the first migrated round-lifetime placed support object. `TinkererPadAbility` stores one pad in paired base/plate `BlockObjectIndex` entries with the owner UUID, placement-time `TeamId`, pad definition, and exact original `BlockData` for both positions. Its ownership is deliberately independent of active-class lifecycle state, so death, disconnect, and class change do not erase it. Player break removes both indexes atomically before restoring both blocks; round end performs the same idempotent restoration for every survivor. Physics, pistons, and explosion block lists are intercepted because the official object lasts until a player breaks it. The monolithic generic block-break listener now ignores already-cancelled events, preventing class-owned restoration from being recorded as a second ordinary map mutation.

Tinkerer disenchantment is split between `TinkererCraftingAbility` and `TinkererEnchantExtraction`. A namespaced shapeless recipe makes Book-plus-durable-item discoverable to the server, while prepare/craft validation requires the active class, exactly one tagged starter book, exactly one full-durability enchanted non-armor item, and no extra ingredients. The transaction consumes one book, retains the stripped source item, and produces an ordinary untagged enchanted book. Vanilla stored enchantments and the prototype's Auto Smelt, Thor, and Replenish persistent-data formats are moved together so the existing anvil adapter can consume the result. Starter books remain soulbound and are explicitly rejected from Bookshelf output; extracted books are intentionally outside class-item policy.

Transporter is the second round-lifetime placed-object implementation. `TransporterPortalAbility` stores one owner/team/pair identity and up to two `TransporterPortalEndpoint` objects, with each physical endpoint indexed by `BlockPosition` and carrying exact original block data, its optional name, and its TextDisplay identity. A complete pair survives death, disconnect, and class change; an incomplete pair is removed on owner death through both the direct death event and the class lifecycle boundary; every remaining pair restores idempotently at round end. Transporter contributes only `/portal`, so the ordinary game `/kill` command remains available while one endpoint is placed and death cleanup removes that endpoint. An enemy main-hand right-click destroys the full connection even when another protection listener already denied the underlying block interaction. The pair identity is also the `PORTAL_PAIR` cooldown subject, so one successful traversal locks both endpoints regardless of which teammate used it. The configured local default is 0.4 seconds; this is an explicit owner-requested deviation from Shotbow's documented five seconds. Endpoint interaction/break, cover, fluid, piston, physics, entity-change, explosion, regeneration, and unexpected-replacement paths reconcile through one removal operation.

`EnchantingLevelCharge` isolates the local full-level enchanting rule from the monolithic inventory listener. `EnchantItemEvent#getExpLevelCost()` is the complete displayed requirement; the level hint is deliberately ignored. Before Paper performs its unavoidable native one-, two-, or three-level slot deduction, the listener charges only the supplemental amount. The two deductions therefore equal the displayed requirement exactly: a level-30 bottom-slot enchant leaves a level-30 player at zero. Successful enchanting also clears fractional bar progress; a later-cancelled event restores the pre-event level and progress snapshot.

Bard is the third round-lifetime placed-object implementation. `BardBoxAbility` indexes one `BardBox` per owner and physical position, snapshots its team and exact original block data, and keeps the selected native Jukebox record looping across death, disconnect, and class changes. Owner recall/break, enemy break, resource regeneration, invalid replacement, and round cleanup converge on one restoration path. Per-song cooldowns use a song-scoped subject, while switching and placement replacement use separate global and owner-scoped cooldowns. Teammates may inspect the current song but cannot destroy the box; environmental mutation is prevented because the official mechanic describes manual owner/enemy destruction.

`BardWeaknessCompensation` isolates a modern-platform mismatch: native Weakness III subtracts 12 attack damage, while the current official Bard page explicitly describes Intimidate as subtracting 1.5. It retains the visible Weakness III effect and adds a transient namespaced attack-damage modifier of +10.5 only while Bard owns that exact effect. Potion mutation, milk, death, disconnect/rejoin, expiry, and round cleanup reconcile the modifier independently of the persistent Buffbox.

Defender adds the first round-owned dropped-item object. `DefenderAlertAbility` consumes the tagged controller and indexes the resulting untagged Prismarine Shard by entity UUID and placement-time team. The item survives owner death, disconnect, and class change, cannot despawn, merge, enter a hopper, or take entity damage, and is removed at round cleanup. Ally and unknown-team pickup remains blocked; an empty-main-hand enemy receives an ordinary shard and atomically removes the index before nearby placement-team members are notified. This deliberately keeps Alert lifetime separate from the active Defender lifecycle, just as placed support objects are separate from their controllers.

`DefenderPassiveAbility` owns one transient namespaced maximum-health modifier and one mutation-tracked Regeneration I effect per active Defender. Its periodic reconciliation derives both from the same immutable friendly-Nexus snapshot, preserves externally owned Regeneration, clamps current health when the bonus shrinks, and removes only state it owns on range exit, class exit, or round cleanup.

Enchanter is the first class to contribute a modifier that can affect a different player's resource reward. `ResourceExperienceService` is the single delivery boundary for regenerating ore, log, gravel, and furnace-extraction experience. Contributors return multiplicative adjustments rather than delivering XP themselves; the service composes them, carries fractional points by recipient for exact long-term 1.25x behavior, validates overflow/non-finite output, and clears fractional carry at round end. The existing map remains responsible for deciding what is a resource and its base point value.

`EnchanterAbility` owns one timed Intensifier session per caster. Reward-time relation, world, active-class, and inclusive spherical range checks make the aura dynamic without snapshotting recipients; the caster is excluded, one qualifying allied aura is applied, and another Enchanter composes its own 2x passive with the 1.25x aura. Its damage listener uses `FinalDamageScaler` against post-modifier final damage so ordinary armor and Absorption calculations precede the configurable seven-health floor. Native `GENERIC_KILL` true damage is deliberately excluded for Succubus compatibility. Enchant mutation occurs after the ordinary enchant handler and changes at most one eligible enchantment without exceeding its native maximum.

Class-specific commands implement `ClassCommandContributor`. The central executor delegates a command before its ordinary handlers, allowing Transporter to own `/portal` without adding ability logic to the command switch. `/kill` remains owned by the normal game command path for every class. `ResourceRegenerationAware` provides the inverse boundary for map systems: the ore scheduler announces a regeneration before replacing Cobblestone, allowing a portal pair to close and restore its other endpoint without teaching the resource loop about Transporter internals.

Acrobat owns a narrow movement-permission session outside ordinary item state. Equipping it records the player's prior survival/adventure flight permission, enables the client double-tap input, and cancels every real flight toggle before applying the configured launch vector. Unequip and round cleanup restore the recorded permission; creative and spectator flight are never intercepted. The plugin's world-rule adapter also consults the active-class guard so a respawn or teleport cannot erase Acrobat's input permission after its lifecycle hook runs.

## Shared game services

Classes receive narrow facades rather than the plugin instance.

`GamePhaseState` models official phases 1 through 5 separately from the coarse round state. It exposes monotonic phase transitions and feature flags such as Nexus vulnerability, diamond availability, boss/shop availability, and Phase-5 Nexus damage. The plugin starts it with each round, advances Phases 1 through 4 after ten minutes apiece, leaves Phase 5 active until the game ends, rejects Phase-1 Nexus damage, applies two Nexus damage in Phase 5, starts its existing Boss system in Phase 4, and directly gates the Brewing Shop Blaze Powder and Weapon Shop Netherite Sword. Resource and Witch flags are not yet connected to complete map systems.

### Physical sign shops

The physical match shops are isolated under `shop/`; the existing `/shop`
command remains the account-level kit XP menu. `ShopCatalog` owns the immutable
audited Weapons and Brewing layouts, and `ShopEntry` carries slot, display,
reward-provider ID, quantity, physical currency, price, optional phase, and
message names. `ShopRewardFactory` resolves provider IDs through a replaceable
registry. Its `team-door` and `delaying-block` providers deliberately produce
the requested vanilla placeholder items today; their later game-wide item
factories can replace those providers without changing GUI or payment code.

`PhysicalShopService` builds holder-identified Adventure inventories and
resolves the opening player's owning `GameInstance` at both open and purchase
time. The player must be an assigned team participant in that instance's
running arena world, and the menu uses that same instance's phase. This keeps
map-authored signs valid for isolated Public and Hosted clones without reading
the legacy Public singleton. `ShopInventoryTransactions`
clones only the player's 36 storage slots, verifies exact Gold Ingot or Diamond
currency, simulates removal and reward insertion across stacks, then applies
one complete snapshot. Armor and offhand slots do not count, a payment stack
may free the slot used by its reward, and failure cannot partially charge or
drop an item. `ShopInventoryListener` cancels every unsupported GUI transfer
path and only routes ordinary left/right clicks on catalogued top slots.

`ShopPersistence` owns two plugin `NamespacedKey` values. `/shopwand` gives an
administrator a PDC-tagged Blaze Rod; a main-hand sign interaction writes the
shop type into the Sign TileState PDC, updates both Adventure sign faces, and
waxes it. Normal opening reads only that persistent type, never title or sign
text, so chunk unload and ordinary world persistence retain identity. Map
packages still need a typed shop-anchor manifest; current templates preserve
configured shop signs as block-entity data.

`TeamService` provides ally/enemy relationships for all four official teams. Scoreboard representation is an adapter detail. Code must not infer an enemy merely because a player is not Red or Blue. Transporter snapshots the owner's team when the first endpoint is placed, so allies can travel and are protected from breaking it even while the owner is offline. Bard similarly snapshots the Buffbox team for song targeting, teammate inspection, and break protection.

The service is now injected into `ClassEnvironment`; Archer uses it to filter Rain projectiles and Poison clouds, Healer uses it for area selection, direct targeting, and per-viewer health values, Handyman resolves the friendly Nexus without inferring team from colors, Mercenary records the marking team for its focus-fire modifier, Scout starts its Grapple combat tag only for an enemy hit, Alchemist protects cauldron ingredients from allies while allowing enemy theft, Immobilizer filters both target and area modes, Swapper rejects allied targets, Vampire filters every passive and active target through the same enemy relation, Tinkerer snapshots pad ownership while checking every user and breaker, Bard filters every song pulse and box interaction through the placement-time team, and Defender resolves both its live Nexus state and Alert audience without color inference. The current plugin adapter can report only Red and Blue because the map/game layer has not yet been expanded to Yellow and Green.

`NexusHealthService` retains its narrow repair operation and now optionally exposes an immutable `NexusSnapshot`: team, Nexus block location, safe Warp destination, current health, and baseline health. Defender consumes this read model rather than reaching into the monolithic map fields. The current Siege 1v1 adapter supplies Red and Blue snapshots and uses each team spawn as the provisional safe destination near its Nexus; future map data can provide all four teams and exact destinations without changing the class.

`RegionService` answers nexus radius, protected-region, boss-arena, void-risk, map-bound, and legal-placement questions. Numeric regions are map configuration, not class constants. Scorpio is the first map-bound consumer; Dasher composes the same boundary with its collision-safe destination resolver and player-aware protection predicate, and Bard rejects Buffbox placement in the reported boss arena. The production adapter exposes the current Siege playable rectangle, configured protected areas, and a provisional boss-arena cuboid derived from the configured boss spawn plus the legacy cleanup radius; it treats non-arena worlds as unrestricted. It does not yet expose team-sensitive Nexus subregions, so Dasher's documented friendly-Nexus exception and Bard's exact Wither-arena edge remain map-integration verification gates rather than class-local coordinate logic.

`MovementStatusService` is the shared query boundary for custom movement restrictions and immunity. `MovementLockService` contributes temporary reference-counted locks to that query, and its Paper listener cancels voluntary jumps while leaving external knockback intact. Immobilizer owns the first locks: its Slowness XI/negative Jump Boost state supplies the client-visible physical hold while Scout, Acrobat, Assassin, and future class-movement producers consult the shared query and reject activation. Registrations are idempotent and round cleanup clears any orphaned state.

Scout separates terrain-contact recognition, surface policy, and launch math. `ScoutGrappleSurfaceRules` evaluates actual collision boxes: one exact full cube accepts only a nearest top/bottom face, while partial/multi-box geometry such as fences, walls, panes, stairs, and trapdoors may accept side contact. Both server `IN_GROUND` and the bounded moving-hook sampler use that same resolver within 0.5 blocks, so event paths cannot bypass the face policy and a hook that never reaches collision geometry cannot launch. `ScoutGrapplePhysics` applies one configurable, owner-calibrated vector from horizontal displacement, signed vertical displacement, an upward-anchor-only bonus, distance lift, base lift, retained player momentum, and a final magnitude clamp. The upward bonus uses `max(0, hookY - playerY)`, so hill/ledge hooks gain climb without increasing level or downward-anchor lift. Momentum projected opposite the hook is removed before composition; a directly overhead hook removes horizontal momentum entirely. Velocity is applied synchronously with the accepted reel, and the cast-owned sampler is cancelled through existing lifecycle cleanup. Grapple uses a utility item policy so the shared held-item presenter never emits READY or cooldown text; its near-instant ability cooldown is still enforced silently, while the separate combat lock retains actionable rejection feedback.

`MovementImmunityService` contributes temporary, reference-counted immunity grants into that same query. Its central listener cancels Paper's native knockback event while a grant exists, and Swapper, Immobilizer, Scorpio, and future Wizard movement producers reject a target for which `isMovementImmune` is true. The production adapter also reports a player with the class-selection inventory open as movement-immune, preventing a Scorpio pull during class change. Berserker owns the first grant: Unbreakable Will holds it for exactly the active session while a focused class listener rejects the five listed negative potion effects. Closing or clearing a grant is idempotent so overlapping immunity sources and round cleanup cannot accidentally expose or strand a player.

`FallDamageImmunityService` is the matching reference-counted boundary for temporary fall protection. Its central listener cancels only fall damage and resets accumulated fall distance while at least one registration exists. `TimedFallDamageImmunityTracker` owns one refreshable registration per player for an ability source, protects a replacement grant from stale expiry callbacks, and closes every grant at round cleanup. Swapper uses it for the enemy's ten-second grant; Scorpio reuses it for the enemy's official ten seconds and the provisional five-second ally-launch grant. Independent sources still reference-count correctly.

Scorpio owns the first framework-thrown projectile lifecycle. It launches a native Snowball with a Nether Star visual, tracks it as an active-class resource for exactly three seconds, and uses current Bukkit's cancellable `ProjectileHitEvent` to let nonmatching relationships continue through the shot without Paper's deprecated collision event. Damage is suppressed, block/valid-player contact closes the resource idempotently, and class change, death, disconnect, shutdown, or round end removes every pending projectile and presentation task.

`PlayerPositionSwapService` is a small transactional teleport primitive. It exchanges coordinates/world while preserving each participant's own yaw, pitch, velocity, and fall-distance state, routes both teleports through Paper's cancellable plugin cause, and rolls the first teleport back if the second is rejected. Swapper validates the official 5.0.0 caster origin before calling it and starts cooldown/effects only after a complete exchange.

`PlayerTargetResolver` is the shared crosshair-selection seam for player-targeted line-of-sight abilities. Its Paper adapter uses the native entity ray trace without making class or team decisions. Healer, Mercenary, Swapper, and Vampire Dispatch compose their own sourced range, relation, visibility, facing, movement, and landing rules around it, while focused tests inject an exact selected player.

`FreshSpawnService` records a monotonic timestamp whenever the game applies a spawn kit. Progression mechanics can query the age against their sourced protection window without duplicating timers or tying eligibility to a particular class. Berserker uses the official approximately-30-second anti-farming window, which originated in the now-superseded leveling-Bow Robin Hood design. The service clears with the round and deliberately does not treat an arbitrary class change as a fresh spawn.

`ConcealedEquipmentSession` is the shared temporary-equipment primitive for visibility classes. It removes armor and the off-hand item, audits replacements once per tick, and restores the newest replacement without overwriting it while returning every displaced item to inventory or dropping overflow. A death-specific close path releases already-concealed equipment into the event drops and avoids duplicating gear that Bukkit captured between audits. Assassin owns the first session; normal expiry, class change, disconnect, death, plugin disable, and round cleanup all close it idempotently. Spy should reuse this boundary instead of maintaining a second armor map.

`PrivateGlowingSession` owns a fixed, deduplicated target set for one viewer and never changes server-global entity Glowing. Its Paper presenter sends viewer-specific fake Glowing for a bounded duration, then restores the target's genuine current Glowing effect or explicitly removes the fake view. Vampire Blood Sense uses it for the activation-time enemy snapshot and tracks the session as an active-class resource, so natural expiry, replacement, death, class change, disconnect, shutdown, and round end all restore client state idempotently.

`PrivateBlockPreview` owns one viewer-specific fake block. Replacing or hiding the marker restores the server's current block data rather than a stale snapshot, and close is idempotent. Dasher refreshes this component every two ticks while its tagged Blink is held, selecting Emerald, Gold, or Diamond from the resolved actual landing distance. The target resolver snapshots mutable Bukkit locations before deriving a centered landing, while Paper-only passability remains behind an injectable collision seam so geometry rules can be tested without weakening the live predicate. Future placement previews should reuse this ownership component instead of sending untracked block-change packets.

`HealthDisplaySession` owns one per-viewer dummy below-name objective, filters
and updates entries without leaking team data, removes stale scores, and
restores any objective it temporarily displaced. The retained sidebar session
no longer replaces a viewer's scoreboard on every refresh, while the existing
rebind guard still handles genuine third-party replacement. Healer uses it for
nearby ally/enemy values and Succubus for enemy-only current health; future
health-display classes should compose this session rather than register
competing objectives directly.

`CombatService` makes damage intent explicit:

- physical damage participates in armor, enchantment, critical, potion, and blocking rules as appropriate;
- projectile and explosion damage preserve their native mitigation and event taxonomy;
- magic damage follows Minecraft magic/protection behavior;
- true damage bypasses mitigation only where the official source explicitly says so;
- supplemental class damage declares whether it can crit, inherit Strength, ignite, knock back, or award kill credit.

`PaperCombatService` is the first typed-damage implementation. It maps resolved physical, projectile, explosion, magic, fire, drowning, and explicitly sourced true-damage intents onto Paper `DamageType` values and attaches the responsible player when kill credit is requested. A direct-source overload preserves the causing player while allowing a class projectile to remain the native direct entity. Thor uses native `MAGIC`, preserving Protection/Resistance mitigation without ordinary armor mitigation; Pyro uses native `ON_FIRE` for its provisional already-burning Firestorm branch; Hunter uses native `MOB_PROJECTILE` and `PLAYER_EXPLOSION` for Flurry and Blast. Succubus establishes the true-damage policy as native `GENERIC_KILL`: it bypasses armor, enchantment protection, Resistance, Shields, and ordinary invulnerability frames while retaining Paper's event/death pipeline and native Absorption behavior. Unresolved critical/Strength inheritance is still rejected. Tests can inject a recorder or deterministic combat fixture through the same environment boundary instead of relying on unsupported MockBukkit custom-damage application.

`ArmorPointProvider` is the narrow Paper attribute seam for mechanics based on displayed armor points. Berserker uses it for the armor-difference multiplier and Immobilizer uses it for hold duration and the naked-invisible exclusion. Each class owns its sourced clamping/formula while tests can inject exact armor values despite MockBukkit's missing armor attribute.

The planned full service still needs to coordinate combat tags, arrow ownership, and more complex kill attribution. It must avoid recursive re-entry when future class listeners add damage.

`BlockingItemService` is the implemented Annihilation 5.0.0 blocking primitive. It adds Paper's native `blocks_attacks` component to every class-created or later-acquired sword and to only the tagged Lumberjack starter axe. The component has no start delay, uses a 90-degree horizontal arc, and removes 50% of blockable incoming damage. Native item use supplies held state, client animation, release handling, and off-hand action priority; no synthetic timed “blocking” flag is maintained. Inventory acquisition listeners make decoration idempotent, and framework startup validates the component against the running Paper implementation. Shotbow's per-player disable preference and live confirmation of angle/weapon wear remain outside this primitive.

`FireEffectService` is the shared owner and attribution boundary for class-created burning. It fires the ordinary cancellable Bukkit combustion event, never shortens a longer existing burn, records the causing player with a monotonic expiry, supplies that owner to fire-tick kill attribution, and clears ownership when the fire is extinguished, the victim dies or disconnects, or the round ends. Pyro uses it for melee, Bow, and Firestorm ignition rather than maintaining three incompatible burn maps. It intentionally does not decide team eligibility, damage taxonomy, or class-specific duration; those remain with the originating class.

`FinalDamageScaler` handles mutation of an already-running damage event. Bukkit exposes a mutable raw damage value while Mercenary's official 2.5.0 rule multiplies the final value after all calculations. The scaler evaluates the event's active modifier functions and solves for the raw value whose computed final damage equals the requested final result. Mercenary requests a multiplier, Vampire requests exactly one additional post-mitigation health on a successful drain, and Scout requests half final fall damage while its tagged Grapple is held. All three keep armor, enchantment, Resistance, Absorption, attribution, and the ordinary Minecraft damage path intact instead of replacing it with a second damage event. It complements `PaperCombatService`, which originates a new explicitly typed class-damage event.

`PlayerDamageSourceResolver` provides one attribution path for direct players, player-shot projectiles, Paper causing entities, and burn ticks retained by `FireEffectService`. Robin Hood uses it to decide whether a Steed may be damaged; Tank uses the same result to decide whether a negated hit consumes stamina. The utility does not decide team relationships or whether damage should be cancelled, keeping class policy out of shared combat infrastructure.

`ClassMenuService` isolates live-Paper inventory-view construction from class listeners. Civilian uses it for Craft O' Matic. Alchemist reuses the boundary for temporary take-only Tome rewards and a read-only Enhanced Potion guide, keeping inventory construction out of its probability and recipe rules.

Alchemist is the first framework class to combine all three placed/dynamic-item patterns. Its private stand uses `BlockObjectIndex` for constant-time owner lookup, blocks teammate and hopper access, halves the current Paper recipe time, spills contents on cleanup, and returns a newly tagged stand after an owner, enemy, or explosion break. Enhanced Potion recipes and Tome weights are isolated from Bukkit event routing. Dynamically created potions keep a stable class-item ID even though they are not starter-loadout entries; the Alchemist component enforces their soulbound drop/death behavior, container restriction, class-use restriction, and class-change cleanup.

`OreRewardService` preserves the map's single ore regeneration/reward owner while allowing an active registered class to prepare reward amounts and observe items actually inserted into inventory. Miner uses this extension for yield and Blast Furnace progress; future gathering classes can add focused contributors without a class switch in the block handler.

`LogRewardService` is the equivalent narrow extension for the existing regenerating map-log handler. The map still validates and removes the block, records its exact material, owns the ten-second restoration, and grants experience; the service asks only the active registered class for a final item count and inserts that exact material directly into inventory. Lumberjack uses it for the official 80% extra-log roll without duplicating protection, regeneration, or placement rules in a class listener.

`ResourceExperienceService` centralizes vanilla enchanting-experience points earned from the map's regenerating ores, logs, gravel, and furnace extraction. It composes registered multipliers and retains fractional remainders per player, so four one-point rewards under Enchanter's 1.25x Intensifier award exactly five points instead of losing each fraction. It deliberately excludes combat, support-ledger, pad, and portal rewards because the official Enchanter text limits the passive to gathering resources.

Farmer keeps renewable crops as a class-local, block-position-indexed lifecycle because they are neither fixed map resources nor permanent placed objects. A successful mature harvest snapshots the crop material and Farmer team, schedules a one-tick age-zero replant, and owns an 80-second protection record. The low-priority guard blocks allied non-Farmers before generic block handling; the monitor-stage transition creates rewards or releases the record only after every protection/region listener has accepted the break. Enemy breaks cancel ownership instead of leaving an autonomous growth task. This narrow model avoids teaching the monolithic map-resource handler about one class while leaving room for a future shared crop/resource service if Builder or Engineer actually needs it.

Builder separates active-class controllers from round-owned world objects. `BuilderResourceDropAbility` owns the tagged take-only package menu and player cooldown, while `BuilderPlacementExperience` listens only to successful placements by an active Builder. `BuilderReplicationCacheAbility` indexes one Composter-backed cache by owner and `BlockPosition`, stores exact replaced `BlockData`, produces into a bounded integer store, and manages the 60-second overflow stash independently from inventory layout. A placed cache survives death and class change; the controller item is reconciled on equip, respawn, and join so a cache broken while its owner is dead cannot leak a duplicate into the lobby. `BuilderDelayingBlockAbility` similarly snapshots owner, placement-time team, and original block data, but its tagged item is intentionally non-soulbound and usable by every class because Obvious Osmium made Delaying Blocks class-independent. Both object types restore before map-resource regeneration and at round cleanup. The future Engineer implementation can query the narrow charge-defusal predicate without teaching Builder about Engineer explosives.

Neptune keeps temporary terrain, native item mechanics, and aquatic state in separate focused components. `NeptuneGroundFreezeAbility` rasterizes the published 11-by-7 cardinal footprint (with its six-step diagonal bound), snapshots exact Water/Lava `BlockData`, refreshes per-block expiry, permits the generated Ice to be broken, releases ownership on every later successful placement, and otherwise restores only Ice/Air so unrelated construction is never overwritten. `NeptuneTidebringerAbility` changes the tagged Trident between native Riptide and Loyalty enchantments, gates both native launches behind one player cooldown, tracks Curse projectiles only until collision, and schedules attributed drowning pulses that terminate when the victim submerges or reaches rain. `NeptuneAquaticAbility` owns air preservation and a short refreshed Dolphins Grace proxy. `NeptuneEnvironmentProbe` isolates Paper's fluid/weather queries for deterministic lifecycle tests without replacing native production behavior.

Spider separates its three unrelated lifecycles. `SpiderVineAbility` scans a small configurable volume around every enabled Spider, constructs native `MultipleFacing` Vine data only against solid horizontal supports, refreshes nearby records, and silently restores the original air after the official ten-second trail lifetime. `SpiderWebAbility` treats each thrown Snowball or behind placement as one capped owner session, rasterizes a surface-oriented pyramid through `SpiderWebGeometry`, snapshots every replaced air block, prevents harvesting, returns one tagged Web after the official twenty-second deployed lifetime, and restores on death, class change, resource regeneration, or round cleanup without overwriting later construction. `SpiderLandingGraceAbility` uses final fall damage plus current Absorption to decide actual lethality, then leaves one heart and grants the two published native effects. The unpublished vine scan and pyramid dimensions are isolated in `SpiderSettings` rather than embedded in event routing.

Rift Walker keeps target policy, landing policy, presentation, and channel state separate. `RiftDestinationResolver` enumerates friendly-base, enemy-territory, and online-teammate destinations and revalidates dynamic player targets throughout the ten-second channel, including team, playable-map, Nexus-proximity, potion invisibility, and Bukkit visibility checks. `RiftLandingResolver` converts existing typed Nexus/base map data into a configurable enemy-land projection and searches only near the map-authored base height for a solid floor with two-block clearance, avoiding mutable high towers. `RiftWalkerAbility` owns the paged menu and one scheduled session per caster, draws the fixed green ring, cancels on leaving it or lifecycle/manual invalidation, selects sneaking allies only at completion, teleports at most four players, applies Weakness II, and starts one cooldown scaled by successful teleports. Published timings and party size live beside explicitly provisional radius and map-placement values in `RiftWalkerSettings`.

Robin Hood separates its two unrelated active lifecycles. `RobinHoodSteedAbility` owns a round-scoped state per player, indexes each live Horse back to its summoner, uses the requested 20-health Horse, permits immediate manual dismissal without a death cooldown, preserves health across ordinary despawns, and applies a configurable two-second remount lock after an accepted hit ejects its owner. It resolves direct, projectile, attributed-explosion, and owned-fire attackers before allowing damage, filters harmful potion categories, and removes every entity at lifecycle boundaries. The ordinary cooldown service owns the remount timer and 80-second actual-death lockout. `RobinHoodAerialAgilityAbility` owns the cancellable Slow Falling session separately, starts its 30-second cooldown on activation, and restores a displaced prior effect on a best-effort basis. Published values and owner-directed overrides live in `RobinHoodSettings`; mount state does not leak into the central plugin or a class switch.

Tank separates held defense from active movement. `TankDefensiveStanceAbility` owns one stamina state per equipped player, derives stance start/release from native held-use state plus exact sword/off-hand Shield equipment, filters the published fall exception before cancelling damage, consumes stamina only for attributed enemy hits, and composes `MovementLockService` with temporary movement effects at exhaustion. The same component owns nearby ally Arrow/fire cancellation and the tick-exact release-gated Devastating Edge window, applying the double hit through `FinalDamageScaler`. `TankShieldChargeAbility` owns one bounded movement session per Tank, records enemies already crossed, emits attributed physical damage and Nausea once per target, honors movement immunity for knockback, and delegates its 60-second player cooldown to `CooldownService`. Published and explicitly provisional constants are confined to `TankSettings`.

Sniper keeps conversion state on the Bow rather than in a player-mode map. `SniperBowAbility` marks ordinary non-boss Bows as Compound Bows with namespaced mode data, so enchanting, inventory movement, dropping, and handoff retain the selected Normal/Sniper state without a central item switch. Full-draw Sniper shots preserve native arrow consumption, deterministically apply the published durability table, suppress the later one-point vanilla wear, remove gravity, and compensate Paper's velocity-based arrow damage while multiplying speed. One shared monitor owns the published 113-block projectile limit instead of scheduling a task per Arrow. `SniperRules` contains full-draw, durability, damage, and recoil calculations; official values and the provisional recoil angle are isolated in `SniperSettings`.

Ninja separates its three retained mechanics by lifetime and platform boundary. `NinjaShurikenAbility` owns three-projectile physical/magic volleys, per-consumed-item return tasks, requested two-point attributed true damage, magic-effect duration stacking, and projectile cleanup; its launcher is injectable because the Paper and test environments represent spawned Snowballs differently. `NinjaSmokeBombAbility` keeps already-thrown fuse state and active smoke fields independent of the caster's later selected class, repeatedly derives ally/enemy recipients from `TeamService`, and never shortens a longer Speed II effect. `NinjaSilentStepsAbility` records and restores the native silent flag; Paper exposes no footstep-sound packet filter, so that adapter and its broader effect are isolated for later replacement. Owner direction removed Ascension completely. Published and provisional constants remain distinguishable in `NinjaSettings`, while reserve-item, spread, knockback, and stacking calculations are pure `NinjaRules` functions.

Hunter separates persistent trap ownership from transient missile ownership. `HunterTrapAbility` indexes unchanged terrain locations rather than replacing blocks, owns one trap per player/type, derives the automatic surface footprint, and sends recurring marker particles only to current teammates; activation removes the trap before applying its sourced effect. `HunterFlurryAbility` tracks native Shulker Bullets by projectile UUID, supplies their assigned enemy targets and 20-second lifetime, handles punch/projectile-hit ordering idempotently, originates attributed projectile damage with the bullet as direct source, and opens a bounded viewer-only glow session on impact. `HunterMissileLauncher`, `HunterTeamDoorBreaker`, and the private-glow presenter keep Paper spawning, absent map Team Doors, and packet presentation behind replaceable seams. Published and provisional numbers remain distinguishable in `HunterSettings`, while footprint, range, and knockback calculations live in `HunterRules`.

Engineer introduces `RoundBlockOwnership`, a reusable round-scoped record of ordinary player placements and their placement-time teams. Successful breaks, burns, entity changes, and explosions remove records, while natural blocks are absent by construction. Piston movement conservatively forgets moved records so a stale coordinate can never make map terrain destructible; exact falling-block, multi-block, plugin-created-object, and restart semantics remain an explicit integration boundary.

`EngineerBunkerBusterAbility` separates native falling-TNT presentation from controlled block destruction. `EngineerChargeLauncher` is injectable; production charges use native primed TNT with gravity but no native blast, begin their exact tick fuse only after landing, query Builder through the narrow `EngineerChargeDefense` seam, and emit a synthetic `EntityExplodeEvent` containing only enemy-owned eligible blocks. Existing object-protection listeners may remove entries, after which Engineer destroys only the surviving originally eligible set and applies separately attributed enemy-only explosion damage. Charge state is round-owned, while selection and cooldown are player-owned. `EngineerEvertoolAbility` preserves a tagged unbreakable item's metadata while selecting the appropriate Stone tool or Shears, and `EngineerMartyrdomAbility` uses an injected administrative-death predicate so the official `/kill` exclusion does not leak command bookkeeping into the class.

`TerrainMutationProtection` is the narrow composition boundary for temporary class terrain that must preserve round objects. Transporter implements it by exposing only whether a live portal endpoint occupies a location; the temporary-terrain owner does not know what a portal pair is. Protections compose without a class switch, allowing later Team Doors or other placed objects to join the same boundary.

Bloodmage separates direct-hit probability, temporary attributes, and round terrain. `BloodmagePoisonAbility` owns only the sourced direct-enemy-melee roll. `BloodmageCorruptAbility` uses a non-stacking transient maximum-health modifier with death/quit/expiry cleanup, while leaving an already-cast effect alive across an ordinary caster class change. `BloodmageTerraformAbility` owns overlap-safe zones and one exact original-`BlockData` snapshot per coordinate, reference-counts overlapping zones, restores before resource regeneration and at round cleanup, and refuses to overwrite Transporter endpoints, tile entities, protected regions, or Boss arenas. Published values and explicitly provisional Terraform geometry/timing/palette constants are isolated in `BloodmageSettings` and `BloodmageRules` rather than spread through listeners.

Spy composes visibility rather than creating another equipment map. `SpyVanishAbility` owns stationary-sneak charging and one concealment session with independent Vanish/Flee reasons; `ConcealedEquipmentSession` leaves every real slot untouched and sends enemy-only fake empty equipment, including main hand. Native Invisibility retains compatibility with the existing Mercenary, Immobilizer, Rift Walker, Vampire, Swapper, and Succubus eligibility checks. `VanishProtection` is the narrow status boundary through which Mercenary exposes only whether its exact Mark session blocks Vanish. `SpyBackstabAbility` contains direct-enemy-melee routing, while geometry is pure in `SpyRules`. `SpyFleeAbility` owns cooldown/Nexus policy and transient clone scheduling behind `SpyCloneSpawner`; production uses Paper's player-profile `Mannequin`, while tests use a deterministic handle. Published timings and damage live beside explicitly provisional rear-angle and clone-presentation values in `SpySettings`.

Wizard separates spell selection, impact acquisition, target policy, and world mutation. `WizardSpellbookAbility` owns the per-player selection and protected nine-slot menu; Wand input only cycles or delegates a cast. `WizardCastAbility` has independent per-spell keys and a shared kit key, now configured to the requested 45 seconds per used spell and 25 seconds before a different spell. `WizardImpactResolver` is the replaceable Paper ray-trace boundary for the unpublished instant-cast range/collision rule. The cast component applies exact spherical enemy areas, composes shared movement/fall immunity for Whirlwind, and routes Arcane Bolt through `WizardDamageApplicator` as armor-reducible physical damage with ordinary melee kill credit. `WizardSpellImmunityTracker` models the official 20-second target-and-spell immunity globally rather than per caster. `WizardFireBlocks` owns only air converted to temporary Inferno fire and relinquishes a coordinate immediately if another block replaces it.

`NexusDamageService` is the single post-hit extension point for class mechanics. The central Nexus owner reports one validated hit context containing the attacker, target team, actual health removed, and current phase; the service routes it only to the attacker's active registered class. `NexusHealthService` is the controlled write boundary back into plugin-owned Nexus health. Handyman uses both boundaries to roll once per block hit and repair its own living Nexus without adding a class branch to the Nexus handler. Successful repairs also feed the persistent Nexus Heal statistic introduced by official 2.16.0.

`AnnihilationXpService` is the class-facing award boundary for Shotbow-style support rewards. The standalone plugin adapter writes to its existing local XP ledger; Healer uses this boundary for the official per-player healing reward without reaching into persistence or confusing it with vanilla enchanting experience.

`AdminXpCommand` owns the separate administrative currency path. `/givexp` and `/addxp` require the default-operator `annihilation.admin.givexp` permission, resolve only online or previously persisted players, validate positive integer amounts and overflow, update the same local ledger, save synchronously, and notify an online recipient. This keeps permission, parsing, and feedback outside the main command switch while leaving persistence in the existing game adapter.

Rank progression is a separate `long` ledger. `RankDefinition` is the sole ordered threshold registry; `RankService` resolves ranks and interval progress; and `DefaultRankXpService` owns synchronized lifetime `rank_xp` values, persistence requests, structured logging, overflow saturation, cancellable `PlayerRankXpChangeEvent`, observable `PlayerRankUpEvent`, and same-player recursion rejection. Neither this service nor `/rank` references the existing kit-XP map, Bukkit level/experience, experience orbs, or scoreboards. `KitXpCommand` is a behavior-preserving extraction of `/xp` around the original spendable ledger.

`RankMatchService` owns one explicit match snapshot rather than spreading anti-farm state across listeners. Per-player sessions contain earned Rank XP, category breakdown, rewarded kills/assists/defence, Nexus and activity cap progress, repeat-victim windows, result idempotency, and the starting rank. Recent-damage contributions, processed Nexus-hit identities, and death-until-respawn guards are match-owned and cleared at their lifecycle boundaries. The service applies the per-reward policy, Nexus cap, then overall cap before calling `RankXpService`. `RankProgressionListener` is the Paper ingestion adapter for accumulated movement, combat damage, mining, class-item interaction, respawn and logout; the central plugin submits authoritative resolved kills, actual Nexus health loss/destruction, match start, successful result, administrative abort and cleanup.

`RankCommand` and `RankAdminCommand` share `RankPlayerDirectory`, so both support online and persistently known players without blocking name lookup. `RankUpPresentationListener` consumes the committed event for private title/sound feedback and configurable main-rank announcements. A running match snapshots `RankProgressionSettings`; live reload changes presentation and the next match's policy without mutating already-earned session accounting.

Other shared abstractions are introduced as demanded by real classes: packet-level visibility/vanish, movement locks, temporary effects, block ownership/restoration, projectiles, targeting, and holograms.

## Configuration

Framework configuration is stored separately from class defaults. Each implementation owns a typed configuration record loaded from a section such as `classes.warrior`. Defaults in the bundled configuration must match the chosen official behavior and cite the corresponding research entry in code comments or metadata.

Configuration can expose balance values needed for a private-server deployment, but changing them makes the server non-canonical. The running configuration is validated at startup for negative durations, impossible probabilities, invalid materials, missing item IDs, and mutually inconsistent ranges.

`PluginConfigurationMigrator` versions generated root-configuration changes.
Version 9 adds Hosted modifier availability and bounded Phase-5 damage/bleed
tuning only when absent. Version 8 adds Hosted late-join, Nexus-health
bounds/default and kit-ban
mode/count defaults only when absent. Version 7 adds Hosted enablement,
global/per-host limits, creation cooldown,
draft expiry, default visibility, reconnect grace and abandonment grace only
when absent. Version 6 changes only the unchanged Scout horizontal default from
`0.28` to `0.26` and adds the `0.06` upward-anchor bonus; customized values are
preserved. Version 5 adds the earlier complete Scout physics profile when
absent and lowers only its three unchanged prior vertical defaults. Root
version 4 migrates unchanged prior Scout, Robin Hood, and Wizard defaults and
adds Robin Hood's remount and Scorpio's teleport-delay keys. Bundle migration
version 3 moves physics keys written by the short-lived experimental per-class
layout back to that root compatibility source, translates its old exact
defaults to the latest values, and removes the stale class keys so they cannot
shadow the corrected values or produce unknown-key warnings. Bundle version 6
applies the root version-7 Hosted additions for installations initialized
directly through the bundle manager; bundle version 5 adds the configured
two-player team queue window. Bundle version 4
updates an unchanged one-entry boss portal list from `central` to `central`
plus `secondary`; customized portal lists are preserved. Earlier Transporter,
Acrobat, Assassin, Bard, and Robin speed migrations remain narrowly
value-matched.

Unknown official values are not assigned arbitrary canonical defaults. The affected mechanic remains disabled or the legacy behavior remains isolated until a documented decision is made in `KnownDifferences.md`.

## Persistence

Player data is versioned. The first migration preserves current YAML ownership, selected class, and layout data while translating legacy enum names to stable IDs. Reads tolerate old data; successful writes use the new schema. A backup is made before an irreversible schema migration.

Player-data schema 3 added `players.<uuid>.rank_xp` as a non-negative `long`.
Schema 4 adds mandatory Public and Hosted statistic objects plus the completed
session journal; legacy flat statistics migrate into Public only. A missing
Rank XP field loads as zero. Kit XP remains at the unchanged `.xp` key, and
neither it nor the dormant historical `.rankPoints` field is converted into
Rank XP. Every accepted Rank XP mutation uses the existing immediate YAML save
boundary; synchronized in-memory mutation prevents close-together awards from
losing increments.

Runtime objects are not assumed to survive a server restart unless an official mechanic requires it and the implementation explicitly serializes them. Official persistence through player death or class changes is distinct from restart persistence.

Berserker maximum-heart progression follows this distinction: it is keyed by player for the active round, remains while the player changes class or disconnects, is reduced by death on any class, and is discarded when the round or plugin ends. Only the active Berserker receives the transient max-health attribute modifier.

## Testing strategy

Testing is layered:

- pure unit tests cover probabilities, damage formulas, cooldown transitions, unlock rules, phase gates, loadout composition, and targeting predicates;
- service tests cover equip/unequip cleanup, persistent lifetimes, data migration, and duplicate registration;
- Paper-facing interaction tests cover event cancellation, item identity, projectiles, inventories, blocks, and potion application where the available harness accurately models them;
- manual scenarios cover visual, movement, timing, and multi-player behavior that a server mock cannot reproduce reliably.

Random mechanics receive an injected random source so tests can exercise every branch deterministically. Schedulers and clocks are injectable for the same reason.

## Incremental migration

The framework is introduced as a strangler layer around the monolith:

1. Bootstrap the registry and services from `AnnihilationPlugin`.
2. Add a legacy adapter so unmigrated kit selection and loadouts continue to function.
3. Migrate Civilian end to end and remove only its old branches.
4. Repeat for one class at a time, compiling and testing after each.
5. Move shared game behavior out of the monolith only when at least one migrated class needs the boundary.
6. Delete the legacy `Kit` enum and adapter only when the final class and saved-data migration are verified.

At no checkpoint should both the legacy handler and new listener activate the same ability.

## Combat logout and rejoin resolution

`CombatLogoutService` is the server-thread authority for logout bodies. It
does not own another inventory snapshot: `GameRejoinSession` remains the one
canonical, immutable player-state reservation and now carries a typed
`RejoinOutcome`. The combat service stores only body identity, timestamps and
its exact-once state machine (`ACTIVE`, `RECLAIMING`, `KILLED`,
`EXPIRED_SAFE`, `RESOLVED`). `GameRejoinState.replace` is a compare-and-swap
boundary, so an expiry or kill cannot replace a reservation already consumed
by rejoin.

Entity mechanics are delegated to `CombatLogoutBodyManager`, eligible
snapshot drops to `CombatLogoutDropEmitter`, and clone-aware enemy-base
classification to `EnemyNexusLogoutPolicy`. This keeps Paper entity/chunk
bookkeeping and map-region policy out of the exact-once session coordinator.

`CombatTagTracker` owns absolute combat-tag expiry. Accepted, attributed enemy
damage in the same running `GameInstance` extends the tag; self, friendly,
cross-instance, cancelled and environmental damage does not. The configured
tag remains shared with existing combat handling.

Only combat-tagged leaves create a Zombie body. The body is marked with
instance/player/session/team/expiry PDC, retains one reference-counted plugin
chunk ticket, has no AI or movement, and displays cloned equipment only.
Equipment on the entity is never drop authority. Valid same-instance enemy
damage resolves against the canonical snapshot; lethal resolution claims
`KILLED` before clearing the entity and emitting filtered items once.
Reconnect claims `RECLAIMING` before reading the body's final health/location.
Safe expiry atomically changes the rejoin outcome and removes the body without
drops.

Enemy Nexus/base restriction is resolved from the current instance's cloned
map and team protection regions, with the configured enemy-Nexus radius as the
fallback when a base region is unavailable. Own-team regions are never
restricted. Untagged restricted leaves save an equipment-empty
`RESPAWN_WITH_KIT` outcome without spawning an entity. Tagged restricted
bodies use the normal kill/drop path, but expiry also deletes the snapshot
equipment and produces `RESPAWN_WITH_KIT`.

The service removes bodies without loot on terminal games, world unload,
plugin shutdown, confirmed administrator cleanup, and orphan recovery.
Sessions are process-local; no restart persistence is inferred.

## Anticheat compatibility boundary

`AnticheatCompatibilityBridge` is an optional Bukkit-services adapter, not a gameplay dependency. It observes accepted `PlayerTeleportEvent` and `PlayerVelocityEvent` mutations at MONITOR priority and publishes exact destinations/vectors with the active class and match ID. If the anticheat service is absent, it is a no-op.

Infinite log, gravel, melon, and ore nodes publish an exact-coordinate `RESOURCE_REGENERATION` mining modifier before replacing the block. The modifier has a two-second bounded lifetime and cannot authorize another coordinate. Class/team/phase/match context continues to synchronize every ten ticks. The anticheat owns action expiry and unique handles; this plugin does not query detector thresholds or change behavior based on evidence.

The bridge maps those actions to detection families: movement/teleport/velocity
actions can suppress `Simulation`, combat modifiers can suppress `Reach`, and
mining/block-interaction modifiers can suppress `FastBreak`. It deliberately
distinguishes client attack evidence from this plugin's projectile, ability,
environmental, and attributed server damage. Additional class-specific physics
must use the typed API (`MovementModifier`, `CombatModifier`, or
`MiningModifier`) at the mutation site; broad “ignore checks” windows and
class-wide exemptions are prohibited.
