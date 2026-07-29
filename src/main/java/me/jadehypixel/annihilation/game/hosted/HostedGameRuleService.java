package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameKitBanState;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.modifier.GameModifierDefinition;
import me.jadehypixel.annihilation.game.modifier.GameModifierId;
import me.jadehypixel.annihilation.game.modifier.GameModifierRegistry;
import me.jadehypixel.annihilation.map.MapTemplate;
import me.jadehypixel.annihilation.map.MapTemplateRegistry;
import me.jadehypixel.annihilation.team.TeamId;

import java.time.Clock;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Host/captain authority boundary for mutable Hosted pregame rules.
 *
 * <p>Every operation resolves the owning instance. No setting is global and
 * all mutations lock once the game leaves its lobby lifecycle.</p>
 */
public final class HostedGameRuleService {
    private static final int MAXIMUM_TEAM_SIZE_DIFFERENCE = 2;
    private final GameInstanceManager games;
    private final MapTemplateRegistry maps;
    private final Supplier<HostedGameSettings> settings;
    private final GameModifierRegistry modifiers;
    private final Predicate<ClassId> registeredKit;
    private final BiPredicate<UUID, ClassId> normalKitAccess;
    private final Predicate<GameInstance> worldReady;
    private final RuntimeGateway runtime;
    private final Clock clock;

