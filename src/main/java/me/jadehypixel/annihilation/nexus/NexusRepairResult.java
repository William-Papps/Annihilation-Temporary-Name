package me.jadehypixel.annihilation.nexus;

/**
 * Result of an attempted repair. A dead or unavailable Nexus returns an unchanged result.
 */
public record NexusRepairResult(int previousHealth, int currentHealth) {
    public NexusRepairResult {
        if (previousHealth < 0) {
            throw new IllegalArgumentException("previousHealth cannot be negative");
        }
        if (currentHealth < previousHealth) {
            throw new IllegalArgumentException("a Nexus repair cannot reduce health");
        }
    }

    public int repairedAmount() {
        return Math.subtractExact(currentHealth, previousHealth);
    }

    public boolean repaired() {
        return currentHealth > previousHealth;
    }
}
