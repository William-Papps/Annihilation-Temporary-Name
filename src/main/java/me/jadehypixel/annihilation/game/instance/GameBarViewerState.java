package me.jadehypixel.annihilation.game.instance;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Instance-owned viewer indexes for phase, encounter, and end-of-game bars.
 *
 * <p>The Bukkit bar remains a presentation adapter; this state is the
 * authoritative boundary that prevents one match from inheriting another
 * match's viewers.</p>
 */
public final class GameBarViewerState {
    private final Map<String, Set<UUID>> viewers = new HashMap<>();

    public synchronized boolean add(String barId, UUID playerId) {
        return viewers.computeIfAbsent(requireId(barId), ignored -> new HashSet<>())
                .add(Objects.requireNonNull(playerId, "playerId"));
    }

    public synchronized boolean remove(String barId, UUID playerId) {
        Set<UUID> indexed = viewers.get(requireId(barId));
        if (indexed == null) {
            return false;
        }
        boolean removed = indexed.remove(Objects.requireNonNull(playerId, "playerId"));
        if (indexed.isEmpty()) {
            viewers.remove(barId);
        }
        return removed;
    }

    public synchronized void remove(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        viewers.values().forEach(indexed -> indexed.remove(checked));
        viewers.values().removeIf(Set::isEmpty);
    }

    public synchronized Set<UUID> viewers(String barId) {
        return Set.copyOf(viewers.getOrDefault(requireId(barId), Set.of()));
    }

    public synchronized void replace(String barId, Set<UUID> playerIds) {
        String checkedId = requireId(barId);
        Set<UUID> checkedPlayers = Set.copyOf(
                Objects.requireNonNull(playerIds, "playerIds"));
        if (checkedPlayers.isEmpty()) {
            viewers.remove(checkedId);
        } else {
            viewers.put(checkedId, new HashSet<>(checkedPlayers));
        }
    }

    public synchronized void clear(String barId) {
        viewers.remove(requireId(barId));
    }

    public synchronized void clear() {
        viewers.clear();
    }

    private static String requireId(String value) {
        String checked = Objects.requireNonNull(value, "barId").trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException("barId cannot be blank");
        }
        return checked;
    }
}
