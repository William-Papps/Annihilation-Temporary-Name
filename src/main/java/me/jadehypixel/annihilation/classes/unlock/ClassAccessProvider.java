package me.jadehypixel.annihilation.classes.unlock;

import me.jadehypixel.annihilation.classes.ClassMetadata;

import java.util.Set;
import java.util.Objects;
import java.util.UUID;

@FunctionalInterface
public interface ClassAccessProvider {
    PlayerClassAccess access(UUID playerId);

    default boolean canUse(
            UUID playerId,
            ClassMetadata metadata
    ) {
        return Objects.requireNonNull(
                access(Objects.requireNonNull(playerId, "playerId")),
                "player access").canUse(
                Objects.requireNonNull(metadata, "metadata"));
    }

    static ClassAccessProvider unrestricted() {
        return playerId -> new PlayerClassAccess(0, Set.of(), Set.of(), true);
    }
}
