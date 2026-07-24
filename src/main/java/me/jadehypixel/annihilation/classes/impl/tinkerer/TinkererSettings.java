package me.jadehypixel.annihilation.classes.impl.tinkerer;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.util.Objects;

public record TinkererSettings(
        int speedOneSeconds,
        int hasteOneSeconds,
        int speedTwoSeconds,
        int hasteTwoSeconds,
        int absorptionSeconds,
        int experiencePerNewBuff
) {
    public TinkererSettings {
        if (speedOneSeconds <= 0 || hasteOneSeconds <= 0
                || speedTwoSeconds <= 0 || hasteTwoSeconds <= 0
                || absorptionSeconds <= 0) {
            throw new IllegalArgumentException("Pad durations must be positive");
        }
        if (experiencePerNewBuff < 0) {
            throw new IllegalArgumentException("Experience per buff cannot be negative");
        }
    }

    public static TinkererSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new TinkererSettings(
                checked.integer("pads.redstone.duration-seconds", 45, 1, 3_600),
                checked.integer("pads.coal.duration-seconds", 45, 1, 3_600),
                checked.integer("pads.diamond.duration-seconds", 20, 1, 3_600),
                checked.integer("pads.gold.duration-seconds", 20, 1, 3_600),
                checked.integer("pads.emerald.duration-seconds", 15, 1, 3_600),
                checked.integer("experience-per-new-buff", 1, 0, 100));
    }
}