    public HostedGameRuleService(
            GameInstanceManager games,
            MapTemplateRegistry maps,
            Supplier<HostedGameSettings> settings,
            GameModifierRegistry modifiers,
            Predicate<ClassId> registeredKit,
            BiPredicate<UUID, ClassId> normalKitAccess,
            Predicate<GameInstance> worldReady,
            RuntimeGateway runtime,
            Clock clock
    ) {
        this.games = Objects.requireNonNull(games, "games");
        this.maps = Objects.requireNonNull(maps, "maps");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.modifiers = Objects.requireNonNull(modifiers, "modifiers");
        this.registeredKit = Objects.requireNonNull(
                registeredKit, "registeredKit");
        this.normalKitAccess = Objects.requireNonNull(
                normalKitAccess, "normalKitAccess");
        this.worldReady = Objects.requireNonNull(worldReady, "worldReady");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public ChangeResult setNexusHealth(
            UUID hostId,
            UUID gameId,
            int health
    ) {
        GameInstance game = editable(hostId, gameId);
        if (game == null) {
            return failure(hostId, gameId);
        }
        int checked = settings.get().requireNexusHealth(health);
        if (game.nexuses().snapshot().values().stream().allMatch(
                nexus -> nexus.startingHealth() == checked)) {
            return ChangeResult.NO_CHANGE;
        }
        game.nexuses().resetStartingHealth(checked);
        game.markUiChanged();
        return ChangeResult.UPDATED;
    }

    public ChangeResult setAllKitsUnlocked(
            UUID hostId,
            UUID gameId,
            boolean unlocked
    ) {
        GameInstance game = editable(hostId, gameId);
        if (game == null) {
            return failure(hostId, gameId);
        }
        if (game.kitRules().allKitsUnlocked() == unlocked) {
            return ChangeResult.NO_CHANGE;
        }
        game.kitRules().setAllKitsUnlocked(unlocked);
        game.markUiChanged();
        return ChangeResult.UPDATED;
    }

    public ChangeResult setBanMode(
            UUID hostId,
            UUID gameId,
            KitBanMode mode
    ) {
        GameInstance game = editable(hostId, gameId);
        if (game == null) {
            return failure(hostId, gameId);
        }
        KitBanMode checked = Objects.requireNonNull(mode, "mode");
        if (game.kitBans().mode() == checked) {
            return ChangeResult.NO_CHANGE;
        }
        game.kitBans().setMode(checked);
        game.kitRules().replaceBannedKits(Set.of());
        game.markUiChanged();
        return ChangeResult.UPDATED;
    }

    public ChangeResult setBansPerTeam(
            UUID hostId,
            UUID gameId,
            int count
    ) {
        GameInstance game = editable(hostId, gameId);
        if (game == null) {
            return failure(hostId, gameId);
        }
        int checked = settings.get().requireBansPerTeam(count);
        if (game.kitBans().bansPerTeam() == checked) {
            return ChangeResult.NO_CHANGE;
        }
        game.kitBans().setBansPerTeam(checked);
        game.kitRules().replaceBannedKits(Set.of());
        game.markUiChanged();
        return ChangeResult.UPDATED;
    }

    public ChangeResult setCaptainConfirmationRequired(
            UUID hostId,
            UUID gameId,
            boolean required
    ) {
        GameInstance game = editable(hostId, gameId);
        if (game == null) {
            return failure(hostId, gameId);
        }
        if (game.kitBans().captainConfirmationRequired() == required) {
            return ChangeResult.NO_CHANGE;
        }
        game.kitBans().setCaptainConfirmationRequired(required);
        game.markUiChanged();
        return ChangeResult.UPDATED;
    }

    public ChangeResult setAllowLateJoining(
            UUID hostId,
            UUID gameId,
            boolean allowed
    ) {
        GameInstance game = editable(hostId, gameId);
        if (game == null) {
            return failure(hostId, gameId);
        }
        if (game.allowLateJoining() == allowed) {
            return ChangeResult.NO_CHANGE;
        }
        game.setAllowLateJoining(allowed);
        return ChangeResult.UPDATED;
    }

    public ChangeResult toggleHostBan(
            UUID hostId,
            UUID gameId,
            ClassId classId
    ) {
        GameInstance game = editable(hostId, gameId);
        if (game == null) {
            return failure(hostId, gameId);
        }
        ClassId checked = requireRegistered(classId);
        if (game.kitBans().mode() != KitBanMode.HOST_SELECTED) {
            return ChangeResult.WRONG_MODE;
        }
        if (game.kitRules().unban(checked)) {
            game.markUiChanged();
            return ChangeResult.REMOVED;
        }
        game.kitRules().ban(checked);
        game.markUiChanged();
        return ChangeResult.ADDED;
    }

    public ChangeResult setModifier(
            UUID hostId,
            UUID gameId,
            GameModifierId modifierId,
            boolean enabled
    ) {
        GameInstance game = editable(hostId, gameId);
        if (game == null) {
            return failure(hostId, gameId);
        }
        GameModifierDefinition definition = modifiers.require(modifierId);
        if (!definition.categories().contains(GameCategory.HOSTED)) {
            return ChangeResult.NOT_APPLICABLE;
        }
        boolean changed = enabled
                ? game.modifiers().enable(modifierId.value())
                : game.modifiers().disable(modifierId.value());
        if (changed) {
            game.markUiChanged();
        }
        return changed ? ChangeResult.UPDATED : ChangeResult.NO_CHANGE;
    }

    public ChangeResult assignTeam(
            UUID hostId,
            UUID gameId,
            UUID playerId,
            TeamId team
    ) {
        return assignTeam(hostId, gameId, playerId, team, false);
    }

    public ChangeResult assignTeam(
            UUID operatorId,
            UUID gameId,
            UUID playerId,
            TeamId team,
            boolean administrative
    ) {
        GameInstance game = administrative
                ? mutableHosted(gameId)
                : editable(operatorId, gameId);
        if (game == null) {
            return administrative
                    ? lockedOrUnavailable(gameId)
                    : failure(operatorId, gameId);
        }
        return assignParticipantTeam(game, playerId, team);
    }

    public ChangeResult selectTeam(
            UUID playerId,
            UUID gameId,
            TeamId team
    ) {
        GameInstance game = mutableHosted(gameId);
        if (game == null) {
            return ChangeResult.GAME_UNAVAILABLE;
        }
        return assignParticipantTeam(game, playerId, team);
    }

    private ChangeResult assignParticipantTeam(
            GameInstance game,
            UUID playerId,
            TeamId team
    ) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        if (!game.participants().contains(checkedPlayer)) {
            return ChangeResult.NOT_PARTICIPANT;
        }
        TeamId checkedTeam = Objects.requireNonNull(team, "team");
        if (!game.teams().configuredTeams().contains(checkedTeam)) {
            return ChangeResult.INVALID_TEAM;
        }
        if (game.teams().teamOf(checkedPlayer)
                .filter(checkedTeam::equals).isPresent()) {
            return ChangeResult.NO_CHANGE;
        }
        Map<TeamId, Integer> sizes =
                new java.util.EnumMap<>(game.teams().teamSizes());
        game.teams().teamOf(checkedPlayer).ifPresent(previous ->
                sizes.computeIfPresent(previous, (ignored, size) ->
                        Math.max(0, size - 1)));
        sizes.merge(checkedTeam, 1, Integer::sum);
        int smallest = sizes.values().stream()
                .mapToInt(Integer::intValue)
                .min()
                .orElse(0);
        if (sizes.getOrDefault(checkedTeam, 0)
                > smallest + MAXIMUM_TEAM_SIZE_DIFFERENCE) {
            return ChangeResult.TEAM_FULL;
        }
        games.assignParticipant(
                game.id(), checkedPlayer, checkedTeam);
        return ChangeResult.UPDATED;
    }

