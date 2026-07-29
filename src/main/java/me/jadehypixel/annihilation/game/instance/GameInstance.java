package me.jadehypixel.annihilation.game.instance;

import me.jadehypixel.annihilation.game.GamePhaseState;
import me.jadehypixel.annihilation.game.hosted.KitBanMode;
import me.jadehypixel.annihilation.game.rejoin.GameRejoinState;
import me.jadehypixel.annihilation.team.TeamId;

import java.time.Instant;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Aggregate root for all mutable state owned by one match.
 *
 * <p>The contained services are created per instance and are never reused by
 * another instance.</p>
 */
public final class GameInstance implements AutoCloseable {
    private static final Map<GameLifecycleState, Set<GameLifecycleState>> TRANSITIONS = Map.of(
            GameLifecycleState.PREPARING, EnumSet.of(
                    GameLifecycleState.LOBBY,
                    GameLifecycleState.ENDING,
                    GameLifecycleState.FAILED),
            GameLifecycleState.LOBBY, EnumSet.of(
                    GameLifecycleState.COUNTDOWN,
                    GameLifecycleState.RUNNING,
                    GameLifecycleState.ENDING,
                    GameLifecycleState.FAILED),
            GameLifecycleState.COUNTDOWN, EnumSet.of(
                    GameLifecycleState.LOBBY,
                    GameLifecycleState.RUNNING,
                    GameLifecycleState.ENDING,
                    GameLifecycleState.FAILED),
            GameLifecycleState.RUNNING, EnumSet.of(
                    GameLifecycleState.ENDING,
                    GameLifecycleState.ABANDONED,
                    GameLifecycleState.FAILED),
            GameLifecycleState.ENDING, EnumSet.of(
                    GameLifecycleState.ENDED,
                    GameLifecycleState.ABANDONED,
                    GameLifecycleState.FAILED),
            GameLifecycleState.ENDED, Set.of(),
            GameLifecycleState.ABANDONED, Set.of(),
            GameLifecycleState.FAILED, Set.of());

    private final UUID id;
    private final String displayId;
    private final GameCategory category;
    private final GameRewardPolicy rewardPolicy;
    private final String mapTemplateId;
    private final String worldId;
    private final String stagingWorldId;
    private final String bossWorldId;
    private final UUID hostId;
    private final GamePhaseState phases;
    private final GameTeamState teams;
    private final GameNexusState nexuses;
    private final GameKitRules kitRules;
    private final GameKitBanState kitBans;
    private final GameModifierSet modifiers;
    private final GameTaskScope tasks;
    private final GameRejoinState rejoins;
    private final GameBarViewerState barViewers;
    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Map<UUID, TeamId> participantTeamHistory =
            new java.util.LinkedHashMap<>();
    private final Set<UUID> spectators = new LinkedHashSet<>();
    private final Set<UUID> whitelist = new LinkedHashSet<>();
    private final Instant createdAt;
    private GameLifecycleState lifecycle;
    private GameVisibility visibility;
    private Instant startedAt;
    private Instant endedAt;
    private boolean nextVotingUnlockConsumed;
    private boolean allowLateJoining;
    private long uiRevision = 1L;

