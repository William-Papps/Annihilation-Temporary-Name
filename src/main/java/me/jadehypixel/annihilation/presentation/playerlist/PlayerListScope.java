package me.jadehypixel.annihilation.presentation.playerlist;

import java.util.Objects;
import java.util.UUID;

/** Visibility group used for one viewer's client-side TAB list. */
public record PlayerListScope(Kind kind, String identity) {
    public PlayerListScope {
        kind = Objects.requireNonNull(kind, "kind");
        identity = Objects.requireNonNull(identity, "identity");
    }

    public static PlayerListScope mainLobby() {
        return new PlayerListScope(Kind.MAIN_LOBBY, "main");
    }

    public static PlayerListScope publicGame() {
        return new PlayerListScope(Kind.PUBLIC_GAME, "public");
    }

    public static PlayerListScope hostedGame(UUID gameId) {
        return new PlayerListScope(
                Kind.HOSTED_GAME,
                Objects.requireNonNull(gameId, "gameId").toString());
    }

    public static PlayerListScope otherWorld(UUID worldId) {
        return new PlayerListScope(
                Kind.OTHER_WORLD,
                Objects.requireNonNull(worldId, "worldId").toString());
    }

    public enum Kind {
        MAIN_LOBBY,
        PUBLIC_GAME,
        HOSTED_GAME,
        OTHER_WORLD
    }
}
