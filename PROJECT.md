# AnnihilationPlugin

## July 2026 kit polish follow-up

Nexus and authored base-protection regions continue to reject breaking,
placement, class abilities, and water flow, while allowing ordinary interaction
with existing map blocks such as chests, anvils, crafting tables, and brewing
stands. This uses a distinct map-policy interaction decision rather than
loosening building protection.

The tracked Siege 1v1 map archive and definition now match the currently
published two-team template. New Hosted instances therefore use the same
spawns, Nexus blocks, protection regions, class portals, and boss anchors as
the authored local map rather than the retired coordinate system. `/nexuswand`
only creates a team selector; map/team validation happens when it is used in
an editable arena or workshop, so issuing it from a Hosted lobby cannot reject
a valid team based on that lobby world.

Changing class through a live class portal now keeps a player's stronger normal
tool or armor instead of adding the incoming passive wooden, stone, leather, or
otherwise weaker equivalent. Tagged ability equipment remains guaranteed; for
example, Thor still receives the golden hammer even when carrying a stronger
ordinary axe.

Self-issued `/kill` is treated as a voluntary reset and is excluded from death,
kill, assist, and rank-reward accounting. Main lobby, Public voting, and Hosted
pregame worlds now use Adventure mode with full generic-damage, hunger,
breaking, placement, bucket, and non-door-interaction protection; doors,
trapdoors, and fence gates remain usable.

Player-approved soulbound kit items now support a controlled drop-to-destroy
action. The drop key removes only the listed item instantly; it never creates
a transferable world item and does not change death restoration or the
protection of every unlisted soulbound item.
Every tagged common wooden starter tool and leather armor piece follows that
same drop-to-destroy rule without including similarly named stone or golden
class weapons.

Account purchases in `/shop` now only grant ownership: they never select or
equip that kit. Each player enters a Public voting lobby as Civilian, then may
choose an allowed kit for that next game. Farmer's special crop and tall-grass
rewards now appear as ground drops at the Farmer rather than entering the
inventory. Discord `/stats` now requires either a Public or Hosted selection
and returns only that category's statistics.

`/setlobbyspawn` without a slot now replaces all four random main-lobby
locations, so every normal lobby return uses the newly authored location.
Operators can still configure a deliberate four-point spread with
`/setlobbyspawn <1|2|3|4>`. Applying either main-lobby or voting spawn also
updates the corresponding Paper world fallback spawn, closing vanilla fallback
paths that could otherwise use an outdated world location.

The kit selector, preference selector and `/shop` now render each class's
existing short and detailed metadata descriptions in aqua, matching the
requested readable class-card style. `/shop` represents classes that are not
permanently owned with a barrier while retaining their persistent class ID, so
the visible lock state cannot break click-to-purchase behavior. A class that is
only temporarily available in a Hosted game remains visibly not owned and says
why it can still be selected for that game.

Saved class selections now restore defensively at plugin startup. If a player
no longer owns their persisted class, it is reset to Civilian with a server
warning instead of disabling the plugin; main-lobby routing and its protected
navigation items therefore remain available after restart. Weapons and Brewing
signs resolve the opening player's running game instance and phase, so the same
map-authored signs work in both Public and Hosted arena clones.

Lobby, voting, and Hosted pregame worlds reject block breaking while isolated
map-workshop worlds remain editable. Startup no longer registers the removed
`/kit` command, preventing its missing command declaration from disabling the
entire plugin and every remaining command.

Hosted pregame participants receive only their class selector; the team selector
and guest-side Hosted team mutation path have been removed. The host assigns all
pregame teams through the Hosted controls or `/hostgame team`, preventing guests
from moving themselves between teams before the match starts.

The follow-up playtest pass makes Scout hooks pass through players, raises the
configurable upward grapple profile, permits casting while either the short
cooldown or enemy-hit combat tag is active, blocks the boost until those gates
expire, and clears the five-second victim-side combat tag on death.

Arena crops cannot be trampled and now grow at a deterministic configurable
three-times rate. Infinite mines and Farmer rewards deliver inventory resources
such as Raw Gold rather than placeable ore blocks; ore-block placement and
spawned ore-block items are rejected in active arenas.

Bard now has separate Buffbox and Recall items: placement consumes the box,
while recall or valid destruction returns it through the inventory/stash
boundary. Spider rejected placements retain their original stack. Spy true
vanish hides the entire entity from enemies so held-slot packets cannot flash.
Archer Poison lasts ten seconds and its tagged arrow is reconciled after every
shot. Neptune no longer grants Dolphin's Grace.