    private ChangeResult lockedOrUnavailable(UUID gameId) {
        return games.find(Objects.requireNonNull(gameId, "gameId"))
                .filter(game -> game.category() == GameCategory.HOSTED)
                .map(game -> ChangeResult.SETTINGS_LOCKED)
                .orElse(ChangeResult.GAME_UNAVAILABLE);
    }

    public ChangeResult assignCaptain(
            UUID hostId,
            UUID gameId,
            TeamId team,
            UUID playerId
    ) {
        GameInstance game = editable(hostId, gameId);
        if (game == null) {
            return failure(hostId, gameId);
        }
        TeamId checkedTeam = Objects.requireNonNull(team, "team");
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        if (game.teams().teamOf(checkedPlayer)
                .filter(checkedTeam::equals).isEmpty()) {
            return ChangeResult.INVALID_CAPTAIN;
        }
        Optional<TeamId> existing =
                game.kitBans().captainTeam(checkedPlayer);
        if (existing.isPresent() && existing.orElseThrow() != checkedTeam) {
            return ChangeResult.INVALID_CAPTAIN;
        }
        game.kitBans().assignCaptain(checkedTeam, checkedPlayer);
        syncCaptainBans(game);
        game.markUiChanged();
        return ChangeResult.UPDATED;
    }

    public ChangeResult toggleCaptainBan(
            UUID captainId,
            UUID gameId,
            ClassId classId
    ) {
        GameInstance game = mutableHosted(gameId);
        if (game == null) {
            return ChangeResult.GAME_UNAVAILABLE;
        }
        Optional<TeamId> team =
                game.kitBans().captainTeam(captainId);
        if (game.kitBans().mode() != KitBanMode.TEAM_CAPTAINS
                || team.isEmpty()) {
            return ChangeResult.NOT_CAPTAIN;
        }
        GameKitBanState.ToggleResult toggled =
                game.kitBans().toggleCaptainBan(
                        team.orElseThrow(),
                        requireRegistered(classId));
        if (toggled == GameKitBanState.ToggleResult.ADDED
                || toggled == GameKitBanState.ToggleResult.REMOVED) {
            syncCaptainBans(game);
            game.markUiChanged();
        }
        return switch (toggled) {
            case ADDED -> ChangeResult.ADDED;
            case REMOVED -> ChangeResult.REMOVED;
            case DUPLICATE -> ChangeResult.DUPLICATE_BAN;
            case LIMIT_REACHED -> ChangeResult.BAN_LIMIT;
            case NO_CAPTAIN -> ChangeResult.NOT_CAPTAIN;
            case CONFIRMED -> ChangeResult.ALREADY_CONFIRMED;
        };
    }

    public ChangeResult confirmCaptainBans(
            UUID captainId,
            UUID gameId
    ) {
        GameInstance game = mutableHosted(gameId);
        if (game == null) {
            return ChangeResult.GAME_UNAVAILABLE;
        }
        Optional<TeamId> team =
                game.kitBans().captainTeam(captainId);
        if (game.kitBans().mode() != KitBanMode.TEAM_CAPTAINS
                || team.isEmpty()) {
            return ChangeResult.NOT_CAPTAIN;
        }
        return switch (game.kitBans().confirm(team.orElseThrow())) {
            case CONFIRMED -> {
                game.markUiChanged();
                yield ChangeResult.CONFIRMED;
            }
            case INCOMPLETE -> ChangeResult.INCOMPLETE_BANS;
            case NO_CAPTAIN -> ChangeResult.NOT_CAPTAIN;
        };
    }

