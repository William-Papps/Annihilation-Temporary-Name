package me.jadehypixel.annihilation.classes.random;

import java.util.Objects;

/**
 * Deterministic when supplied with a deterministic source.
 */
public final class ChanceRoller {
    private final ClassRandom random;

    public ChanceRoller(ClassRandom random) {
        this.random = Objects.requireNonNull(random, "random");
    }

    public boolean roll(double probability) {
        if (!Double.isFinite(probability) || probability < 0.0D || probability > 1.0D) {
            throw new IllegalArgumentException("probability must be between 0 and 1");
        }
        return probability == 1.0D || probability != 0.0D && random.nextDouble() < probability;
    }

    public int betweenInclusive(int minimum, int maximum) {
        if (maximum < minimum) {
            throw new IllegalArgumentException("maximum cannot be less than minimum");
        }
        if (minimum == maximum) {
            return minimum;
        }
        return Math.addExact(minimum, random.nextInt(Math.addExact(Math.subtractExact(maximum, minimum), 1)));
    }
}
