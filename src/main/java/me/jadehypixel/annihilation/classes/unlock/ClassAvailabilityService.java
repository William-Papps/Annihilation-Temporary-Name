package me.jadehypixel.annihilation.classes.unlock;

import me.jadehypixel.annihilation.classes.AnnihilationClass;

import java.util.Objects;
import java.util.UUID;

public final class ClassAvailabilityService {
    private final ClassAccessProvider accessProvider;

    public ClassAvailabilityService(ClassAccessProvider accessProvider) {
        this.accessProvider = Objects.requireNonNull(accessProvider, "accessProvider");
    }

    public boolean canUse(UUID playerId, AnnihilationClass annihilationClass) {
        return Objects.requireNonNull(accessProvider.access(
                        Objects.requireNonNull(playerId, "playerId")), "player access")
                .canUse(Objects.requireNonNull(annihilationClass, "annihilationClass").metadata());
    }
}