    public ChangeResult selectKit(
            UUID playerId,
            UUID gameId,
            ClassId classId
    ) {
        GameInstance game = mutableHosted(gameId);
        if (game == null) {
            return ChangeResult.GAME_UNAVAILABLE;
        }
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        if (!game.participants().contains(checkedPlayer)) {
            return ChangeResult.NOT_PARTICIPANT;
        }
        ClassId checkedClass = requireRegistered(classId);
        boolean selected = game.kitRules().select(
                checkedPlayer,
                checkedClass,
                normalKitAccess.test(checkedPlayer, checkedClass));
        if (selected) {
            game.markUiChanged();
        }
        return selected
                ? ChangeResult.UPDATED : ChangeResult.KIT_UNAVAILABLE;
    }

    public ChangeResult selectLateJoinKit(
            UUID playerId,
            UUID gameId,
            ClassId classId
    ) {
        GameInstance game = games.find(
                Objects.requireNonNull(gameId, "gameId"))
                .filter(candidate -> candidate.category()
                        == GameCategory.HOSTED)
                .filter(candidate -> candidate.lifecycle()
                        == GameLifecycleState.RUNNING)
                .orElse(null);
        if (game == null) {
            return ChangeResult.GAME_UNAVAILABLE;
        }
        UUID checkedPlayer = Objects.requireNonNull(
                playerId, "playerId");
        if (!game.allowLateJoining()
                || !game.participants().contains(checkedPlayer)
                || game.teams().teamOf(checkedPlayer).isEmpty()) {
            return ChangeResult.NOT_PARTICIPANT;
        }
        ClassId checkedClass = requireRegistered(classId);
        boolean selected = game.kitRules().select(
                checkedPlayer,
                checkedClass,
                normalKitAccess.test(checkedPlayer, checkedClass));
        if (selected) {
            game.markUiChanged();
        }
        return selected
                ? ChangeResult.UPDATED : ChangeResult.KIT_UNAVAILABLE;
    }

    public StartValidation validateStart(
            UUID hostId,
            UUID gameId,
            boolean overrideMinimumPlayers
    ) {
        GameInstance game = editable(hostId, gameId);
        if (game == null) {
            return new StartValidation(
                    EnumSet.of(StartIssue.NOT_EDITABLE));
        }
        EnumSet<StartIssue> issues =
                EnumSet.noneOf(StartIssue.class);
        MapTemplate map = maps.find(game.mapTemplateId()).orElse(null);
        if (map == null || !map.enabled()) {
            issues.add(StartIssue.MAP_UNAVAILABLE);
        }
        if (!worldReady.test(game)) {
            issues.add(StartIssue.WORLD_UNAVAILABLE);
        }
        if (map == null
                || !map.definition().teams().keySet()
                .containsAll(game.teams().configuredTeams())) {
            issues.add(StartIssue.INVALID_NEXUS_CONFIGURATION);
        }
        if (!overrideMinimumPlayers
                && game.teams().configuredTeams().stream().anyMatch(team ->
                game.teams().teamSizes().getOrDefault(team, 0) < 1)) {
            issues.add(StartIssue.MINIMUM_PLAYERS);
        }
        if (!game.kitBans().ready(
                game.teams().configuredTeams())) {
            issues.add(StartIssue.CAPTAIN_BANS);
        }
        if (!game.kitRules().selectionsValid(normalKitAccess)) {
            issues.add(StartIssue.INVALID_KIT_SELECTION);
        }
        HostedGameSettings configured = settings.get();
        if (game.nexuses().snapshot().values().stream().anyMatch(nexus ->
                nexus.startingHealth() < configured.minimumNexusHealth()
                        || nexus.startingHealth()
                        > configured.maximumNexusHealth())) {
            issues.add(StartIssue.INVALID_NEXUS_HEALTH);
        }
        return new StartValidation(issues);
    }

