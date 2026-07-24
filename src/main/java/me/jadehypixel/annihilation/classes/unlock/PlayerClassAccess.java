package me.jadehypixel.annihilation.classes.unlock;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.ClassMetadata;

import java.util.Objects;
import java.util.Set;

/**
 * Account-side access snapshot. Temporary rotations override the permanent unlock requirement.
 */
public record PlayerClassAccess(
        int rankPoints,
        Set<ClassId> purchased,
        Set<ClassId> temporary,
        boolean allClassesAccess
) {
    public PlayerClassAccess {
        if (rankPoints < 0) {
            throw new IllegalArgumentException("rankPoints cannot be negative");
        }
        purchased = Set.copyOf(Objects.requireNonNull(purchased, "purchased"));
        temporary = Set.copyOf(Objects.requireNonNull(temporary, "temporary"));
    }

    public boolean canUse(ClassMetadata metadata) {
        ClassMetadata checked = Objects.requireNonNull(metadata, "metadata");
        ClassId id = checked.id();
        return allClassesAccess
                || temporary.contains(id)
                || checked.unlockRequirement().isSatisfied(rankPoints, purchased.contains(id));
    }
}
