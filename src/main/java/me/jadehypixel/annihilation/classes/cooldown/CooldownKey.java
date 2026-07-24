package me.jadehypixel.annihilation.classes.cooldown;

import me.jadehypixel.annihilation.classes.ClassId;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * One independently timed cooldown. Subject IDs are deliberately opaque to the service.
 */
public record CooldownKey(
        ClassId classId,
        String abilityId,
        CooldownScope scope,
        String subjectId
) {
    private static final Pattern VALID_ABILITY = Pattern.compile("[a-z][a-z0-9]*(?:_[a-z0-9]+)*");

    public CooldownKey {
        classId = Objects.requireNonNull(classId, "classId");
        abilityId = Objects.requireNonNull(abilityId, "abilityId").trim().toLowerCase(Locale.ROOT);
        if (!VALID_ABILITY.matcher(abilityId).matches()) {
            throw new IllegalArgumentException("Invalid ability id: " + abilityId);
        }
        scope = Objects.requireNonNull(scope, "scope");
        subjectId = Objects.requireNonNull(subjectId, "subjectId").trim();
        if (subjectId.isEmpty()) {
            throw new IllegalArgumentException("subjectId cannot be blank");
        }
    }
}
