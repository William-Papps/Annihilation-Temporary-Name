package me.jadehypixel.annihilation.classes.impl.defender;

import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import org.bukkit.Location;

import java.util.Objects;

final class DefenderRules {
    private DefenderRules() {
    }

    static boolean isWithinNexusRadius(
            Location location,
            NexusSnapshot nexus,
            double radius
    ) {
        Location checkedLocation = Objects.requireNonNull(location, "location");
        NexusSnapshot checkedNexus = Objects.requireNonNull(nexus, "nexus");
        if (!Double.isFinite(radius) || radius < 0.0D) {
            throw new IllegalArgumentException("Radius must be finite and non-negative");
        }
        Location nexusLocation = checkedNexus.nexusLocation();
        return checkedLocation.getWorld() != null
                && checkedLocation.getWorld().equals(nexusLocation.getWorld())
                && checkedLocation.distanceSquared(nexusLocation) <= radius * radius;
    }

    static double maximumHealthBonus(NexusSnapshot nexus, double missingHealthRatio) {
        NexusSnapshot checked = Objects.requireNonNull(nexus, "nexus");
        if (!Double.isFinite(missingHealthRatio) || missingHealthRatio < 0.0D) {
            throw new IllegalArgumentException(
                    "Missing-health ratio must be finite and non-negative");
        }
        int missingHealth = Math.max(0, checked.baselineHealth() - checked.currentHealth());
        if (missingHealth == 0 || missingHealthRatio == 0.0D) {
            return 0.0D;
        }
        // The maintained live reference reports 1-10 missing Nexus HP as +1 player HP,
        // 11-20 as +2, and so on. Official text only publishes the ten-percent ratio.
        return Math.ceil(missingHealth * missingHealthRatio);
    }
}
