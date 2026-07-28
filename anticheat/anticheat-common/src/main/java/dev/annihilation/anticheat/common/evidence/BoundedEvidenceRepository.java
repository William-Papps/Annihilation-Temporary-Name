package dev.annihilation.anticheat.common.evidence;

import dev.annihilation.anticheat.api.PlayerKey;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class BoundedEvidenceRepository {
    private final int perPlayerCapacity;
    private final Map<PlayerKey, ArrayDeque<ShadowEvidence>> byPlayer = new HashMap<>();
    private final Map<EvidenceId, ShadowEvidence> byId = new HashMap<>();

    public BoundedEvidenceRepository(int perPlayerCapacity) {
        if (perPlayerCapacity < 1 || perPlayerCapacity > 10_000) {
            throw new IllegalArgumentException("perPlayerCapacity must be in [1, 10000]");
        }
        this.perPlayerCapacity = perPlayerCapacity;
    }

    public synchronized void add(ShadowEvidence evidence) {
        Objects.requireNonNull(evidence, "evidence");
        ArrayDeque<ShadowEvidence> playerEvidence = byPlayer.computeIfAbsent(
                evidence.finding().player(), ignored -> new ArrayDeque<>());
        if (playerEvidence.size() == perPlayerCapacity) {
            ShadowEvidence removed = playerEvidence.removeFirst();
            byId.remove(removed.id());
        }
        playerEvidence.addLast(evidence);
        byId.put(evidence.id(), evidence);
    }

    public synchronized Optional<ShadowEvidence> find(EvidenceId id) {
        return Optional.ofNullable(byId.get(Objects.requireNonNull(id, "id")));
    }

    public synchronized List<ShadowEvidence> recent(PlayerKey player, int maximum) {
        if (maximum < 1 || maximum > perPlayerCapacity) {
            throw new IllegalArgumentException("invalid maximum");
        }
        ArrayDeque<ShadowEvidence> evidence = byPlayer.get(Objects.requireNonNull(player, "player"));
        if (evidence == null) {
            return List.of();
        }
        List<ShadowEvidence> copy = new ArrayList<>(evidence);
        int from = Math.max(0, copy.size() - maximum);
        java.util.Collections.reverse(copy);
        return List.copyOf(copy.subList(0, copy.size() - from));
    }

    public synchronized int size() {
        return byId.size();
    }

    public synchronized List<ShadowEvidence> recentByName(String playerName, int maximum) {
        Objects.requireNonNull(playerName, "playerName");
        if (maximum < 1 || maximum > perPlayerCapacity) {
            throw new IllegalArgumentException("invalid maximum");
        }
        return byPlayer.values().stream().flatMap(java.util.Collection::stream)
                .filter(evidence -> evidence.context().playerName().equalsIgnoreCase(playerName))
                .sorted(java.util.Comparator.comparing((ShadowEvidence evidence) -> evidence.finding().timestamp()).reversed())
                .limit(maximum).toList();
    }
}
