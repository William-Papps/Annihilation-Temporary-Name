package me.jadehypixel.annihilation.game.routing;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Immutable current route for one connected player. */
public record PlayerRoute(
        PlayerContext context,
        Optional<UUID> targetId
) {
    public PlayerRoute {
        Objects.requireNonNull(context, "context");
        targetId = Objects.requireNonNull(targetId, "targetId");
        boolean requiresTarget = context != PlayerContext.MAIN_LOBBY;
        if (requiresTarget != targetId.isPresent()) {
            throw new IllegalArgumentException(
                    context + (requiresTarget
                            ? " requires a target UUID"
                            : " cannot have a target UUID"));
        }
    }

    public static PlayerRoute mainLobby() {
        return new PlayerRoute(PlayerContext.MAIN_LOBBY, Optional.empty());
    }

    public static PlayerRoute targeted(
            PlayerContext context,
            UUID targetId
    ) {
        return new PlayerRoute(
                context, Optional.of(Objects.requireNonNull(targetId, "targetId")));
    }
}