`/kit` and `/enchants` are absent from the registered command surface.
WorldEdit's OP bypass is disabled and `/adminmode` explicitly grants or denies
its permissions for the session. Running instances count only online players
inside that game's arena or boss world before abandonment. The main-lobby
sidebar now reads Public, Hosted, and voting state from the same browser
directory, and Hosted controls offer click-driven team and captain assignment.
Discord `/stats` defaults to two category-specific embeds and retains explicit
Public/Hosted choices.

The warning-enabled composite build passes 1,070 tests with 11 intentional
skips, and the Discord bot passes all 13 tests. A clean build could not delete
the anticheat JAR while the owner's live Paper process had it loaded; the same
complete build without cleaning passed. Live multiplayer physics, packet
visibility, WorldEdit permission, crop timing, sidebar, and instance cleanup
remain manual checks.

## July 2026 kit polish and consistency pass

The kit-polish branch unifies arena block decisions behind the authored map
definition, removes the obsolete origin-radius protection fallback, and adds
`/anni debug region here` for exact instance, map, region, and denial
diagnostics. Water placement, dispenser water, bottle filling, flow, class
abilities, breaking, and placement now consult the same clone-aware region
policy.

Civilian is the per-game default class. Class selections are stored by
`GameInstance`, survive re-entry into that same game, and never leak into
another Public or Hosted game. The player-facing `/kit`, `/kits`, and
`/enchants` command surfaces and bundled resource pack have been removed.

Held ability items now show one shared action-bar status owner: `Ready`, whole
seconds above one second, and tenths below one second. Only the held tagged
ability item and a cooldown owned by that item are eligible. The display is
cleared outside active participation and cannot expose another game.

The requested class corrections cover Acrobat, Archer, Bard, Bloodmage,
Builder/Delaying Blocks, Defender, Farmer, Handyman, Hunter, Immobilizer,
Lumberjack, Mercenary, Neptune, Ninja, Rift Walker, Robin Hood, Scorpio,
Scout, Spider, Spy, and Thor. Shared changes include four-second fresh-spawn
protection, protected farmland, a configurable three-times crop-growth step,
true per-instance placed-object identity and cleanup, and inventory-or-stash
returns for owned class objects. Ninja Ascension has been removed and its
Shuriken deals two true health points. Scout uses the new separately clamped
horizontal/vertical model specified for this deployment.

The branch passes the warning-enabled clean composite Gradle build: 1,002
plugin tests run with 11 intentional skips and all tracked anticheat modules
pass. The Discord bot installs cleanly with no reported vulnerabilities and
passes all 12 tests. Live multiplayer movement, packet presentation, authored
map boundaries, and concurrent-instance scenarios remain manual checks.

## Anticheat reporting and targeted prevention

The tracked `anticheat/` project now has a production-candidate
bridge around pinned GrimAC 2.3.73. It observes only Grim's exact `Simulation`,
`Reach`, and `FastBreak` flags. Movement remains report-only; Reach and
FastBreak use Grim's compensated packet cancellation when enabled. Every Grim
command, kick, ban, webhook, proxy alert, and setback remains cancelled. Packet
modification stays denied for every other check. The former custom PacketEvents
detector remains as research source but is no longer deployed.
Real Discord detections begin at `MEDIUM`. Movement additionally has to reach a
decaying evidence score of 16, roughly four to five closely grouped invalid
findings,
which keeps isolated observations in local evidence instead of notifying
Discord. Discord embeds use plain-language movement, reach, and fast-breaking
descriptions with only the player, match context, location, severity, evidence
summary, and shared event ID.
In-game staff alerts use the same plain-language activity names and state the
severity directly. Every raw finding is still persisted, while sustained
findings are combined into a first alert and one grouped summary instead of
flooding staff chat.

This plugin continues to publish class, team, phase, match, exact accepted
teleports and velocities, and exact infinite-resource replacement actions
through the optional typed API. Applicable player-specific actions suppress
only their matching detection family. There are no kicks, bans, movement
setbacks, or punishment commands. Private cheat-client and full-match
calibration remain incomplete; see `anticheat/DeploymentGuide.md`,
`anticheat/CheckAllowlist.md`, and `anticheat/TestingMatrix.md`.

AnnihilationPlugin is a Paper reimplementation of Shotbow's Annihilation. The project aims to reproduce the current official game and all 40 current classes as closely as Paper permits, while keeping class behavior isolated, configurable, testable, and easy to extend.

## Accuracy policy

Behavior is chosen in this order:

1. The current official Shotbow Wiki class page.
2. A newer official Shotbow changelog, announcement, or developer post.
3. An older official Shotbow changelog or developer post when the current wiki is silent.
4. Community material only when official sources are exhausted, and only with the resulting assumption recorded.

