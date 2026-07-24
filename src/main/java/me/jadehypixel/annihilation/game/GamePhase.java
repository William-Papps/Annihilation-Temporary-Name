package me.jadehypixel.annihilation.game;

/**
 * Official Annihilation phase capabilities, separate from lobby/round state.
 */
public enum GamePhase {
    PHASE_1(1, false, 1, false, false, false),
    PHASE_2(2, true, 1, false, false, false),
    PHASE_3(3, true, 1, true, false, false),
    PHASE_4(4, true, 1, true, true, false),
    PHASE_5(5, true, 2, true, true, true);

    private final int number;
    private final boolean nexusVulnerable;
    private final int nexusDamage;
    private final boolean diamondsAndWitchesActive;
    private final boolean bossAndPhaseFourShopActive;
    private final boolean netheriteSwordAvailable;

    GamePhase(
            int number,
            boolean nexusVulnerable,
            int nexusDamage,
            boolean diamondsAndWitchesActive,
            boolean bossAndPhaseFourShopActive,
            boolean netheriteSwordAvailable
    ) {
        this.number = number;
        this.nexusVulnerable = nexusVulnerable;
        this.nexusDamage = nexusDamage;
        this.diamondsAndWitchesActive = diamondsAndWitchesActive;
        this.bossAndPhaseFourShopActive = bossAndPhaseFourShopActive;
        this.netheriteSwordAvailable = netheriteSwordAvailable;
    }

    public int number() {
        return number;
    }

    public boolean nexusVulnerable() {
        return nexusVulnerable;
    }

    public int nexusDamage() {
        return nexusDamage;
    }

    public boolean diamondsAndWitchesActive() {
        return diamondsAndWitchesActive;
    }

    public boolean bossAndPhaseFourShopActive() {
        return bossAndPhaseFourShopActive;
    }

    public boolean netheriteSwordAvailable() {
        return netheriteSwordAvailable;
    }

    public boolean isAtLeast(GamePhase other) {
        return number >= other.number;
    }
}
