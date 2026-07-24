package me.jadehypixel.annihilation.classes.impl.handyman;

import me.jadehypixel.annihilation.classes.config.ClassConfig;
import me.jadehypixel.annihilation.game.GamePhase;

import java.util.Objects;

public record HandymanSettings(
        double phaseTwoChance,
        double phaseThreeChance,
        double phaseFourChance,
        double phaseFiveChance
) {
    public static HandymanSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new HandymanSettings(
                checked.probability("repair-chance.phase-2", 0.25D),
                checked.probability("repair-chance.phase-3", 0.20D),
                checked.probability("repair-chance.phase-4", 0.15D),
                checked.probability("repair-chance.phase-5", 0.10D));
    }

    double chance(GamePhase phase) {
        return switch (Objects.requireNonNull(phase, "phase")) {
            case PHASE_1 -> 0.0D;
            case PHASE_2 -> phaseTwoChance;
            case PHASE_3 -> phaseThreeChance;
            case PHASE_4 -> phaseFourChance;
            case PHASE_5 -> phaseFiveChance;
        };
    }
}
