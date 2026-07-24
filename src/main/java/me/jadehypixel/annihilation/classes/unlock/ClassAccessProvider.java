package me.jadehypixel.annihilation.classes.unlock;

import java.util.Set;
import java.util.UUID;

@FunctionalInterface
public interface ClassAccessProvider {
    PlayerClassAccess access(UUID playerId);

    static ClassAccessProvider unrestricted() {
        return playerId -> new PlayerClassAccess(0, Set.of(), Set.of(), true);
    }
}