Historical behavior is not carried forward merely because it is better documented. Conflicts, missing values, and unavoidable Paper differences belong in [KnownDifferences.md](KnownDifferences.md); they must not be silently guessed in code.

The research snapshot was taken on 14–15 July 2026. The primary references are the official [Annihilation overview](https://wiki.shotbow.net/Annihilation), [class category](https://wiki.shotbow.net/Category:Annihilation_Classes), [class list](https://wiki.shotbow.net/Annihilation_Classes), [ranking system](https://wiki.shotbow.net/Annihilation_Ranking_System), and [game summary](https://wiki.shotbow.net/Annihilation_Game_Summary). Per-class findings and sources are in [ClassResearch.md](ClassResearch.md); every researched non-class gameplay system, source conflict, current status, and implementation priority is in [GameplayAudit.md](GameplayAudit.md).

## Current state

The existing plugin is a playable prototype, not yet an accurate Shotbow implementation.

- The multi-game migration now has an audited architecture contract and its
  first eight architecture milestones through the Hosted-rules and separated
  statistics boundaries.
  Every registered match carries an explicit
  Public/Hosted category; the registry enforces unique IDs, mutable worlds and
  player ownership; phases, teams, Nexus health, kit rules, modifier choices
  and task scopes are isolated. The existing playable match is registered as a
  Public instance, its match reward paths consult a central category policy,
  and its arena is a unique disposable clone of an immutable registered map
  template. Creation is transactional, load/validation failures roll back,
  completed worlds unload before bounded deletion, and map/class-portal/boss-
  portal coordinates retarget in memory without modifying the source template.
  The main lobby now supplies protected PDC Game Selector and Create Custom
  Game items, a secure registry-backed `/games` browser and a Shotbow-inspired
  live sidebar. One retained viewer session renders main-lobby, voting,
  team-selection, active and spectating contexts from the owning
  `GameInstance`; phase and Nexus changes refresh only that game's viewers,
  and one shared one-second task updates visible authoritative boss
  cooldowns. Viewer-specific TAB lists isolate the main lobby and every Hosted
  game while treating Public voting and the active Public arena as one player
  group. Restart cleanup removes persisted plugin scoreboard memberships, and
  join routing no longer mistakes a stale Red/Blue presentation entry for
  membership in the newly created Public game. The permanent configured public
  address is `play.anniheaven.net` and no networking value is inferred. Phase 3 now opens
  exactly one next-game ballot while the active match continues. Ongoing-game
  entry uses explicit team/class staging, phase-aware cutoffs, one-use loadout
  admission, Public rank entry, and four-second spawn protection. Players may
  choose either team; a choice that would put it more than two players ahead
  waits in that team's FIFO queue. A running-match disconnect, kick, or
  `/lobby` leave now reserves that exact team and selected class through one
  authoritative snapshot of inventory, equipment, vitals, XP, potion effects
  and location. Untagged normal leaves remain safe. A combat-tagged leave
  creates one visible, immobile `[LOGGER]` body for the configurable 20-second
  default. Only an active enemy in the same game can damage it; a kill drops
  eligible snapshot items once and produces a kit respawn, while survival
  restores the body's final location and health. Enemy Nexus/base leaves
  always become kit respawns: untagged leaves lose gear without an entity and
  tagged bodies lose gear on safe expiry. The Game Browser exposes the
  reservation only to its owner; restoration never reapplies starter gear
  and falls back to team spawn if the saved stand is unsafe. One remaining
  player keeps the match alive. An empty match starts the configurable
  30-second abandonment grace, which a successful rejoin cancels. Players can
  now create a Hosted lobby through a revision-checked map/visibility/review
  wizard. Only confirmation clones and registers its disposable map world.
  Public or instance-whitelisted access is enforced by UUID without touching
  Paper's server whitelist. Every Hosted game now owns a unique clone of the
  configured voting lobby, a unique playable map clone and, when the authored
  boss source exists, a unique boss-world clone. Hosts and authorized guests
  stage only in their game's pregame world; no Hosted lobby or mutable arena
  is reused by another match. The host is a normal participant and receives Hosted team/class
  selectors alongside instance-scoped controls for visibility, invitations
  and confirmed cancellation. Reconnect grace preserves an unstarted lobby
  only while another member remains online; the final disconnect destroys the
  empty pregame instance immediately.
  `/lobby` fully cleans active class, combat, movement, bar and route state.
  In a running match it retains only the player's authoritative instance
  membership plus a single-use team/class/inventory/vitals/effects/location
  snapshot, exposing that match as Rejoinable without granting starter gear
  twice. Outside a running match it releases membership normally. An unstarted Hosted
  lobby closes and destroys its worlds as soon as its final member leaves or
  disconnects. Every Hosted inventory now uses an explicit lifecycle-managed
  GUI session.
  Map/visibility choices, review values, rules, Nexus HP, modifiers, kit bans,
  captain progress, whitelist/team summaries, team readiness and `/games`
  entries update in the already-open inventory. Stable holder matching handles
  Paper inventory wrappers, and the refreshed inventory is synchronized to
  the client after each render. Same-tick changes are
  coalesced, unrelated instances are not scanned, and monotonic draft/game
  revisions reject stale clicks before they can mutate authority state.
  Successful Hosted rule changes publish their refreshed state before
  presentation callbacks, so a modifier selection takes effect on the first
  click.
  Hosts can now configure validated per-instance Nexus HP, temporary all-kit
  access, host or team-captain global bans, bans per team, late joining, and
  both initial modifier definitions. Teams/captains and bans are authority-
  checked, duplicate captain bans are rejected, confirmation readiness is
  enforced, and direct kit selection revalidates bans below the GUI. Start
  readiness is recalculated on every relevant state change and displays every
  blocking reason. Hosts and captains can open a paginated live ban selector
  with `/hostgame ban`; captain confirmations and globally unique selections
  refresh all viewers immediately. Start performs the complete instance
  validation and delegates through an explicit
  runtime gateway. Hosted matches now launch in their own disposable arena
  with independent phase clocks, Nexus health/damage, diamond activation,
  team/class state, respawn handling, combat attribution, scoreboards,
  boss bars, modifier tasks, abandonment deadlines and terminal cleanup.
  Match start removes the host's setup controls and locks visibility, teams,
  captains, kits, bans, Nexus health, modifiers, late joining, start and
  cancellation. The host then plays as an ordinary participant; only the
  instance whitelist remains host-manageable for admission while running.
  Running games can accept a validated late join or one-use rejoin without
  reading or mutating the Public match state.
  Public and Hosted player totals are isolated behind a mandatory statistics
  category derived from the owning game. Public match completion writes a
  restart-persistent, idempotent session record with map, timing, result,
  Nexus/rule metadata and per-player rows. Hosted wins, cancellations,
  failures and abandonment use the same idempotent journal under the separate
  Hosted category; players who leave before the terminal event remain in that
  game's participation history. Legacy flat totals migrate into
  Public only under `playerdata.yml` schema 4. `/stats [player]
  [public|hosted]`, stats API schema 2 and the Discord category option expose
  the ledgers separately. UUIDs are canonical, names remain display metadata,
  and private instance whitelist membership is never persisted in or returned
  by the stats contract.
- The repository now has a clean shared-development baseline: generated output, dependencies, private environment state, IDE files, and unrelated projects are excluded; `README.md` is the entry point; `AGENTS.md` defines mandatory agent boundaries; `DEVELOPMENT.md` defines setup/testing/releases; `HANDOFF.md` records subsystem ownership; and pull requests use a validation/deployment checklist.
- GitHub pushes on any development branch can now publish one plain-language Discord embed per commit through the shared bot identity. The notification contains its branch, author, clickable commit, change size, and changed files; commit bodies provide the explanation and a tested changed-area summary is used as fallback. Administrator-only `/devlog status`, `/devlog test`, and `/devlog announce` commands support configuration checks and manual notices without weakening `/stats`.
- All 40 official classes now have selectable framework implementations: Civilian, Miner, Archer, Warrior, Healer, Handyman, Mercenary, Scout, Alchemist, Acrobat, Lumberjack, Pyro, Thor, Berserker, Assassin, Immobilizer, Swapper, Succubus, Scorpio, Vampire, Dasher, Tinkerer, Transporter, Bard, Defender, Enchanter, Farmer, Builder, Neptune, Spider, Rift Walker, Robin Hood, Tank, Sniper, Ninja, Hunter, Engineer, Bloodmage, Spy, and Wizard. No selectable class ability remains in the embedded legacy handler.
- None yet satisfies every completion criterion in [ImplementedClasses.md](ImplementedClasses.md); Civilian has the common Nexus Compass behavior for configured targets and Paper-facing interaction coverage, but is awaiting four-team map integration and manual multiplayer verification.
- Most production logic is held in one `AnnihilationPlugin` class, including game flow, item creation, storage, commands, teams, cosmetics, resource regeneration, and HTTP stat submission.
- The game currently supports Red and Blue only and uses the owner-supplied Siege 1v1 arena in place of Coastal. The map bundle contains only the two required Anvil regions and verified Red/Blue spawn markers, End Stone Nexuses, protection regions, center/diamond marker, bounds, build cap, and paired boss-portal structures. `annihilation_siege_1v1` is now the canonical template identity; each match installs and validates a unique `anni_siege-1v1_<game>` runtime clone and deletes it at completion. The "Siege 1v1" name is owner-supplied and is not represented as an official Shotbow map revision.
- `start.bat` is now runtime-only and remains the owner's single command. It
  validates the already-installed Paper/game/anticheat/combat/WorldEdit files,
  pinned hashes, environment settings, Java, EULA, icon, and configured
  Discord dependencies; then starts Discord followed by Paper without building,
  testing, downloading, or registering commands. Coding agents run the
  separate verified build/install workflow, which produces a hash manifest,
  preserves rollback backups, atomically installs stable plugin filenames,
  removes stale duplicates, deploys pinned dependencies/configuration, and
  validates the completed runtime before handoff.
- Operators can grant immediately persisted local kit-purchase currency with `/givexp <player> <amount>` or `/addxp`; other senders are denied by `annihilation.admin.givexp`.
- The supplied angel-and-apples artwork is installed as the multiplayer-list
  server icon. A canonical 64-by-64 PNG is tracked under `server-config/`, and
  the coding installation workflow validates and atomically deploys it to the
  Paper server root; `start.bat` performs a quick installed-header/dimension
  check.
- The local `lobby` and `voting` worlds now come from the owner's distinct
  `MainLobby` and `VotingLobby` saves. Their configured teleport points use the
  saved player positions at `-6574.319359,63.0,-6579.127957` and
  `-5490.760414,75.0,4925.518297`, respectively, so the two stages no longer
  share terrain or coordinates. Imported player/session data and unused
  Nether/End dimension data are excluded. Runtime world folders remain outside
  git; the displaced local worlds are retained in a timestamped recovery
  backup.
- Operators can now author lobby placement in game with `/annilobby`.
  `/annilobby setspawn lobby [1|2|3|4]` stores one of the four randomized main
  lobby spawn slots, `/annilobby setspawn voting` stores the voting lobby
  spawn, and `/annilobby setworld <lobby|voting> [world]` updates the loaded
  world folder used by that lobby. The command writes `lobby.yml` with bounded
  backups, validates the full configuration bundle, hot-refreshes lobby
  settings, and is gated behind `/adminmode` like the other setup tools.
- Player-run admin tools are session-gated behind `/adminmode`. Admin mode is
  off by default, resets on quit/restart, blocks Annihilation setup/admin
  commands while disabled, and suppresses common WorldEdit permissions so the
  wooden axe remains usable for normal playtesting. It does not grant op or new
  permissions; it only unlocks tools the player already has permission to use.
- Arena builders can create restart-safe Weapons and Brewing shop signs with
  `/shopwand <weapons|brewing>`. The sign and wand identities use plugin-owned
  persistent data rather than visible text. During a running match, team
  participants can buy the audited stock with physical Gold Ingots; the
  Phase-5 Netherite Sword consumes Diamonds. Shop inventories use internal
  holders, hide gated entries until the existing phase state unlocks them, and
  apply payment plus reward as one simulated storage transaction so a full
  inventory is never charged.
- Team base class portals, boss entry portals, boss-world anchors, the
  match-scoped boss director, boss-specific Legendary pools, team Boss Buff
  claims, and a generic temporary item stash now have separate production
  services. Team portals activate when a player enters their authored portal
  blocks without depending on disabled vanilla Nether travel. They require a
  continuous one-second dwell, exit the player before opening a stable class
  selector, and allow a clean retry if the selector is closed without choosing.
  Class changes replace only positively tagged starter items; earned gear,
  player state, and superior equipped armor remain untouched. Boss encounters
  support exactly The Wither, Celariel, and Firwen, one active encounter,
  Phase-4 activation, deterministic damage attribution, exact portal
  restoration, configurable cooldown/return timings, and safe
  `CONFIGURATION_BLOCKED` behavior until the isolated boss world, two enabled
  portal entrances, and required anchors are authored. The Wither is the only
  Wither placeholder and only its tagged
  block changes, spawn/projectile explosions, and projectiles lose terrain
  effects; ordinary server Withers remain untouched. Administrators can use
  `/bossadmin forcespawn <the_wither|celariel|firwen>` at their current
  location while an ordinary automatic encounter remains configuration-blocked.
- Operators configure these features with `/portalwand class <team>`,
  `/bosswand portal 1`, `/bosswand portal 2`, `/bosswand arena create`, the
  five boss-world anchor forms of `/bosswand`, and `/bosswand status`.
  Workshop draft IDs can be supplied to boss-world anchor commands so a clone
  can own its arena destination before publication. The physical claim star now
  gives every eligible online
  teammate one unique, match-bound Boss Buff token; overflow uses `/stash` for
  three minutes. A token opens the fixed 54-slot Boss Shop and is consumed only
  after one complete factory-created reward has been inserted and its UUID
  atomically marked redeemed. `/bossloot` is a fixed read-only 45-slot
  catalogue, supports the three active-boss filters, and
  `/bossloot give <player> <legendary-id>` is the factory-backed admin test
  path. The former arbitrary YAML loot editors and placeholder Boss Buff item
  have been removed.
- The boss-item registry contains all 16 normal Boss Shop rewards and all 21
  requested Legendary items. Equal-weight active pools contain five The Wither
  items, five Celariel items, and four Firwen items. Six Tarus items and
  Detonator's Mark from Easter Bunny remain catalogue/admin-test entries only;
  neither legacy source is a spawnable boss. Item identity, token provenance,
  and controlled projectiles use persistent data rather than names or
  materials. Player/item/ability cooldown keys survive hand, slot, copy, and
  relog changes for the match. Owned potion effects, Wither Shot entities,
  Reaper fangs, frost snapshots, bow marks, charge/hold sessions, and GUI state
  all have explicit death, logout, match-end, or disable cleanup.
- The clean composite build succeeds without compiler warnings on Java 21
  against Paper `1.21.11-R0.1-SNAPSHOT`. The current plugin suite has 971
  tests: 969 pass and two obsolete Builder Replication Cache scenarios are
  explicitly skipped because that controller was removed. The current
  12,419,468-byte JAR has SHA-256
  `69613EDA9109C14CCDD2047EB404C80C665E28932249F1473516084E4713DFA1`.
  All 62 tracked anticheat tests and all 12 Discord-bot tests also pass.
- The July 2026 correction adds ability-item-only action-bar presentation with progressive whole-second cooldowns, unique non-merging class-item identities, Tank-only shields, desired-tool block breaking, locked brewing fuel, pre-Phase-3 diamond suppression, phase timing boss bars, concurrent adult bosses, and recent-player damage attribution for effect deaths. Passive equipment, ordinary tools, the Nexus Compass, and starter potions no longer produce class READY/cooldown messages.
- The multi-game isolation hardening gives every instance its own phase/boss
  bar viewer indexes, resolves class-portal regions from immutable template
  coordinates into each clone, and validates the live Nether Portal blocks.
  Public start, phase, kill, Nexus and boss presentation no longer broadcasts
  into Hosted games. Team relationships require the same running instance,
  active participation and non-spectator state; per-viewer scoreboard team IDs
  keep Hosted nametag colours isolated. `/hostgame team <player> <team>` now
  resolves names case-insensitively, enforces host/admin authority and the
  two-player lead rule, then refreshes authoritative Hosted state only after a
  real assignment.
- Normal `/kit` access is disabled in favour of the owning team's class portal;
  operators retain explicit testing access through
  `annihilation.admin.kit-test`. Held ability items now display only green
  `Ready` or a yellow whole-second cooldown, with no duplicate item name.
- Player and world teardown now use explicit boundaries. Class runtimes release
  their owned entities, tasks and exact-`BlockData` mutations; a defensive
  player cleanup removes plugin attribute modifiers, movement,
  flight, fire/freeze/fall and action-bar residue. Hard match transitions also
  clear potion effects, while class changes preserve ordinary brewed effects
  and authoritative cooldown timers.
  Disposable Public/Hosted worlds capture and restore weather, thunder and
  time before teardown.
- The follow-up correction makes class selection immediately clean Tinkerer pads and Bard boxes, keeps Spy/Assassin inventories physically intact during viewer-only concealment, repairs repeatable Acrobat recharge, separates Scout casting from its 0.2-second boost cooldown, requires Scout's hook to connect to solid terrain before applying velocity, delays Scorpio pulls by 0.3 seconds, and applies the requested Wizard and Robin Hood timing/mount rules. Existing version-3 configurations migrate only unchanged prior defaults.
- The latest playtest correction makes any enemy main-hand right-click destroy the full Transporter connection even through a previously cancelled protected-block interaction, allows ordinary `/kill` while only one endpoint exists, guarantees the resulting death removes that endpoint, and charges Enchanting Table uses from the complete displayed pre-enchant level requirement.
- Scout now uses a configurable owner-calibrated grapple profile with displacement-based horizontal pull, low baseline lift, an additional upward-anchor-only term, retained sprint-jump momentum, and a total-speed clamp. The latest tuning reduces horizontal pull from `0.28` to `0.26` and adds `0.06` lift per block an anchor is above the player. Paper-confirmed terrain pulls no longer depend on a brittle adjacent-full-block scan, while a bounded solid-contact sampler records a touch before the hook visibly settles and still rejects reels that never reach terrain.
- Successful Scout and Transporter interactions no longer emit redundant action-bar confirmations. Restriction, cooldown, error, command-result, and portal-destruction notifications remain because they communicate actionable state.
- Scout's Grapple is excluded from held READY/progressive cooldown presentation, and a reel attempted during its near-instant 0.2-second cooldown now fails silently. The five-second combat-lock rejection remains visible because it materially prevents use.
- The directional Scout build migrated a schema-5 runtime copy to schema 6, verified `0.26` horizontal and `0.06` upward-only bonus values on disk, initialized all 40 classes on isolated Paper 1.21.11 without failure log entries, and shut down cleanly through authenticated RCON.
- Scout contact now follows collision geometry: full 1×1×1 blocks accept only top/bottom faces, while partial shapes such as fences retain side grappling. Retained movement momentum can no longer oppose the hook's horizontal direction, and directly overhead anchors discard horizontal drift instead of launching the player backward.
- Paper exposes block collision boxes in block-local coordinates. The Scout adapter now translates them into world coordinates before contact-distance and face checks, repairing the live-server failure that the earlier MockBukkit geometry did not reproduce.
- Operators can configure the active arena in game with `/annimap`: four
  numbered safe spawn points per team, dedicated Defender warp spawns, authored
  Rift Walker enemy-territory landings, Nexus blocks selected with a tagged
  stick, and named map-wide full-height protection footprints selected with
  `/annimap protect wand` or `/annimap protect pos1/pos2`. Match start and
  respawn select uniformly from the team's configured spawn points. Red/Blue
  shorthand commands such as `/setredspawn 2`, `/setreddefspawn`, and
  `/setredrift` call the same editor. Protection boxes save through
  `/annimap protect save <id>` using only the selected X/Z corners and remove
  through `/annimap protect remove <id>`. Changes are validated, saved
  atomically to the active `maps/<id>.yml`, backed up with a ten-version
  retention limit, and applied immediately without creating a second map store.
- Operators can now create an entirely void two- or four-team workshop world, clone any registered map into an isolated admin copy, replace a workshop's terrain from a registered template, edit it with WorldEdit, and publish the unloaded world as an operator-owned playable map. Publication strips player data, writes the template/map registry atomically with bounded backups, validates the complete configuration candidate, and never mutates the currently running arena. Moving a Nexus with the selector translates that team's existing protection box with it. Activation is explicit and takes effect only after a clean restart.
- Portal wands now recognize workshop drafts as first-class edit targets.
  `/portalwand class <team>` stores the complete connected Nether Portal for
  that team, while `/bosswand portal <id>` accepts any block inside one valid
  End Portal Frame ring and stores its exact 3-by-3 interior. Publishing a
  workshop carries both features into the playable definition and retargets
  their nested world references without changing the isolated boss dimension.
- A typed server-wide environment policy disables ordinary Nether and End
  travel/worlds, all vanilla `minecraft` advancements, fire spread and block
  burning, and automatic hostile/passive creature spawning. Authored team
  class portals and active boss-entry portals remain functional because their
  services consume those exact portal locations before ordinary dimension
  travel is rejected. Plugin/command/spawn-egg creature creation remains
  available for bosses, the future Witch feature, and administrator testing.
  The deployed WorldEdit configuration also disables its default compass
  navigation wand so administrators can use the class Nexus compass normally;
  WorldEdit navigation remains available through commands or explicit tools.
  the coding installation workflow also writes the matching Paper, Bukkit, and
  Spigot settings with timestamped rollback backups; `start.bat` only validates
  them.
- Registered-map cloning now uses the same merged definition as active gameplay, so a legacy operator YAML missing newer Defender or Rift anchors still produces a complete draft. Creation validates the full definition before exposing the draft and cleans partial files/worlds after failure instead of reserving an unusable draft ID.
- Alternative spawn compatibility now defaults to an empty list rather than old bundled coordinates. An operator-published map can safely reuse `siege-1v1` without inheriting spawn points from the original bundled terrain and disabling the plugin during startup validation.
- The coding installation workflow installs the official WorldEdit 7.3.19 Bukkit artifact from Modrinth after verifying its exact SHA-256 and plugin identity. This is the newest stable Bukkit release explicitly listing Minecraft 1.21.11 that still targets Java 21; WorldEdit 7.4.4 requires Java 25 and is deliberately rejected. WorldEdit remains an external server dependency rather than a committed JAR or a compile-time dependency of the game plugin.
- The exact collision-shape build loads all 40 classes on isolated Paper 1.21.11 without failure log entries and shuts down through authenticated RCON with every dimension saved.
- The regression build migrated a real stale Scout class-file profile to root schema 5/bundle schema 3, loaded all 40 classes on isolated Paper 1.21.11 without Scout configuration warnings or failure log entries, verified the corrected `0.04`/`0.0167`/`0.15` values on disk, and shut down through authenticated RCON with all dimensions saved.
- A complete private-server Rank Progression subsystem now keeps permanent `long` Rank XP separate from spendable kit XP and Minecraft experience. It provides 22 ordered ranks through Annihilator, `/rank`, offline `/rank <player>`, `/rankadmin`, rank-up events/presentation, schema-3 `rank_xp` persistence, rank-based class access, and match-scoped kill/assist/defence/Nexus/activity/result rewards with repeat and cap protection. The owner-specified ladder is documented separately from official Shotbow account XP.
- The rank milestone passes the warning-enabled clean composite build and all 730 Java tests, plus all nine Discord-bot tests. An isolated Paper 1.21.11 smoke loaded all 40 classes, reused Siege 1v1, registered `/rank` and `/rankadmin`, migrated a copy of real schema-2 player data, retained its 9,505,015 kit XP while adding 500 Rank XP, then loaded that offline Novice II profile after restart. Every boot saved and shut down cleanly through authenticated RCON with no error, severe, or exception log entries. Live multiplayer reward and presentation scenarios remain.

The authored codebase was read in full before planning. Generated Gradle output, downloaded dependencies, JavaScript dependencies, and secrets were deliberately treated as artifacts rather than authored source.

## Roadmap

Work proceeds through independently buildable checkpoints:

1. **Framework** — introduce class registration, metadata, loadouts, unlock rules, lifecycle hooks, cooldowns, configuration, and shared game facades without replacing unrelated working systems.
2. **Default class** — migrate Civilian first and validate the framework end to end.
3. **Progression classes** — implement Miner, Archer, Warrior, Healer, Handyman, and the rank-or-purchase classes Alchemist, Mercenary, and Scout.
4. **Advanced classes** — implement the remaining purchasable classes in dependency-oriented batches, one verified class at a time.
5. **Reconciliation** — complete four-team and phase-dependent interactions, run regression checks, and resolve every status/documentation discrepancy.
6. **Gameplay parity** — execute the prioritized non-class backlog in [GameplayAudit.md](GameplayAudit.md), beginning with the typed map/four-team match foundation and lifecycle correctness.

The detailed order and gates are in [ImplementationPlan.md](ImplementationPlan.md). The target design and migration boundary are in [Architecture.md](Architecture.md). [RemainingClasses.md](RemainingClasses.md) is the active backlog.

## Definition of done

A class is marked complete only when all of the following are true:

- Its official starter inventory, armor, class items, names, and soulbound behavior are represented.
- Its passives, active abilities, cooldown semantics, restrictions, death behavior, class-change behavior, disconnect behavior, and team interactions match documented official behavior.
- Phase, nexus, protected-region, invisibility, damage, potion, projectile, block, and persistence interactions relevant to the class are covered.
- Player-visible metadata, unlock requirements, icon, and description are registered without a central class switch.
- Tunable numeric values have configuration defaults traceable to the source ledger.
- Automated tests cover pure rules and cooldown/lifecycle behavior; interaction cases that require a live server have a documented manual test.
- The project compiles cleanly after the class is added, relevant tests pass, warnings introduced by the class are fixed, and the documentation status is updated in the same change.
- Any unavoidable mismatch or unresolved official detail is recorded in `KnownDifferences.md`.

## Build and verification

From the repository root:

```powershell
gradle clean build --warning-mode all
```

The implementation plan will add focused unit and integration tasks as the framework arrives. A class change is not accepted solely because it compiles; its source-derived test checklist must also pass.

## Scope boundaries

The class project depends on several game-wide features, notably official phases, four-team relationships, nexus protection, protected regions, block ownership, invisibility, and damage categories. Those systems will be extended where a class needs them, but unrelated cosmetics, Discord tooling, and other non-Minecraft side projects are outside this effort.

Large rewrites are deliberately avoided. The new framework will be introduced beside the legacy implementation and classes will move across one by one. Legacy handlers are removed only after their replacement is verified.
