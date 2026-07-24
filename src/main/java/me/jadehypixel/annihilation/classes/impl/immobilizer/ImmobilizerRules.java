package me.jadehypixel.annihilation.classes.impl.immobilizer;

final class ImmobilizerRules {
    private ImmobilizerRules() {
    }

    static int holdTicks(double armorPoints, ImmobilizerSettings settings) {
        if (!Double.isFinite(armorPoints)) {
            throw new IllegalArgumentException("armorPoints must be finite");
        }
        double cappedArmor = Math.max(0.0D, Math.min(
                settings.maximumArmorPoints(), armorPoints));
        double progress = cappedArmor / settings.maximumArmorPoints();
        long minimumTicks = durationTicks(settings.minimumHoldDuration().toMillis());
        long maximumTicks = durationTicks(settings.maximumHoldDuration().toMillis());
        return Math.toIntExact(Math.round(
                minimumTicks + (maximumTicks - minimumTicks) * progress));
    }

    private static long durationTicks(long durationMillis) {
        return durationMillis / 50L;
    }
}
