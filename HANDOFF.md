# Shared Development Handoff

This file records stable collaboration state. Update it when ownership of a
substantial subsystem changes, before handing a branch to the other developer,
or after merging a milestone.

## Shared baseline

- Stable branch: `main`
- Collaboration baseline: the commit containing this handoff, published to
  `main`
- Paper target: 1.21.11
- Java target: 21
- Game plugin version: 0.1.0
- Discord development log: installed; GitHub repository secrets configured by
  the owner
- Local `/devlog` tools: require `DEVLOG_CHANNEL_ID` in the untracked bot
  `.env`
- Anticheat: tracked under `anticheat/`; the Grim reporting/targeted-prevention
  bridge is the deployment artifact

## Current ownership

`codex/kit-polish-consistency` owns the focused kit, item-policy, map-region,
crop-growth, cooldown-HUD, lobby listing, Hosted team UI, admin-mode, and
Discord stats follow-up. It is based on shared baseline `2ae7122`. The branch
removes `/kit`, `/kits`, `/enchants`, the bundled resource pack, and Ninja
Ascension. Its high-conflict `AnnihilationPlugin.java` edits remain narrow:
arena resource policy, crop multiplier, instance-world activity, and the
authoritative main-lobby browser projection. Review and merge this branch
before another agent changes those same areas.

Validation on 30 July 2026:

- `.\gradlew.bat build --console=plain --warning-mode=all` passes. The
  composite suite executes 1,070 tests with 11 intentional skips, and the
  tracked anticheat modules pass. `clean` was attempted but Windows correctly
  refused to delete the anticheat API JAR loaded by the owner's running Paper
  process; the server process was not stopped.
- `discord-bot`: `npm test` passes all 13 tests.
- No live multiplayer server was started. Manual checks remain for authored
  protection boundaries, waterlogged/environmental water edges, full-inventory
  item returns, movement feel, viewer equipment latency, Horse attributes,
  trap/boss interactions, and concurrent Public/Hosted isolation.
- Root `config.yml` advances to schema 12 and configuration bundle schema 9.
  The migration replaces
  Scout's obsolete combined curve keys with the separate pull and speed-clamp
  model. Default legacy values receive the new requested defaults; a custom
  horizontal multiplier is preserved as horizontal base pull. It also
  installs deterministic 3x crop growth, Archer's ten-second poison,
  removes Neptune's swimming-effect keys, and updates extracted Scout defaults.
  Already-extracted class files change only where they still
  contain the previous shipped default; explicit custom values are retained
  where the replacement mechanic has a direct equivalent.

`codex/class-portal-dwell` owns the class-portal dwell and selector-lifecycle
repair on top of `codex/restart-team-cleanup`. The established class package
and boss portal flow are unchanged. Coordinate edits to `ClassPortalService`,
the monolith's kit-GUI close boundary, or tracked WorldEdit deployment until
this branch is merged.