    private GameInstance(Builder builder) {
        id = Objects.requireNonNull(builder.id, "id");
        displayId = requireId(builder.displayId, "displayId");
        category = Objects.requireNonNull(builder.category, "category");
        rewardPolicy = GameRewardPolicy.forCategory(category);
        mapTemplateId = requireId(builder.mapTemplateId, "mapTemplateId");
        worldId = requireId(builder.worldId, "worldId");
        stagingWorldId = builder.stagingWorldId == null
                ? null
                : requireId(builder.stagingWorldId, "stagingWorldId");
        bossWorldId = builder.bossWorldId == null
                ? null
                : requireId(builder.bossWorldId, "bossWorldId");
        if (worldId.equals(stagingWorldId)) {
            throw new IllegalArgumentException(
                    "Arena and staging worlds must be different");
        }
        if (bossWorldId != null
                && (worldId.equals(bossWorldId)
                || Objects.equals(stagingWorldId, bossWorldId))) {
            throw new IllegalArgumentException(
                    "Arena, staging and boss worlds must be different");
        }
        hostId = builder.hostId;
        visibility = Objects.requireNonNull(builder.visibility, "visibility");
        phases = Objects.requireNonNull(builder.phases, "phases");
        createdAt = Objects.requireNonNull(builder.createdAt, "createdAt");
        lifecycle = Objects.requireNonNull(builder.lifecycle, "lifecycle");
        teams = new GameTeamState(builder.configuredTeams);
        nexuses = new GameNexusState(builder.configuredTeams, builder.startingNexusHealth);
        kitRules = new GameKitRules(builder.allKitsUnlocked, builder.bannedKits);
        kitBans = new GameKitBanState(
                builder.kitBanMode, builder.bansPerTeam);
        modifiers = new GameModifierSet(builder.modifierIds);
        allowLateJoining = builder.allowLateJoining;
        tasks = new GameTaskScope();
        rejoins = new GameRejoinState(id);
        barViewers = new GameBarViewerState();

        if (category == GameCategory.PUBLIC) {
            if (hostId != null) {
                throw new IllegalArgumentException("Public games cannot have a host");
            }
            if (visibility != GameVisibility.PUBLIC) {
                throw new IllegalArgumentException("Public games must be publicly visible");
            }
        } else if (hostId == null) {
            throw new IllegalArgumentException("Hosted games require a host UUID");
        }
    }

    public static Builder builder(GameCategory category) {
        return new Builder(category);
    }

    public UUID id() {
        return id;
    }

    public String displayId() {
        return displayId;
    }

    public GameCategory category() {
        return category;
    }

    public GameRewardPolicy rewardPolicy() {
        return rewardPolicy;
    }

    public String mapTemplateId() {
        return mapTemplateId;
    }

    public String worldId() {
        return worldId;
    }

    public Optional<String> stagingWorldId() {
        return Optional.ofNullable(stagingWorldId);
    }

    public Optional<String> bossWorldId() {
        return Optional.ofNullable(bossWorldId);
    }

    public Optional<UUID> hostId() {
        return Optional.ofNullable(hostId);
    }

    public synchronized GameLifecycleState lifecycle() {
        return lifecycle;
    }

    public synchronized GameVisibility visibility() {
        return visibility;
    }

    public synchronized void setVisibility(GameVisibility visibility) {
        if (category != GameCategory.HOSTED) {
            throw new IllegalStateException("Only Hosted games can change visibility");
        }
        requireMutableLobby();
        this.visibility = Objects.requireNonNull(visibility, "visibility");
        markUiChanged();
    }

    public GamePhaseState phases() {
        return phases;
    }

    public GameTeamState teams() {
        return teams;
    }

    public GameNexusState nexuses() {
        return nexuses;
    }

    public GameKitRules kitRules() {
        return kitRules;
    }

    public GameKitBanState kitBans() {
        return kitBans;
    }

    public GameModifierSet modifiers() {
        return modifiers;
    }

    public synchronized boolean allowLateJoining() {
        return allowLateJoining;
    }

    public synchronized void setAllowLateJoining(boolean allowLateJoining) {
        requireHosted();
        requireMutableLobby();
        this.allowLateJoining = allowLateJoining;
        markUiChanged();
    }

    public synchronized void requireMutableSettings() {
        requireMutableLobby();
    }

    public GameTaskScope tasks() {
        return tasks;
    }

    public GameRejoinState rejoins() {
        return rejoins;
    }

