package me.jadehypixel.annihilation.classes.impl.wizard;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public record WizardSettings(
        double castRange,
        Duration globalCooldown,
        Duration sameSpellTargetImmunity,
        Map<WizardSpell, Duration> spellCooldowns,
        Map<WizardSpell, Double> spellRadii,
        Duration infernoBurnDuration,
        Duration infernoFireBlockDuration,
        Duration voidBoltDuration,
        int voidBoltAmplifier,
        double arcaneBoltDamage,
        Duration glacialNovaDuration,
        int glacialSlownessAmplifier,
        int glacialMiningFatigueAmplifier,
        Duration whirlwindFallImmunity,
        double whirlwindHorizontalVelocity,
        double whirlwindVerticalVelocity
) {
    public WizardSettings {
        requireRange(castRange, 0.1D, 256.0D, "Cast range");
        requireNonNegative(globalCooldown, "Global cooldown");
        requireNonNegative(sameSpellTargetImmunity, "Same-spell target immunity");
        spellCooldowns = immutableCompleteMap(spellCooldowns, "Spell cooldowns");
        spellCooldowns.values().forEach(value -> requireNonNegative(value, "Spell cooldown"));
        spellRadii = immutableCompleteMap(spellRadii, "Spell radii");
        spellRadii.values().forEach(value -> requireRange(value, 0.0D, 64.0D, "Spell radius"));
        requirePositive(infernoBurnDuration, "Inferno burn duration");
        requirePositive(infernoFireBlockDuration, "Inferno fire-block duration");
        requirePositive(voidBoltDuration, "Void Bolt duration");
        requireRange(voidBoltAmplifier, 0, 255, "Void Bolt amplifier");
        requireRange(arcaneBoltDamage, 0.0D, 1_000.0D, "Arcane Bolt damage");
        requirePositive(glacialNovaDuration, "Glacial Nova duration");
        requireRange(glacialSlownessAmplifier, 0, 255, "Glacial slowness amplifier");
        requireRange(glacialMiningFatigueAmplifier, 0, 255,
                "Glacial mining-fatigue amplifier");
        requirePositive(whirlwindFallImmunity, "Whirlwind fall immunity");
        requireRange(whirlwindHorizontalVelocity, 0.0D, 10.0D,
                "Whirlwind horizontal velocity");
        requireRange(whirlwindVerticalVelocity, 0.0D, 10.0D,
                "Whirlwind vertical velocity");
    }

    public static WizardSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        EnumMap<WizardSpell, Duration> cooldowns = new EnumMap<>(WizardSpell.class);
        cooldowns.put(WizardSpell.INFERNO,
                seconds(checked, "spells.inferno.cooldown-seconds", 45.0D, 0.0D, 3_600.0D));
        cooldowns.put(WizardSpell.VOID_BOLT,
                seconds(checked, "spells.void-bolt.cooldown-seconds", 45.0D, 0.0D, 3_600.0D));
        cooldowns.put(WizardSpell.ARCANE_BOLT,
                seconds(checked, "spells.arcane-bolt.cooldown-seconds", 45.0D, 0.0D, 3_600.0D));
        cooldowns.put(WizardSpell.GLACIAL_NOVA,
                seconds(checked, "spells.glacial-nova.cooldown-seconds", 45.0D, 0.0D, 3_600.0D));
        cooldowns.put(WizardSpell.WHIRLWIND,
                seconds(checked, "spells.whirlwind.cooldown-seconds", 45.0D, 0.0D, 3_600.0D));

        EnumMap<WizardSpell, Double> radii = new EnumMap<>(WizardSpell.class);
        radii.put(WizardSpell.INFERNO,
                checked.decimal("spells.inferno.radius-blocks", 1.0D, 0.0D, 64.0D));
        radii.put(WizardSpell.VOID_BOLT,
                checked.decimal("spells.void-bolt.radius-blocks", 1.0D, 0.0D, 64.0D));
        radii.put(WizardSpell.ARCANE_BOLT,
                checked.decimal("spells.arcane-bolt.radius-blocks", 1.0D, 0.0D, 64.0D));
        radii.put(WizardSpell.GLACIAL_NOVA,
                checked.decimal("spells.glacial-nova.radius-blocks", 2.0D, 0.0D, 64.0D));
        radii.put(WizardSpell.WHIRLWIND,
                checked.decimal("spells.whirlwind.radius-blocks", 3.0D, 0.0D, 64.0D));

        return new WizardSettings(
                checked.decimal("cast-range-blocks", 30.0D, 0.1D, 256.0D),
                seconds(checked, "global-cooldown-seconds", 25.0D, 0.0D, 3_600.0D),
                seconds(checked, "same-spell-target-immunity-seconds", 20.0D,
                        0.0D, 3_600.0D),
                cooldowns,
                radii,
                seconds(checked, "spells.inferno.burn-duration-seconds", 10.0D,
                        0.05D, 300.0D),
                seconds(checked, "spells.inferno.fire-block-duration-seconds", 10.0D,
                        0.05D, 300.0D),
                seconds(checked, "spells.void-bolt.duration-seconds", 5.0D,
                        0.05D, 300.0D),
                checked.integer("spells.void-bolt.level", 1, 1, 256) - 1,
                checked.decimal("spells.arcane-bolt.damage", 7.0D, 0.0D, 1_000.0D),
                seconds(checked, "spells.glacial-nova.duration-seconds", 10.0D,
                        0.05D, 300.0D),
                checked.integer("spells.glacial-nova.slowness-level", 3, 1, 256) - 1,
                checked.integer("spells.glacial-nova.mining-fatigue-level", 1, 1, 256) - 1,
                seconds(checked, "spells.whirlwind.fall-immunity-seconds", 5.0D,
                        0.05D, 300.0D),
                checked.decimal("spells.whirlwind.horizontal-velocity", 1.25D,
                        0.0D, 10.0D),
                checked.decimal("spells.whirlwind.vertical-velocity", 0.75D,
                        0.0D, 10.0D));
    }

    Duration cooldown(WizardSpell spell) {
        return spellCooldowns.get(Objects.requireNonNull(spell, "spell"));
    }

    double radius(WizardSpell spell) {
        return spellRadii.get(Objects.requireNonNull(spell, "spell"));
    }

    int infernoBurnTicks() {
        return durationTicks(infernoBurnDuration);
    }

    int voidBoltTicks() {
        return durationTicks(voidBoltDuration);
    }

    int glacialNovaTicks() {
        return durationTicks(glacialNovaDuration);
    }

    int whirlwindFallImmunityTicks() {
        return durationTicks(whirlwindFallImmunity);
    }

    private static Duration seconds(
            ClassConfig config,
            String key,
            double defaultSeconds,
            double minimumSeconds,
            double maximumSeconds
    ) {
        return config.seconds(
                key,
                Duration.ofNanos(Math.round(defaultSeconds * 1_000_000_000.0D)),
                Duration.ofNanos(Math.round(minimumSeconds * 1_000_000_000.0D)),
                Duration.ofNanos(Math.round(maximumSeconds * 1_000_000_000.0D)));
    }

    private static int durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        return Math.toIntExact(Math.max(1L,
                Math.addExact(nanos, 49_999_999L) / 50_000_000L));
    }

    private static <T> Map<WizardSpell, T> immutableCompleteMap(
            Map<WizardSpell, T> values,
            String name
    ) {
        EnumMap<WizardSpell, T> copy = new EnumMap<>(WizardSpell.class);
        copy.putAll(Objects.requireNonNull(values, name));
        for (WizardSpell spell : WizardSpell.values()) {
            Objects.requireNonNull(copy.get(spell), name + " missing " + spell);
        }
        return Map.copyOf(copy);
    }

    private static void requirePositive(Duration value, String name) {
        Duration checked = Objects.requireNonNull(value, name);
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static void requireNonNegative(Duration value, String name) {
        if (Objects.requireNonNull(value, name).isNegative()) {
            throw new IllegalArgumentException(name + " cannot be negative");
        }
    }

    private static void requireRange(double value, double minimum, double maximum, String name) {
        if (!Double.isFinite(value) || value < minimum || value > maximum) {
            throw new IllegalArgumentException(name + " must be between " + minimum + " and " + maximum);
        }
    }

    private static void requireRange(int value, int minimum, int maximum, String name) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(name + " must be between " + minimum + " and " + maximum);
        }
    }
}