| Subsystem | Owner/branch | State | Safe integration point |
|---|---|---|---|
| Class-portal dwell and selector | `codex/class-portal-dwell` | Requires one uninterrupted second, exits before delayed GUI open, blocks retrigger while pending and permits retry after an unselected close | Extend `ClassPortalService`; preserve instance/team authority and one-use selection context |
| Restart team cleanup | `codex/restart-team-cleanup` | Startup/shutdown purge persistent plugin scoreboard entries; join fallback trusts only instance/rejoin authority and returns unowned players to the main lobby | Keep `GameInstanceManager` authoritative; never reconstruct match membership from Bukkit scoreboard entries |
| Live class-portal entry | `codex/class-portal-runtime-fix` | Configured cloned portals now react to entering their Nether Portal blocks even when ordinary Nether dimension travel is disabled; focused portal/environment tests pass | Extend `ClassPortalService`; do not mix in unfinished boss configuration |
| Nexus compass/WorldEdit collision | `codex/class-portal-runtime-fix` | WorldEdit's default global compass navigation wand is disabled in tracked deployment configuration; commands and explicit tool bindings remain available | Keep gameplay item identity in the plugin and third-party defaults under `server-config/WorldEdit/` |
| Combat logout NPC and restricted rejoin outcomes | `codex/combat-logout` | Implemented with one canonical rejoin snapshot, explicit exact-once body state, same-instance enemy damage, configurable expiry, enemy-Nexus gear-loss overrides, diagnostics and focused tests; live multiplayer rendering/chunk/race checks pending | Extend `combat/logout/`, `CombatTagTracker`, and `game/rejoin/`; coordinate changes to monolith leave/rejoin/death hooks |
| Repository cleanup and collaboration docs | Completed | Shared baseline | New work branches from updated `main` |
| Lobby and match directory | Unassigned | Planned | Start from the cleaned `main` baseline |
| Instance-scoped sidebar, TAB, nametags and bars | `codex/multi-game-m1` | Five-context sidebars, route/instance TAB, per-viewer instance-prefixed nametag teams and per-instance phase/boss/end viewer indexes implemented; live visual/concurrency check pending | Extend `scoreboard/` records/renderers and `presentation/playerlist/`; connect Hosted boss status only through a real per-game lifecycle |
| Multi-game instance migration and runtime launcher | `codex/multi-game-m1` | Milestones 1–8 plus playable Hosted runtime and the verified runtime/development deployment split are complete; `start.bat` remains the sole owner command and runs no builds/tests | Live fresh-restart Paper/Discord observation; extend verification/install scripts rather than adding work to runtime startup |
| Map package/import/validation | `codex/map-protection-boxes` | Isolated void/clone workshops, external publication, dynamic registry validation, WorldEdit deployment, legacy-map clone recovery, and named map-wide full-height protection footprints implemented; live map-edit/protection playtest pending | Coordinate map schema additions with lobby/match owner |
| Isolated boss arena, portals, rewards, and stash | `codex/boss-loot-items` | Boss-loot milestone complete: fixed boss identities, typed 37-item registry, one-choice Boss Buff shop, fixed Legendary pools/catalogue, and executable item abilities; live multiplayer verification pending | Extend through `BossFactory`, `BossItemRuntime`, and registry definitions; final boss AI/maps remain deliberately deferred |
| Existing class framework and kits | Protected | Established | Modify only for an explicit class task |
| Admin tool safety | `codex/map-protection-boxes` | `/adminmode` gates player-run Annihilation admin commands and common WorldEdit permissions; focused test passes, live WorldEdit wooden-axe behavior still needs confirmation | Extend `AdminModeService`; do not add duplicate gates inside each admin command executor |
| Lobby worlds and setup commands | `codex/map-protection-boxes` | Distinct owner-supplied `MainLobby`/`VotingLobby` saves are installed locally with separate saved-player spawn coordinates; Paper loaded and cleanly saved both worlds, and `/annilobby` persists later world/spawn edits with validation, rollback, backups, and hot settings refresh; live player navigation remains pending | Extend `LobbySetupCommand`/`LobbySpawnEditor`; keep runtime world folders outside git |
| Multiplayer server icon | `codex/map-protection-boxes` | Canonical 64x64 angel-and-apples PNG tracked and launcher deployment validation implemented; live multiplayer-list refresh pending | Replace only `server-config/server-icon.png`; keep the launcher dimension guard |
| Class-item cooldown presentation | `codex/class-item-cooldown-ui` | Ability-only READY state and whole-second countdown implemented across held and rejected-activation feedback; live client check pending | Merge without changing kit mechanics or item identities |
| Transporter/enchanting playtest fixes | `codex/transporter-enchanting-fixes` | Enemy right-click destruction, redundant incomplete-death cleanup, and full displayed-level enchanting charge implemented; live client check pending | Based on the cooldown-UI branch; merge after that dependency or merge this branch as the combined head |
| Scout grapple calibration | `codex/scout-grapple-physics` | Owner-calibrated configurable physics and reliable terrain-contact recognition implemented; live movement tuning pending | Based on the Transporter/enchanting branch; use this branch as the combined integration head |
| Rank progression | `codex/rank-progression` | Separate lifetime Rank XP, match reward sessions, commands, events and schema-3 persistence implemented; clean build and isolated two-boot Paper smoke pass, multiplayer reward verification pending | Based on Scout combined head; high-conflict plugin bootstrap/lifecycle hooks are narrow and documented |
| Playtest regressions and active-map setup | `codex/playtest-regressions` | Scout collision-coordinate repair plus persistent team spawn/Defender/Rift/Nexus editor passes clean build and isolated Paper validation; live grapple/map-edit playtest pending | Based on Rank Progression; use as the latest combined integration head |
| Workshop portal and boss-arena authoring | `codex/two-boss-portals` | Team class portals, the standard `central`/`secondary` 3-by-3 boss-entry rings, and map-owned boss-world anchors can be authored in workshops and retarget safely during publication; focused tests pass, live workshop/P4 verification pending | Extends the established map target provider and portal services; coordinate further map schema changes with the map owner |
| Server environment restrictions | `codex/server-environment-rules` | Nether/End, vanilla advancements, fire spread, and automatic creature spawns are disabled while authored class/boss portals and explicit boss spawns remain available; live server verification pending | Extend `WorldEnvironmentPolicy`; do not add parallel global event handlers |
| Physical Weapons/Brewing shops | `codex/playtest-regressions` | Persistent PDC signs, admin wands, exact GUI catalogs, phase gates, and atomic physical-currency transactions implemented; live sign/template and multiplayer click verification pending | Reward-provider seams isolate future Team Door, Delaying Block, and private Brewing Stand mechanics |
| Startup recovery, Hosted team authority, lobby protection, shop routing, class-menu presentation, global lobby spawns, account/voting separation, controlled kit destruction, voluntary resets, protected-block interaction, Siege map packaging, and portal starter-gear preservation | `codex/kit-polish-consistency` | Unavailable saved classes fall back to Civilian; Hosted pregame teams are host-assigned only; removed `/kit` is no longer registered; lobby/voting/staging breaks are cancelled while workshops remain editable; physical shops resolve player-owned Public or Hosted running instances; class menus render metadata descriptions in aqua and permanently unowned shop classes as persistent-ID barriers; no-slot `/setlobbyspawn` replaces all lobby spawn slots and both lobby worlds update Paper fallback spawns; purchases do not select kits, voting begins as Civilian, Farmer rewards drop physically, the approved per-item list and tagged common wooden/leather starter gear destroy on drop, `/kill` is uncounted, lobby worlds are Adventure safe zones, nexus/base regions permit normal use of existing blocks without reopening building or abilities, the tracked Siege package now matches the published two-team template coordinates, and portal kit changes preserve stronger ordinary tools/armor while still issuing ability items | Verify Host controls assign every pregame player, guests cannot self-switch, startup, lobby safety including doors, a Hosted gold purchase, locked-shop click presentation, global spawn fallback, Farmer drops, Public/Hosted Discord stats selection, destroy-on-drop items, voluntary `/kill`, protected-region chests/anvils/brewing stands, new Hosted-map team anchors, and portal changes with iron/diamond gear live |
| Grim anticheat bridge | `codex/anticheat-mvp` | Reporting and targeted Reach/FastBreak prevention implemented; live calibration pending | Source travels with the shared repository; do not deploy its legacy Paper jar |
| Legacy combat deployment | `codex/siege-combat` | Pinned OCM 2.5.1 plus Paper-1.21.11 KnockbackSync b141 implemented; isolated load and live PvP validation pending for the pair | Keep third-party JARs external and edit canonical configs under `server-config/` |

