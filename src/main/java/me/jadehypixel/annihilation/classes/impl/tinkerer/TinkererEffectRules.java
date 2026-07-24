package me.jadehypixel.annihilation.classes.impl.tinkerer;

final class TinkererEffectRules {
    private TinkererEffectRules() {
    }

    static Decision decide(
            int desiredAmplifier,
            int desiredDurationTicks,
            Integer currentAmplifier,
            Integer currentDurationTicks
    ) {
        if (desiredAmplifier < 0 || desiredDurationTicks <= 0) {
            throw new IllegalArgumentException("Desired effect is invalid");
        }
        if (currentAmplifier == null || currentDurationTicks == null) {
            return new Decision(true, true);
        }
        if (currentAmplifier > desiredAmplifier) {
            return new Decision(false, false);
        }
        if (currentAmplifier == desiredAmplifier
                && currentDurationTicks >= desiredDurationTicks) {
            return new Decision(false, false);
        }
        return new Decision(true, false);
    }

    record Decision(boolean apply, boolean newlyGranted) {
    }
}
