package me.jadehypixel.annihilation.game;

/** Applies Annihilation's full displayed-level enchanting cost. */
public final class EnchantingLevelCharge {
    private EnchantingLevelCharge() {
    }

    public static int fullCost(int levelHint, int eventLevelCost) {
        if (levelHint < 0 || eventLevelCost < 0) {
            throw new IllegalArgumentException("Enchanting costs cannot be negative");
        }
        return Math.max(levelHint, eventLevelCost);
    }

    public static int remainingLevels(int startingLevel, int fullLevelCost) {
        if (startingLevel < 0 || fullLevelCost < 0) {
            throw new IllegalArgumentException("Enchanting levels cannot be negative");
        }
        return Math.max(0, startingLevel - fullLevelCost);
    }
}