## Recently completed

- Reworked live class portals into a stable one-second interaction. A player
  must remain in the owned Nether Portal region for 20 uninterrupted ticks;
  leaving, losing eligibility, unregistration, quit or shutdown cancels the
  dwell. Completion exits the portal before opening the kit selector, pending
  selection prevents a second teleport, and closing without choosing permits
  a clean retry. Focused portal/loadout/environment tests and the clean 53-task
  composite build pass 989 plugin tests (987 passing and the two existing
  Builder skips), every tracked anticheat test, all 12 Discord tests, and
  launcher checks. The verified game JAR SHA-256 is
  `21ECC7A85A2F4ABC2E4B54525510B7C03C94E687DAFBDE603C66D5F9DE6A78A2`.
  Live Red/Blue dwell, selector stability, selection, cancel and retry remain
  required.

- Removed restart-stale team membership from join authority. Paper's persisted
  Annihilation scoreboard entries are now cleared at startup and shutdown, and
  an unowned join always enters the main lobby even if an old Red/Blue
  presentation entry survived the previous process. The cleanup is restricted
  to plugin-owned team identifiers. Focused membership tests and the clean
  53-task composite build pass 986 plugin tests (984 passing and the two
  existing Builder skips), every tracked anticheat test, and all 12 Discord
  tests. The verified game JAR SHA-256 is
  `D577537CA66B6E45EE745D81F132CBDCE274DA8171F5CCF36A9C4B48B8016F14`
  and is installed for the next clean restart. A live stop/start while
  assigned to Red or Blue remains required.

- Repaired live class-change portal activation without changing authored map
  data or boss portals. Entering a configured team Nether Portal block now
  opens the class selector through the instance/team authority directly, so
  disabled vanilla Nether travel cannot suppress the interaction. The clean
  53-task composite build passes 985 plugin tests (983 passing and the two
  existing Builder skips), every tracked anticheat test, all 12 Discord tests,
  and launcher checks. The 12,460,909-byte game JAR has SHA-256
  `C1481E39F7C99325E88A8ED87B3A3EFCD591008ABE1E834CBE94E876A26C27F2`.
  The same installation now deploys WorldEdit with its default compass
  navigation wand disabled, preventing `/adminmode` from treating class Nexus
  compasses as `/jumpto` or `/thru`. A clean Paper restart and live Red/Blue
  portal/Nexus-compass entry remain required.

- Added the combat-logout milestone without duplicating inventory authority.
  Combat-tagged running-match disconnect, kick and `/lobby` paths create one
  instance-tagged `[LOGGER]` body and retain its chunk. Valid enemy damage,
  kill, safe expiry and reconnect are exact-once state transitions. Enemy
  Nexus/base untagged leaves lose gear without an NPC; tagged bodies can drop
  gear only when killed and otherwise expire to a kit respawn. `/anni debug
  combatlogout` supplies list, inspect and confirmed no-loot removal tools.
  The clean 53-task composite build passes 984 plugin tests (982 passing and
  the two existing Builder skips), every tracked anticheat test, all 12
  Discord tests and the launcher workflow checks. The verified 12,460,719-byte
  game JAR SHA-256 is
  `66ACD19BD0BF30E2CF8C515D2EC61A704C9972913CF08D8C952A8ADFC862DC4B`.
  Process restart persistence remains deliberately unsupported; live Paper
  rendering, chunk-ticket and simultaneous-player checks remain.

- Hardened player and world boundaries across Public/Hosted games. `/lobby`
  and disconnect now retain one exact single-use rejoin snapshot while
  cleaning live class/movement/bar state; restore consumes only after success.
  Class portals register validated template coordinates against every runtime
  clone. Phase/boss/end bars, Public announcements, team relations, anticheat
  context and nametag projections are instance-scoped. `/hostgame team
  <player> <team>` now performs case-insensitive member resolution and
  host/admin-authorized authoritative assignment, and normal `/kit` is portal-
  only. Ability action bars no longer duplicate item names. Exact weather,
  thunder and time baselines restore before instance teardown. Focused and
  The warning-enabled clean composite build passes 971 plugin tests (969
  passing and the two existing Builder skips), all 62 anticheat tests, all 12
  Discord tests and the launcher checks. The 12,419,468-byte plugin JAR has
  SHA-256
  `69613EDA9109C14CCDD2047EB404C80C665E28932249F1473516084E4713DFA1`.
  Live simultaneous Public/Hosted portal, rejoin and viewer checks remain.

