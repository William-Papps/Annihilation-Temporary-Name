package me.jadehypixel.annihilation.game.routing;

import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.team.TeamId;

import java.time.Instant;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Owns the one next-Public voting session that may coexist with a match. */
public final class PublicVotingService {
    private final Supplier<UUID> idFactory;
    private Session current;

    public PublicVotingService() {
        this(UUID::randomUUID);
    }

    PublicVotingService(Supplier<UUID> idFactory) {
        this.idFactory = Objects.requireNonNull(idFactory, "idFactory");
    }

    public synchronized boolean openAtPhaseThree(
            GameInstance source,
            GamePhase phase
    ) {
        GameInstance checked = Objects.requireNonNull(source, "source");
        GamePhase checkedPhase = Objects.requireNonNull(phase, "phase");
        if (current != null
                || checked.category() != GameCategory.PUBLIC
                || checked.lifecycle() != GameLifecycleState.RUNNING
                || checkedPhase.number() < GamePhase.PHASE_3.number()
                || !checked.consumeNextVotingUnlock()) {
            return false;
        }
        current = new Session(
                Objects.requireNonNull(idFactory.get(), "votingId"),
                checked.id(),
                checked.mapTemplateId(),
                Instant.now());
        return true;
    }

    public synchronized Optional<Snapshot> current() {
        return current == null ? Optional.empty()
                : Optional.of(current.snapshot());
    }

    public synchronized boolean matches(UUID votingId) {
        return current != null && current.id.equals(
                Objects.requireNonNull(votingId, "votingId"));
    }

    public synchronized boolean join(UUID votingId, UUID playerId) {
        if (!matches(votingId)) {
            return false;
        }
        current.participants.add(Objects.requireNonNull(
                playerId, "playerId"));
        current.classes.putIfAbsent(
                playerId, OfficialClassIds.CIVILIAN);
        return true;
    }

    public synchronized boolean contains(UUID playerId) {
        return current != null && current.participants.contains(
                Objects.requireNonNull(playerId, "playerId"));
    }

    public synchronized boolean selectTeam(UUID playerId, TeamId team) {
        if (!contains(playerId)) {
            return false;
        }
        current.teams.put(
                Objects.requireNonNull(playerId, "playerId"),
                Objects.requireNonNull(team, "team"));
        return true;
    }

    public synchronized boolean vote(UUID playerId, String mapTemplateId) {
        if (!contains(playerId)) {
            return false;
        }
        String checkedMap = Objects.requireNonNull(
                mapTemplateId, "mapTemplateId").trim();
        if (checkedMap.isEmpty()) {
            throw new IllegalArgumentException("mapTemplateId cannot be blank");
        }
        current.votes.put(playerId, checkedMap);
        return true;
    }

    public synchronized boolean selectClass(
            UUID playerId,
            ClassId classId
    ) {
        if (!contains(playerId)) {
            return false;
        }
        current.classes.put(
                Objects.requireNonNull(playerId, "playerId"),
                Objects.requireNonNull(classId, "classId"));
        return true;
    }

    public synchronized int voteCount(String mapTemplateId) {
        if (current == null) {
            return 0;
        }
        return (int) current.votes.values().stream()
                .filter(Objects.requireNonNull(mapTemplateId, "mapTemplateId")::equals)
                .count();
    }

    public synchronized Map<TeamId, Integer> teamSizes() {
        EnumMap<TeamId, Integer> sizes = new EnumMap<>(TeamId.class);
        for (TeamId team : TeamId.values()) {
            sizes.put(team, 0);
        }
        if (current != null) {
            current.teams.values().forEach(team ->
                    sizes.merge(team, 1, Integer::sum));
        }
        return Map.copyOf(sizes);
    }

    public synchronized Optional<TeamId> selectedTeam(UUID playerId) {
        return current == null ? Optional.empty()
                : Optional.ofNullable(current.teams.get(
                        Objects.requireNonNull(playerId, "playerId")));
    }

    public synchronized boolean leave(UUID playerId) {
        if (current == null) {
            return false;
        }
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        current.teams.remove(checkedPlayer);
        current.votes.remove(checkedPlayer);
        current.classes.remove(checkedPlayer);
        return current.participants.remove(checkedPlayer);
    }

    public synchronized Optional<Snapshot> takeForPromotion(
            UUID sourceGameId
    ) {
        if (current == null || !current.sourceGameId.equals(
                Objects.requireNonNull(sourceGameId, "sourceGameId"))) {
            return Optional.empty();
        }
        Snapshot snapshot = current.snapshot();
        current = null;
        return Optional.of(snapshot);
    }

    public synchronized void clear() {
        current = null;
    }

    public record Snapshot(
            UUID id,
            UUID sourceGameId,
            String mapTemplateId,
            Instant openedAt,
            Set<UUID> participants,
            Map<UUID, TeamId> teams,
            Map<UUID, ClassId> classes,
            Map<UUID, String> votes
    ) {
        public Snapshot {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(sourceGameId, "sourceGameId");
            mapTemplateId = Objects.requireNonNull(
                    mapTemplateId, "mapTemplateId");
            Objects.requireNonNull(openedAt, "openedAt");
            participants = Set.copyOf(Objects.requireNonNull(
                    participants, "participants"));
            teams = Map.copyOf(Objects.requireNonNull(teams, "teams"));
            classes = Map.copyOf(Objects.requireNonNull(classes, "classes"));
            votes = Map.copyOf(Objects.requireNonNull(votes, "votes"));
        }
    }

    private static final class Session {
        private final UUID id;
        private final UUID sourceGameId;
        private final String mapTemplateId;
        private final Instant openedAt;
        private final Set<UUID> participants = new LinkedHashSet<>();
        private final Map<UUID, TeamId> teams = new LinkedHashMap<>();
        private final Map<UUID, ClassId> classes = new LinkedHashMap<>();
        private final Map<UUID, String> votes = new LinkedHashMap<>();

        private Session(
                UUID id,
                UUID sourceGameId,
                String mapTemplateId,
                Instant openedAt
        ) {
            this.id = id;
            this.sourceGameId = sourceGameId;
            this.mapTemplateId = mapTemplateId;
            this.openedAt = openedAt;
        }

        private Snapshot snapshot() {
            return new Snapshot(
                    id,
                    sourceGameId,
                    mapTemplateId,
                    openedAt,
                participants,
                teams,
                classes,
                votes);
        }
    }
}
