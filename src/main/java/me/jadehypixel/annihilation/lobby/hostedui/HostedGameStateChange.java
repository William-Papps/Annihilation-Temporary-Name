package me.jadehypixel.annihilation.lobby.hostedui;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** One revisioned, UI-relevant Hosted state mutation. */
public record HostedGameStateChange(
        HostedGuiScope scope,
        HostedGameStateChangeType type,
        long revision,
        Optional<UUID> affectedPlayer,
        Optional<String> affectedValue
) {
    public HostedGameStateChange {
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(type, "type");
        if (revision < 0L) {
            throw new IllegalArgumentException(
                    "revision cannot be negative");
        }
        affectedPlayer = Objects.requireNonNull(
                affectedPlayer, "affectedPlayer");
        affectedValue = Objects.requireNonNull(
                affectedValue, "affectedValue");
    }

    public static HostedGameStateChange browser(
            HostedGameStateChangeType type
    ) {
        return new HostedGameStateChange(
                HostedGuiScope.browser(),
                type,
                0L,
                Optional.empty(),
                Optional.empty());
    }

    public static HostedGameStateChange draft(
            UUID draftId,
            HostedGameStateChangeType type,
            long revision
    ) {
        return new HostedGameStateChange(
                HostedGuiScope.draft(draftId),
                type,
                revision,
                Optional.empty(),
                Optional.empty());
    }

    public static HostedGameStateChange game(
            UUID gameId,
            HostedGameStateChangeType type,
            long revision
    ) {
        return new HostedGameStateChange(
                HostedGuiScope.game(gameId),
                type,
                revision,
                Optional.empty(),
                Optional.empty());
    }
}
