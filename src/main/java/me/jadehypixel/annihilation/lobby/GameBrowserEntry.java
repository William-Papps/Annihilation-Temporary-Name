package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameVisibility;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** One immutable, validated snapshot row in the game browser. */
public record GameBrowserEntry(
        Type type,
        UUID gameId,
        String gameDisplayId,
        String mapDisplayName,
        GameCategory category,
        GameLifecycleState lifecycle,
        GameVisibility visibility,
        Optional<UUID> hostId,
        int playerCount,
        String status,
        Action action
) {
    public GameBrowserEntry {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(gameId, "gameId");
        gameDisplayId = requireText(gameDisplayId, "gameDisplayId");
        mapDisplayName = requireText(mapDisplayName, "mapDisplayName");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(lifecycle, "lifecycle");
        Objects.requireNonNull(visibility, "visibility");
        hostId = Objects.requireNonNull(hostId, "hostId");
        if (playerCount < 0) {
            throw new IllegalArgumentException("playerCount cannot be negative");
        }
        status = requireText(status, "status");
        Objects.requireNonNull(action, "action");
    }

    private static String requireText(String value, String name) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
        return checked;
    }

    public enum Type {
        REJOIN,
        PUBLIC_GAME,
        VOTING,
        HOSTED_GAME
    }

    public enum Action {
        REJOIN,
        JOIN_GAME,
        JOIN_VOTING
    }
}