- Replaced build-on-start with a strict runtime/development boundary.
  `start.bat` now performs only quick installed-runtime validation, pending
  world application, duplicate-process protection, optional configured Discord
  startup and foreground Paper startup. `verify.bat` owns the clean composite
  build, Discord dependency install/tests, launcher checks, production-JAR
  validation and ignored SHA-256 manifest. `install-plugin.bat` refuses
  unverified changes, preserves timestamped rollback copies, installs stable
  game/bridge names atomically, removes duplicate versions, deploys pinned
  Grim/OCM/KnockbackSync/WorldEdit/configuration/icon/environment settings,
  registers configured Discord commands and runs validation-only startup.
  Verification passes 959 plugin tests (957 passing and the two existing
  Builder skips), all 62 anticheat tests, all 12 Discord tests and the launcher
  workflow checks. Installed artifacts exactly match the verified
  12,395,238-byte game JAR SHA-256
  `758AB08DD0051E98B43956D6167606CE17CA92BC9AAB679A967B9313C1C5CBE0`
  and 219,681-byte bridge SHA-256
  `41BA43DEC350F661D59E937045C8CDEA788BA06B4CF5ADA28CDA77D94D392345`.
  A live rerun detected the existing managed server and started no duplicate;
  a fresh Paper/Discord restart was not forced.

- Fixed the live sidebar/team exception that aborted join, Hosted modifier and
  `/lobby` handlers when Yellow/Green metadata was copied. TAB now lists only
  the same main-lobby/Public/Hosted scope, with Public voting and arena grouped
  together. `/lobby` clears match/class/combat ownership before returning to
  main lobby. Public readiness honors `start.minimum-per-team` against online
  instance assignments, so the local Red/Blue match starts at one player each.
  Hosted rule refresh publishes on the first click, and an empty unstarted
  Hosted game is destroyed after its final disconnect rather than leaving
  stale Blaze Rod controls. The warning-enabled clean composite build passes
  959 plugin tests (957 passing and the two existing Builder skips), all 62
  anticheat tests, and all 12 Discord tests. The 12,395,238-byte plugin JAR has
  SHA-256
  `758AB08DD0051E98B43956D6167606CE17CA92BC9AAB679A967B9313C1C5CBE0`.
  Live multi-client TAB/sidebar, two-player start, Hosted cleanup and repeated
  `/lobby` checks remain.

- The Annihilation sidebar now has one retained session per viewer and exact
  main-lobby, voting/team-selection, active and spectating layouts. It renders
  map, configured teams, starting/live Nexus health and phase from the owning
  `GameInstance`, formats destroyed Nexuses explicitly, and uses the permanent
  `play.anniheaven.net` footer. Public boss state is projected from the tracked
  encounter and its absolute cooldown timestamp; one shared task updates only
  viewers with a visible cooldown. Hosted boss data remains unavailable until
  its isolated world has an instance-owned lifecycle. The warning-enabled clean
  composite build passes 952 plugin tests (950 passing and the two existing
  Builder skips), all 62 anticheat tests, and all 12 Discord tests. Live client
  spacing and context transitions remain.

- Hosted games now receive unique `anni_lobby_<game>` and
  `anni_<map>_<game>` clones, plus `anni_boss_<game>` when the authored boss
  source exists. All three identities are indexed to one aggregate, and
  cancellation, completion, abandonment, admin stop and terminal cleanup use
  the same teardown path. `/lobby` fully releases membership and closes an
  unstarted Hosted lobby after its final explicit leave. The creation review
  shows only draft-editable map/visibility choices. Open Hosted GUIs rebind
  Paper inventory wrappers by stable holder and synchronize refreshed
  contents to the client. The warning-enabled clean composite build passes
  944 plugin tests (942 passing and the two existing Builder skips), all 62
  anticheat tests and all 12 Discord tests. Live two-game world/portal/UI
  verification remains.

- Hosted inventories now have event-driven, in-place live updates. Explicit
  sessions retain the viewer, GUI/scope, exact inventory, page/filter and
  revision; close/quit cleanup prevents leaks, and same-tick changes are
  coalesced by game or draft. Creation, controls, rules, whitelist/team views,
  team selector, start validation, `/games`, and the new paginated host/
  captain kit-ban selector refresh without reopening. Revision/PDC checks
  reject stale clicks. The warning-enabled clean composite build passes 941
  plugin tests (939 passing and the two existing Builder skips), all 62
  anticheat tests and all 12 Discord tests. The 12,349,822-byte plugin JAR has
  SHA-256
  `30CBAEDD47442222A236555ED485B8137D7F30605E163ABEDAC74206CEAA8BE7`.
  Live multi-client cursor/flicker, captain-ban and browser-visibility checks
  remain.

- Hosted authority now ends at match start. The host receives the same active
  route and class loadout as every participant, and the command surface hides
  all setup mutations while the game is running. Existing lifecycle checks
  continue to lock rules, visibility and cancellation; only instance
  whitelist add/remove/list remains available for running-game admission. The
  focused Hosted lifecycle tests and warning-enabled clean composite build
  pass (996 tests, 0 failures, 2 skipped). The final command-gating change also
  passed the complete suite and a warning-enabled composite build. The
  12,298,151-byte plugin JAR has
  SHA-256
  `5775D69FDE4FA05FCD9A910D941921702D1032ACCF7E9C255868EE9212CA186F`.
  A live Paper check should still verify the post-start command suggestions,
  normal class inventory and whitelist-gated late join.

- The earlier Hosted staging milestone placed host and guests at the
  configured `VotingLobby` coordinates instead of inside the disposable arena.
  The newer isolation change above now uses those coordinates inside a unique
  per-game clone. Routes, sidebars and protected controls remain instance-
  scoped; the host remains a normal participant and both host and guests
  receive working Hosted team/class selectors. The focused Hosted service tests and
  root clean build passed (995 tests, 0 failures, 2 skipped); the resulting
  plugin JAR SHA-256 is
  `B80B9BA57577BAADFF8467BC74A3F893A8213F9A9E2D431DB582D502891BF476`.
  A live Paper check should still confirm the configured VotingLobby spawn,
  item interactions and transition into the selected arena team spawn.

