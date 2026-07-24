package me.jadehypixel.annihilation.game;

/** Applies Annihilation's full displayed-level enchanting cost. */
public final class EnchantingLevelCharge {
    private EnchantingLevelCharge() {
    }

    public static int fullCost(int displayedLevelCost) {
        if (displayedLevelCost < 0) {
            throw new IllegalArgumentException("Enchanting costs cannot be negative");
        }
        return displayedLevelCost;
    }

    /**
     * Paper applies the vanilla one-, two-, or three-level slot charge after the event.
     * This returns the level to set during the event so that native processing reaches
     * the full displayed requirement exactly once.
     */
    public static int remainingBeforeVanillaCharge(
            int startingLevel,
            int fullLevelCost,
            int enchantButton
    ) {
        if (startingLevel < 0 || fullLevelCost < 0) {
            throw new IllegalArgumentException("Enchanting levels cannot be negative");
        }
        if (enchantButton < 0 || enchantButton > 2) {
            throw new IllegalArgumentException("Enchanting button must be between 0 and 2");
        }
        int vanillaCharge = enchantButton + 1;
        int supplementalCharge = Math.max(0, fullLevelCost - vanillaCharge);
        return Math.max(0, startingLevel - supplementalCharge);
    }
}