    public GameBarViewerState barViewers() {
        return barViewers;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public synchronized Optional<Instant> startedAt() {
        return Optional.ofNullable(startedAt);
    }

    public synchronized Optional<Instant> endedAt() {
        return Optional.ofNullable(endedAt);
    }

    public synchronized void transitionTo(GameLifecycleState next, Instant now) {
        GameLifecycleState checkedNext = Objects.requireNonNull(next, "next");
        Instant checkedNow = Objects.requireNonNull(now, "now");
        if (checkedNext == lifecycle) {
            return;
        }
        if (!TRANSITIONS.get(lifecycle).contains(checkedNext)) {
            throw new IllegalStateException(
                    "Invalid game lifecycle transition " + lifecycle + " -> " + checkedNext);
        }
        lifecycle = checkedNext;
        if (checkedNext == GameLifecycleState.RUNNING && startedAt == null) {
            startedAt = checkedNow;
        }
        if (checkedNext.terminal()) {
            endedAt = checkedNow;
            rejoins.clear();
            barViewers.clear();
            tasks.close();
        }
        markUiChanged();
    }

    synchronized void addParticipant(UUID playerId) {
        requireNotTerminal();
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        spectators.remove(checked);
        if (participants.add(checked)) {
            markUiChanged();
        }
    }

    synchronized void recordParticipantTeam(
            UUID playerId,
            TeamId team
    ) {
        participantTeamHistory.put(
                Objects.requireNonNull(playerId, "playerId"),
                Objects.requireNonNull(team, "team"));
    }

    synchronized void addSpectator(UUID playerId) {
        requireNotTerminal();
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        boolean changed = participants.remove(checked);
        teams.remove(checked);
        changed |= spectators.add(checked);
        if (changed) {
            markUiChanged();
        }
    }

    synchronized void removePlayer(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        boolean changed = participants.remove(checked);
        changed |= spectators.remove(checked);
        teams.remove(checked);
        kitRules.clearSelection(checked);
        if (changed) {
            markUiChanged();
        }
    }

    public synchronized Set<UUID> participants() {
        return Set.copyOf(participants);
    }

    public synchronized Map<UUID, TeamId> participantTeamHistory() {
        return Map.copyOf(participantTeamHistory);
    }

    public synchronized Set<UUID> spectators() {
        return Set.copyOf(spectators);
    }

    public synchronized void allow(UUID playerId) {
        requireHosted();
        if (whitelist.add(Objects.requireNonNull(
                playerId, "playerId"))) {
            markUiChanged();
        }
    }

    public synchronized void disallow(UUID playerId) {
        requireHosted();
        if (whitelist.remove(Objects.requireNonNull(
                playerId, "playerId"))) {
            markUiChanged();
        }
    }

    public synchronized Set<UUID> whitelist() {
        return Set.copyOf(whitelist);
    }

    public synchronized boolean canView(UUID playerId, boolean bypass) {
        Objects.requireNonNull(playerId, "playerId");
        return visibility == GameVisibility.PUBLIC
                || bypass
                || Objects.equals(hostId, playerId)
                || whitelist.contains(playerId);
    }

    public synchronized boolean consumeNextVotingUnlock() {
        if (category != GameCategory.PUBLIC) {
            throw new IllegalStateException("Hosted games cannot unlock Public voting");
        }
        if (nextVotingUnlockConsumed) {
            return false;
        }
        nextVotingUnlockConsumed = true;
        return true;
    }

    public synchronized boolean nextVotingUnlockConsumed() {
        return nextVotingUnlockConsumed;
    }

    public synchronized long uiRevision() {
        return uiRevision;
    }

    public synchronized long markUiChanged() {
        if (uiRevision == Long.MAX_VALUE) {
            throw new IllegalStateException(
                    "Hosted UI revision overflow");
        }
        return ++uiRevision;
    }

    @Override
    public void close() {
        try {
            tasks.close();
        } finally {
            synchronized (this) {
                participants.clear();
                participantTeamHistory.clear();
                spectators.clear();
                whitelist.clear();
                teams.clear();
                rejoins.clear();
                barViewers.clear();
            }
        }
    }

    private void requireHosted() {
        if (category != GameCategory.HOSTED) {
            throw new IllegalStateException("This operation requires a Hosted game");
        }
    }

    private void requireMutableLobby() {
        if (lifecycle != GameLifecycleState.PREPARING
                && lifecycle != GameLifecycleState.LOBBY) {
            throw new IllegalStateException(
                    "Game settings are locked in lifecycle " + lifecycle);
        }
    }

    private void requireNotTerminal() {
        if (lifecycle.terminal()) {
            throw new IllegalStateException("Cannot add players to a terminal game");
        }
    }

    private static String requireId(String value, String name) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty() || !checked.matches("[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException(
                    name + " must use letters, digits, '.', '_' or '-'");
        }
        return checked;
    }

    public static final class Builder {
        private final GameCategory category;
        private UUID id = UUID.randomUUID();
        private String displayId;
        private String mapTemplateId;
        private String worldId;
        private String stagingWorldId;
        private String bossWorldId;
        private UUID hostId;
        private GameVisibility visibility = GameVisibility.PUBLIC;
        private GamePhaseState phases = new GamePhaseState();
        private Set<TeamId> configuredTeams = EnumSet.of(TeamId.RED, TeamId.BLUE);
        private int startingNexusHealth = 75;
        private boolean allKitsUnlocked;
        private Set<me.jadehypixel.annihilation.classes.ClassId> bannedKits = Set.of();
        private Set<String> modifierIds = Set.of();
        private KitBanMode kitBanMode = KitBanMode.NONE;
        private int bansPerTeam = 1;
        private boolean allowLateJoining = true;
        private Instant createdAt = Instant.now();
        private GameLifecycleState lifecycle = GameLifecycleState.PREPARING;

        private Builder(GameCategory category) {
            this.category = Objects.requireNonNull(category, "category");
        }

        public Builder id(UUID id) {
            this.id = Objects.requireNonNull(id, "id");
            return this;
        }

        public Builder displayId(String displayId) {
            this.displayId = displayId;
            return this;
        }

        public Builder mapTemplateId(String mapTemplateId) {
            this.mapTemplateId = mapTemplateId;
            return this;
        }

        public Builder worldId(String worldId) {
            this.worldId = worldId;
            return this;
        }

        public Builder stagingWorldId(String stagingWorldId) {
            this.stagingWorldId = stagingWorldId;
            return this;
        }

        public Builder bossWorldId(String bossWorldId) {
            this.bossWorldId = bossWorldId;
            return this;
        }

        public Builder hostId(UUID hostId) {
            this.hostId = hostId;
            return this;
        }

        public Builder visibility(GameVisibility visibility) {
            this.visibility = Objects.requireNonNull(visibility, "visibility");
            return this;
        }

        public Builder phases(GamePhaseState phases) {
            this.phases = Objects.requireNonNull(phases, "phases");
            return this;
        }

        public Builder configuredTeams(Set<TeamId> configuredTeams) {
            this.configuredTeams = Set.copyOf(Objects.requireNonNull(
                    configuredTeams, "configuredTeams"));
            return this;
        }

        public Builder startingNexusHealth(int startingNexusHealth) {
            this.startingNexusHealth = startingNexusHealth;
            return this;
        }

        public Builder allKitsUnlocked(boolean allKitsUnlocked) {
            this.allKitsUnlocked = allKitsUnlocked;
            return this;
        }

        public Builder bannedKits(
                Set<me.jadehypixel.annihilation.classes.ClassId> bannedKits) {
            this.bannedKits = Set.copyOf(Objects.requireNonNull(
                    bannedKits, "bannedKits"));
            return this;
        }

        public Builder modifierIds(Set<String> modifierIds) {
            this.modifierIds = Set.copyOf(Objects.requireNonNull(
                    modifierIds, "modifierIds"));
            return this;
        }

        public Builder kitBanMode(KitBanMode kitBanMode) {
            this.kitBanMode = Objects.requireNonNull(
                    kitBanMode, "kitBanMode");
            return this;
        }

        public Builder bansPerTeam(int bansPerTeam) {
            this.bansPerTeam = bansPerTeam;
            return this;
        }

        public Builder allowLateJoining(boolean allowLateJoining) {
            this.allowLateJoining = allowLateJoining;
            return this;
        }

        public Builder createdAt(Instant createdAt) {
            this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
            return this;
        }

        public Builder lifecycle(GameLifecycleState lifecycle) {
            this.lifecycle = Objects.requireNonNull(lifecycle, "lifecycle");
            return this;
        }

        public GameInstance build() {
            return new GameInstance(this);
        }
    }
}