- Completed the Hosted Paper runtime integration after Milestone 8. Each
  Hosted game now owns its phase clock, Nexus state, modifiers, resource and
  diamond phase behavior, combat/stat attribution, respawns, scoreboard,
  boss bar, late joins, rejoins, abandonment and terminal cleanup in its own
  disposable world. Hosted completion includes players who left before the
  terminal event and never enters Public rewards or statistics. `/gamerules`
  and `/gameadmin` expose operator inspection/control, root configuration
  version 9 adds validated modifier tuning. At that milestone the one-click
  launcher clean-installed, tested, registered and started the Discord bot;
  the newer runtime/development split documented above supersedes that startup
  behavior. The warning-enabled clean composite build
  passes 932 plugin tests (930 passing and the two existing Builder skips) and
  all 62 anticheat tests; all 12 Discord tests also pass. The exact
  12,296,571-byte plugin JAR has SHA-256
  `ED760B3F52DA62F3E27B2C95A2552F7545F8EB520667CF700154AA60741410C4`.
  Live multi-client Paper concurrency, late-join, rejoin, modifier, victory
  and world-cleanup scenarios remain.

- Added Milestone 8 category-separated statistics. Public and Hosted writes
  derive their mandatory category from the owning game, player aggregates and
  completed session rows persist independently, duplicate completion by game
  UUID is rejected, and legacy flat totals migrate only into Public under
  player-data schema 4. `/stats`, HTTP stats schema 2 and Discord now query
  Public/Hosted explicitly and reject stale/cross-category payloads. Session
  output includes safe match/rule/player metadata and structurally excludes
  instance whitelist contents. The warning-enabled clean composite build
  passes 917 plugin tests across 283 suites (915 passing and the two existing
  Builder skips), all 62 anticheat tests and all 12 Discord tests. The
  resulting 12,249,279-byte plugin JAR has SHA-256
  `4550BC40F0643C73892FBD5F271766C0C816070D446E6310FEC2D02731CB96C5`.
  At that milestone Hosted totals remained empty pending runtime extraction;
  the later integration above now populates them. Live end-to-end restart
  migration, authenticated API and Discord slash-command checks remain.

- Added Milestone 7 Hosted rules. Nexus HP uses configured bounds, all-kit
  access remains temporary, global host/captain bans override access, captain
  selections are unique and confirmation-gated, and teams/captains/modifiers/
  late joining have host-scoped GUI and command adapters. The two requested
  modifier definitions and idempotent bleed scheduler are unit tested. Start
  validates the isolated instance and calls a typed runtime gateway. At that
  milestone the Paper gateway intentionally reported unavailable; the later
  integration above supplies the isolated runtime without leaking into Public
  state. The warning-enabled clean composite build passes 911 plugin tests
  across 280 suites (909 passing and the two existing Builder skips), every
  tracked anticheat task, and all nine Discord tests. The resulting
  12,218,407-byte plugin JAR has SHA-256
  `9A45854CCFBDD04985C18969BE0D0C3892CAEB4B3AE6CB102DFC6E72C36A3FFF`.
  Live Hosted rule-GUI, multi-player captain, and staging cleanup checks remain.
- Added Milestone 6 Hosted creation and pregame lifecycle. The protected Blaze
  Rod opens a revision-checked map/visibility/review wizard; only final
  confirmation clones and registers an isolated disposable world. Public and
  UUID-whitelisted browser access, bypass permission, protected staging,
  instance sidebar/items, whitelist commands, host-only visibility and
  confirmed cancellation, creation limits/cooldown, draft expiry and
  five-minute reconnect cleanup are implemented. Milestone 7 rule/start
  controls remain locked because concurrent class/runtime ownership is not yet
  safe. The warning-enabled clean 53-task composite build passes all 904
  plugin tests (902 passing and the two existing Builder skips) plus every
  tracked anticheat test; all nine Discord tests also pass. Live Paper
  clone/browser/reconnect/cancellation checks remain.
- Added Milestone 5 reconnect and low-population behavior. A running disconnect
  reserves the exact team/class and cloned player state, exposes an owner-only
  Rejoin Game browser row, consumes restoration once without starter-item
  duplication, and falls back to team spawn when the saved stand is unsafe.
  One-player matches continue; zero active players start a configurable
  30-second instance-scoped deadline and a successful rejoin cancels it.
  Process restart persistence and combat-logout NPCs remain explicit future
  work. The warning-enabled clean composite build passes 891 plugin tests with
  the two existing Builder skips and all 62 anticheat tests; all nine Discord
  tests also pass. Live Paper disconnect/rejoin and abandonment timing remain
  to be checked.
- Added Milestone 4 Public routing: Phase 3 opens exactly one next-game voting
  session; running games accept phase-aware staged team/class selection; one
  completed admission grants a loadout and joins the Public rank session.
  Five-second spawn protection ends on attack or leaving the own-base region.
  Team selection never redirects players: either team may lead by two and
  further selections wait in that chosen team's FIFO queue. The configuration
  migrator updates existing `teams.yml` and `lobby.yml` installations. The
  warning-enabled clean composite build passes 881 plugin tests with two
  existing Builder skips and all 62 anticheat tests; all nine Discord tests
  also pass.
