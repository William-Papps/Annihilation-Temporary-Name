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
| Phase state | `ClassFramework` owns one `GamePhaseState` | One phase timeline for the server | Each `GameInstance` owns a distinct phase state; the legacy public adapter uses the framework's state until class services become instance factories |
| Nexus state | Two plugin integer fields | Red/Blue only and globally shared | `GameNexusState` owns starting/current health per configured team |
| Teams | Main Bukkit scoreboard teams | Membership is server-global | `GameTeamState` is authoritative; Bukkit teams become presentation only |
| Kits | One established `ClassFramework` | Runtime services and active-player maps are global | Do not rewrite kits; create one framework/runtime bundle per instance in a later integration step |
| Kit unlocks and kit XP | YAML-backed maps in `AnnihilationPlugin` | Reward calls are not category-aware | All match reward entry points consult `GameRewardPolicy` |
| Rank XP | `RankMatchService` and YAML `rank_xp` | One active rank match | Public instances may run rank sessions; Hosted instances never do |
| Lobby and voting | One `lobby` world, one `voting` world, one vote map | Cannot stage multiple games | Milestones 3 and 4 introduce explicit player contexts and voting instances |
| Scoreboards | Rebuilt by `AnnihilationPlugin` | Read singleton phase/Nexus/team state | Instance presentation reads an owning instance; lobby presentation reads registry summaries |
| Maps and worlds | `MapConfigurationSettings`, `GameMapBootstrap` | One mutable active map world | Milestone 2 adds a template registry and disposable world copies |
| Inventory transitions | Direct clears and kit/lobby grants | No typed context transition | Milestones 3–5 introduce a routing service and rejoin snapshots |
| Disconnect/reconnect | Quit removes team and aborts the round | No rejoin session | Milestone 5 adds instance-owned rejoin sessions and abandonment grace |
| Persistence | `playerdata.yml`, schema 3 | No database or game-session schema | Public and Hosted statistics receive mandatory separate categories in Milestone 8 |
| Stats API and Discord | Embedded `/stats` HTTP endpoint and bot `/stats` command | Public flat totals only | Milestone 8 versions the contract and exposes Public/Hosted categories |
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
2. **World instances:** map-template registry, validated immutable templates,
   unique disposable world copies, bounded cleanup and failure rollback.
3. **Main lobby:** protected PDC navigation items, game browser, lobby
   scoreboard and configured display address.
4. **Public routing:** Phase-3 next-vote opening, late join, staging, team and
   kit selection.
5. **Rejoin:** one-use state snapshots, safe restoration and zero-player
   abandonment grace.
6. **Hosted creation:** draft wizard, limits, visibility, instance whitelist
   and host-scoped controls.
7. **Hosted rules:** per-team Nexus HP, temporary kit access, kit bans,
   captains and modifier registry.
8. **Statistics and Discord:** strictly separated Public/Hosted persistence and
   a versioned, idempotent API/bot contract.

## Milestone 1 compatibility adapter

The first milestone deliberately retains one live Public match because
disposable world cloning arrives in Milestone 2. That match is nevertheless
registered as an explicit `PUBLIC` `GameInstance`. Its phase object is the one
used by the established class framework, while its teams, Nexus health,
category, lifecycle and task ownership move into the aggregate.

This adapter is temporary and does not claim concurrent game support. A Hosted
instance cannot be exposed to players until it has its own world and class
runtime. The registry and pure isolation tests establish those invariants now
without faking concurrency in a shared mutable world.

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