    public StartResult start(
            UUID hostId,
            UUID gameId,
            boolean overrideMinimumPlayers
    ) {
        StartValidation validation = validateStart(
                hostId, gameId, overrideMinimumPlayers);
        if (!validation.ready()) {
            return new StartResult(
                    StartStatus.INVALID, validation);
        }
        GameInstance game = games.find(gameId).orElseThrow();
        RuntimeResult result = runtime.start(game);
        if (result == RuntimeResult.UNAVAILABLE) {
            return new StartResult(
                    StartStatus.RUNTIME_UNAVAILABLE, validation);
        }
        if (result == RuntimeResult.FAILED) {
            return new StartResult(StartStatus.FAILED, validation);
        }
        game.transitionTo(GameLifecycleState.RUNNING, clock.instant());
        return new StartResult(StartStatus.STARTED, validation);
    }

    private GameInstance editable(UUID hostId, UUID gameId) {
        GameInstance game = mutableHosted(gameId);
        return game != null
                && game.hostId().filter(
                Objects.requireNonNull(hostId, "hostId")::equals).isPresent()
                ? game
                : null;
    }

    private GameInstance mutableHosted(UUID gameId) {
        GameInstance game = games.find(
                Objects.requireNonNull(gameId, "gameId")).orElse(null);
        return game != null
                && game.category() == GameCategory.HOSTED
                && (game.lifecycle() == GameLifecycleState.PREPARING
                || game.lifecycle() == GameLifecycleState.LOBBY)
                ? game
                : null;
    }

    private ChangeResult failure(UUID hostId, UUID gameId) {
        Optional<GameInstance> game = games.find(gameId);
        if (game.isEmpty()
                || game.orElseThrow().category() != GameCategory.HOSTED) {
            return ChangeResult.GAME_UNAVAILABLE;
        }
        if (game.orElseThrow().hostId()
                .filter(hostId::equals).isEmpty()) {
            return ChangeResult.NOT_HOST;
        }
        return ChangeResult.SETTINGS_LOCKED;
    }

    private ClassId requireRegistered(ClassId classId) {
        ClassId checked = Objects.requireNonNull(classId, "classId");
        if (!registeredKit.test(checked)) {
            throw new IllegalArgumentException(
                    "Kit is not registered and enabled: " + checked);
        }
        return checked;
    }

    private static void syncCaptainBans(GameInstance game) {
        game.kitRules().replaceBannedKits(
                game.kitBans().captainSelections());
    }

    public enum ChangeResult {
        UPDATED,
        NO_CHANGE,
        ADDED,
        REMOVED,
        CONFIRMED,
        GAME_UNAVAILABLE,
        NOT_HOST,
        SETTINGS_LOCKED,
        WRONG_MODE,
        NOT_APPLICABLE,
        NOT_PARTICIPANT,
        INVALID_TEAM,
        TEAM_FULL,
        INVALID_CAPTAIN,
        NOT_CAPTAIN,
        DUPLICATE_BAN,
        BAN_LIMIT,
        ALREADY_CONFIRMED,
        INCOMPLETE_BANS,
        KIT_UNAVAILABLE
    }

    public enum StartIssue {
        NOT_EDITABLE,
        MAP_UNAVAILABLE,
        WORLD_UNAVAILABLE,
        INVALID_NEXUS_CONFIGURATION,
        MINIMUM_PLAYERS,
        CAPTAIN_BANS,
        INVALID_KIT_SELECTION,
        INVALID_NEXUS_HEALTH
    }

    public enum StartStatus {
        STARTED,
        INVALID,
        RUNTIME_UNAVAILABLE,
        FAILED
    }

    public record StartValidation(Set<StartIssue> issues) {
        public StartValidation {
            issues = Set.copyOf(Objects.requireNonNull(issues, "issues"));
        }

        public boolean ready() {
            return issues.isEmpty();
        }
    }

    public record StartResult(
            StartStatus status,
            StartValidation validation
    ) {
        public StartResult {
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(validation, "validation");
        }
    }

    public enum RuntimeResult {
        STARTED,
        UNAVAILABLE,
        FAILED
    }

    @FunctionalInterface
    public interface RuntimeGateway {
        RuntimeResult start(GameInstance game);
    }
}