- Added the immutable map-template registry, unique per-match archive clones,
  server-thread load/unload ownership, runtime map/portal retargeting,
  unload-before-delete cleanup and transactional instance registration.
  Focused tests cover two-world isolation, selective cleanup, validation and
  registration rollback, unload refusal, thread enforcement and immutable
  metadata retargeting. The 53-task clean composite build passes all 850 plugin
  tests (848 passing and two intentional Builder skips), every tracked
  anticheat test, and all nine Discord tests. Live Paper clone/start/end
  verification remains.
- Added the explicit Public/Hosted game-instance domain, unique instance/world/
  player registry, isolated phase/team/Nexus/kit/modifier/task state, central
  reward policy, and the existing Public-match compatibility adapter. The
  warning-enabled 53-task clean composite build passes all 839 plugin tests
  (837 passing and two intentional Builder skips).
- Added one typed environment policy for disabled Nether/End dimensions,
  vanilla advancements, fire spread, and natural hostile/passive spawning.
  Portal exceptions are location-specific, explicit creature sources remain
  available, and the launcher applies the matching Paper startup settings.
- Made `/portalwand class <team>` and `/bosswand portal <id>` workshop-aware.
  Class wands store one bounded connected Nether Portal, boss wands detect the
  center from any block in a valid 3-by-3 interior, and publication retargets
  those draft-world references to the installed playable world without
  changing the isolated boss dimension.
- Replaced Firwen/Snowy/Wither with exactly The Wither, Celariel, and Firwen;
  added exact placeholder factories and a current-location admin force-spawn
  path that retains match and one-active-boss guarantees.
- Added the typed 16-item Boss Shop and 21-item Legendary registry, unique
  atomic Boss Buff tokens, fixed active pools, inactive Tarus/Easter Bunny
  catalogue entries, secure `/bossloot`, factory-backed admin giving, and
  separated executable item handlers.
- The warning-free clean composite build passes 817 plugin tests (815
  passing, two intentional Builder skips) and every tracked anticheat test.
  The resulting 11,896,954-byte JAR has SHA-256
  `F97D4292EBEC055E8E5C58E806A9BB980E59718228B12692BBFFABA56303A322`.
  Discord was unchanged in this milestone and its tests were not rerun.
- Added class portals, exact-restoring boss portals, map-owned boss-world
  anchors, the Firwen/Snowy/Wither single-encounter director, deterministic
  damage rewards, the atomic team claim star, and generic restart-safe
  `/stash`.
- Operators must create or install the boss world as `annihilation_boss` (or
  change `gameplay.yml`), configure the four required boss-world anchors plus
  optional spectator spawn, configure both enabled `central` and `secondary`
  frame rings, and configure each team class portal. Missing configuration
  deliberately leaves boss state at `CONFIGURATION_BLOCKED`.
- Legendary pools are fixed to The Wither (five), Celariel (five), and Firwen
  (four). The catalogue also registers six inactive Tarus items and
  Detonator's Mark without making either legacy source spawnable.
- The warning-enabled clean composite build produced the plugin JAR; 793 of
  795 plugin tests pass with two intentional Builder skips, and all 62
  anticheat tests pass. Live Nether warm-up, End-portal rendering, Wither
  combat, simultaneous team claims, and supplied-world coordinates remain
  manual checks.
- The next safe boss implementation point is custom AI, second phases, final
  arena maps, and queue behavior behind `BossFactory`; loot no longer depends
  on a mutable provider repository. Official Nexus healing and level-30 XP
  still conflict with the owner-directed no-vanilla-drop staging rule and must
  not be guessed.
- Added `/shopwand <weapons|brewing>`, persistent waxed PDC sign identities,
  holder-secured fixed-layout GUIs, exact Gold/Diamond storage transactions,
  Phase-4 Blaze Powder, Phase-5 Netherite Sword, and localized placeholder
  reward providers for Team Door and Delaying Block.
- Added an independent lifetime Rank XP ledger, 22-rank registry, match-scoped
  anti-farm/contribution/cap accounting, `/rank`, `/rankadmin`, promotion
  events/presentation, and backward-compatible zero-default persistence without
  changing kit XP or Minecraft experience.
- Repaired registered-map workshop cloning when an older on-disk map lacks
  newer merged Defender/Rift anchors. Drafts now decode completely before
  registration and failed creation removes partial metadata/world state.
- Extended each team map definition to four numbered spawn points. Existing
  single-spawn maps remain compatible, administrators author slots in game,
  and match start/respawn choose independently and uniformly from the
  configured points.
- Corrected a live startup failure after an operator-published replacement
  reused the `siege-1v1` ID. Missing alternative spawns now merge with an empty
  schema list instead of the original map's coordinates, so startup validation
  cannot generate distant chunks and disable the lobby/game plugin.
- Replaced Scout's prototype curve with a configurable owner-calibrated
  displacement/lift/momentum/clamp profile, trusted server-confirmed terrain
  contact, and a stationary-solid fallback for valid `REEL_IN` variants.
- Made enemy right-clicks destroy Transporter connections even through denied
  protected-block interactions, backed incomplete-death cleanup with the class
  lifecycle, and corrected full-cost enchanting to use the pre-enchant level.
- Restricted held-item READY/cooldown output to explicitly marked ability
  controllers, excluded passive gear and common utility items, and changed the
  progressive and rejected-activation countdowns to one shared whole-second
  ceiling rule.
- Replaced the bundled Coastal selection with the owner-supplied Siege 1v1
  arena, including verified spawn/Nexus/center anchors, bounded two-region
  packaging, map-generic bootstrap validation, boss-pad configuration, and
  backed-up live configuration migration.
