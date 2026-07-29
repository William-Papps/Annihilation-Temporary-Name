package me.jadehypixel.annihilation.lobby.hostedui;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Authoritative state object represented by one Hosted GUI session. */
public record HostedGuiScope(Kind kind, Optional<UUID> id) {
    public HostedGuiScope {
        Objects.requireNonNull(kind, "kind");
        id = Objects.requireNonNull(id, "id");
        if (kind == Kind.BROWSER && id.isPresent()) {
            throw new IllegalArgumentException(
                    "Browser scope cannot have an ID");
        }
        if (kind != Kind.BROWSER && id.isEmpty()) {
            throw new IllegalArgumentException(
                    kind + " scope requires an ID");
        }
    }

    public static HostedGuiScope browser() {
        return new HostedGuiScope(Kind.BROWSER, Optional.empty());
    }

    public static HostedGuiScope draft(UUID draftId) {
        return new HostedGuiScope(
                Kind.DRAFT,
                Optional.of(Objects.requireNonNull(draftId, "draftId")));
    }

    public static HostedGuiScope game(UUID gameId) {
        return new HostedGuiScope(
                Kind.GAME,
                Optional.of(Objects.requireNonNull(gameId, "gameId")));
    }

    public enum Kind {
        BROWSER,
        DRAFT,
        GAME
    }
}
