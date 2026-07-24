package me.jadehypixel.annihilation.classes.cooldown;

import me.jadehypixel.annihilation.classes.ClassId;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

public record CooldownDefinition(
        ClassId classId,
        String abilityId,
        Duration duration,
        CooldownStart start
) {
    private static final Pattern VALID_ABILITY = Pattern.compile("[a-z][a-z0-9]*(?:_[a-z0-9]+)*");

    public CooldownDefinition {
        classId = Objects.requireNonNull(classId, "classId");
        abilityId = Objects.requireNonNull(abilityId, "abilityId").trim().toLowerCase(Locale.ROOT);
        if (!VALID_ABILITY.matcher(abilityId).matches()) {
            throw new IllegalArgumentException("Invalid ability id: " + abilityId);
        }
        duration = Objects.requireNonNull(duration, "duration");
        if (duration.isNegative()) {
            throw new IllegalArgumentException("duration cannot be negative");
        }
        start = Objects.requireNonNull(start, "start");
    }

    public CooldownKey key(CooldownScope scope, String subjectId) {
        return new CooldownKey(classId, abilityId, scope, subjectId);
    }
}