- Added checksum-pinned OldCombatMechanics 2.5.1 deployment and the supplied
  pre-1.9 combat configuration to the one-click launcher without committing a
  third-party JAR.
- Added checksum-pinned KnockbackSync 1.3.6-dev-b141 deployment and a matching
  schema-7 ping-compensation configuration after upstream published an
  explicit Paper 1.21.11 build. OCM retains the base legacy vector and
  KnockbackSync owns latency-aware vertical correction.
- Replaced the inactive custom anticheat deployment with a GrimAC 2.3.73 bridge
  that observes only movement simulation, reach, and fast-break signals.
- Added global flag cancellation, no-setback/no-packet-modification permissions,
  bounded evidence storage, staff alerts, an authenticated Discord feed, and
  player-specific Annihilation trusted-action suppression.
- Reduced Discord anticheat noise: real detections now begin at MEDIUM,
  movement additionally requires decaying evidence score 16, and compact embeds
  explain who did what and where in plain language.
- Grouped sustained findings in staff/Discord notifications while retaining
  every raw evidence record, and enabled Grim's compensated Reach/FastBreak
  packet cancellation without enabling commands, kicks, bans, or setbacks.
- Updated the local launcher to checksum-pin Grim, deploy only the bridge, and
  remove the obsolete standalone PacketEvents jar.
- Consolidated the anticheat source, tests, documentation, Gradle wrapper, and
  one-click launcher into this shared repository.
- Fixed the first consolidated deployment regression: legacy SHADOW config is
  backed up and migrated, and the game now remains enabled when the optional
  anticheat bridge is unavailable.
- Initialized and published the repository.
- Created `main` and the isolated `codex/gameplay-systems` working branch.
- Excluded private bot state, dependencies, generated output, and unrelated
  local projects.
- Added automatic plain-language GitHub commit announcements to Discord.
- Added administrator-only `/devlog status`, `/devlog test`, and
  `/devlog announce`.
- Registered the Discord guild commands and validated the development-log
  workflow.
- Removed the unrelated local web project and all disposable build, dependency,
  and IDE caches from the shared workspace.
- Upgraded the Discord dependency lock to patched `discord.js` 14.27.0,
  `@discordjs/rest` 2.6.3, and `undici` 6.27.0.

## Baseline validation

On 24 July 2026:

- `.\gradlew.bat clean build --console=plain --warning-mode=all` succeeded from a
  cleaned plugin workspace.
- `npm ci` and all nine Discord notification tests succeeded after the
  plain-language anticheat feed update; dependency audit reported zero
  vulnerabilities.
- The targeted-prevention update passed all 18 bridge tests across 10 suites
  and the complete 53-task clean Gradle build.
- An isolated Paper 1.21.11 server loaded GrimAC 2.3.73, the bridge, and the
  game plugin together, reported the three-check allowlist and detection-only
  safety state, and shut down cleanly with exit code 0.
- The exact live legacy anticheat config was reproduced in isolation; migration,
  bridge startup, game startup, and clean shutdown all passed. A separate
  no-anticheat startup also passed without API class-loading errors.
- The Siege/legacy-combat milestone passed the complete 53-task clean Gradle
  build (690 passing tests, two intentional skips), all nine Discord tests, and
  an isolated Paper 1.21.11 boot. Siege installed and validated, all 40 class
  entries initialized, OldCombatMechanics 2.5.1 loaded without rewriting its
  schema-73 configuration, and the server stopped cleanly.
- On 25 July 2026, the combined OCM/KnockbackSync deployment passed another
  complete 53-task clean Gradle build and isolated Paper 1.21.11 boot.
  KnockbackSync 1.3.6-dev-b141 and OCM 2.5.1 each loaded their relocated
  PacketEvents 2.13.0 runtime, Siege and all 40 classes initialized, neither
  configuration was rewritten or backed up, no error/exception was logged,
  and every world saved during clean shutdown.
- `npm audit --audit-level=low` reported zero vulnerabilities after the
  dependency refresh.
- Local Markdown links and the tracked-file credential scan passed.
- Only the intentionally ignored `discord-bot/.env` and anticheat feed cursor
  remained as local runtime state after final cleanup.
- On 25 July 2026, the playtest-regression branch passed all 734 plugin tests
  (732 passing, two intentional skips), all tracked anticheat tests, and all
  nine Discord tests. The exact 11,527,271-byte plugin JAR with SHA-256
  `52159EF3D3CED9BB9AEDFFB2644039CC8DC1D175473CF88AFAA1150D2D0785EF`
  migrated stale per-class Scout physics to root schema 5/bundle schema 3,
  loaded all 40 classes on isolated Paper 1.21.11 with no failure log entries,
  and shut down through authenticated RCON with all dimensions saved.
- The follow-up directional Scout calibration passes 737 plugin tests (735
  passing, two intentional skips), all tracked anticheat tests, and all nine
  Discord tests. The exact 11,527,631-byte JAR with SHA-256
  `E44F09D0C633B6E5858CF3CB5675476337C8FA4D3F4B4B13B3FBD89C1FDFFD32`
  migrated root configuration from schema 5 to 6, loaded all 40 classes without
  failure log entries, verified the new physics values, and shut down through
  authenticated RCON with all dimensions saved.
- The Scout surface/momentum correction passes 744 plugin tests across 225
  suites (742 passing, two intentional skips), all tracked anticheat tests, and
  the already-run nine Discord tests. The exact 11,530,833-byte JAR with SHA-256
  `FAB83EE6EC3F2045A5BC7B094243E0ACE90B7D962A21E51763A941765912981D`
  loaded all 40 classes on isolated Paper 1.21.11 without failure log entries
  and shut down through authenticated RCON with all dimensions saved.
- The live Scout regression was traced to Paper block-local collision boxes
  being compared with world hook coordinates. The platform adapter now
  translates them, with a non-zero-coordinate regression test.
- `/annimap` and its team shorthand aliases now persist active-map spawn,
  Defender Warp, Rift enemy-land, and wand-selected Nexus anchors into the
  canonical map YAML. Writes are atomic, retain ten timestamped backups, roll
  back on bundle validation failure, and refresh the current typed map settings.
- The warning-enabled clean composite build passes 751 plugin tests across 229
  suites (749 passing, two intentional Builder skips), all tracked anticheat
  modules, and nine Discord tests. The exact 11,553,620-byte JAR with SHA-256
  `41AFB20E5C89F5F8ADC37023A4956A3FD434ABC97017EA5131B7630B4DC12C56`
  loaded all 40 classes on isolated Paper 1.21.11, exposed `/annimap` and every
  alias through Paper help, and shut down through authenticated RCON without
  error, severe, or exception log entries. The smoke instance's Stats API bind
  warning was expected because the live developer server already owned its
  configured port.
- On 27 July 2026, the map-workshop milestone passed the complete 53-task
  warning-enabled build: 755 plugin tests across 231 suites (753 passing and
  the two intentional Builder skips), every tracked anticheat module, and all
  nine Discord tests. The final exact 11,611,507-byte game JAR with SHA-256
  `6FA59B18875CD121BECA48AC6DCD37D3B2801C69D85C3A99207480F582F8D436`
  adds focused administrator-state restoration coverage and a separate atomic
  publication/rollback owner. Its direct
  pre-restoration build loaded beside official WorldEdit 7.3.19 on isolated
  Paper 1.21.11, initialized all 40 classes, reached ready, and shut down
  through authenticated RCON without error or severe log entries. An initial
  smoke correctly rejected
  WorldEdit 7.4.4 because it targets Java 25; the deployed/launcher pin is the
  final Java-21-compatible 7.3.x release explicitly listing Minecraft 1.21.11.
- The legacy-map clone, four-spawn, and same-ID publication corrections pass
  their focused map,
  editor, configuration, and workshop regressions plus the complete 53-task
  warning-enabled build. The root plugin suite has 759 tests across 231 suites
  (757 passing and two intentional Builder skips); every tracked anticheat
  test also passes. The resulting 11,618,002-byte JAR
  has SHA-256
  `32A92E2DD7DBA74AF506865DF9B1B8DE2B94B78F528B25BE8C09194F7B2D6B5B`.
  The existing live `siege-source` draft metadata was repaired in place;
  successful player teleport and the full WorldEdit copy/paste flow still need
  live confirmation.
- On 28 July 2026, the physical sign-shop milestone passed its focused catalog,
  transaction, GUI, PDC, sign, phase, and interaction tests plus the complete
  53-task warning-enabled composite build. The root plugin suite has 780 tests
  across 238 suites (778 passing and the two intentional Builder skips), and
  every tracked anticheat module passes. The resulting 11,650,806-byte JAR has
  SHA-256
  `A8E2456514A824D412DA2402E2352358B8A2287214BCA7D3BF417CA85138F61E`.
  A live Paper pass still needs to confirm sign waxing, restart/chunk
  persistence, template publication, GUI presentation, and rapid
  multi-player purchases.

## Next agreed objective

The next multi-game checkpoint is live concurrent Paper verification and
hardening: run one Public and at least two Hosted matches at once, verify
different pregame/arena/boss world names, exercise `/lobby`, live settings,
late join/rejoin/abandonment/Nexus victory, cloned class portals, bar/nametag
viewer removal, and disposable-world environment cleanup. The per-game boss clone exists when its authored source is installed;
connecting Hosted boss encounters/portals to that clone and a verified
four-team map remain future gameplay work.

## Active branch ownership

- `codex/multi-game-m1` is currently owned through the completed Hosted
  runtime integration, instance-isolation hardening, root configuration
  version 10 and one-click launcher
  update. The next integration point is live concurrent-match verification
  followed by review/merge.
- The class implementations remain out of scope. Integration is limited to
  resolving kit availability through the owning `GameInstance`.

## Known collaboration constraints

- `AnnihilationPlugin.java` is large and conflict-prone.
- The root Gradle build validates the game plugin and every tracked anticheat
  module.
- The game and bridge produce separate local JARs. GrimAC is downloaded
  separately from its official release and must not be committed.
- Discord bot changes require a separate Node deployment/restart; GitHub commit
  announcements do not.
- Canonical third-party plugin configuration is tracked under `server-config/`;
  generated plugin state and player data remain untracked.
- Existing class behavior should remain untouched during the non-class
  infrastructure milestone.

## Handoff checklist

Before another developer or agent continues a branch:

- [ ] Branch is pushed and tracking its remote.
- [ ] Working tree is clean.
- [ ] Commit body explains the outcome in plain language.
- [ ] Relevant automated tests pass.
- [ ] Full Gradle build status is recorded.
- [ ] Discord tests are recorded when applicable.
- [ ] Documentation matches behavior.
- [ ] Configuration or data migration is described.
- [ ] Remaining manual tests and known differences are listed.
- [ ] High-conflict files are called out.
