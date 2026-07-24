package me.jadehypixel.annihilation.classes.impl.berserker;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BerserkerRulesTest {
    private final BerserkerSettings settings = BerserkerSettings.from(
            new ClassConfig(OfficialClassIds.BERSERKER, ignored -> null));

    @Test
    void ordinaryKillsGiveFullHeartsOnlyThroughFifteen() {
        assertEquals(22, BerserkerRules.afterKill(20, false, settings));
        assertEquals(30, BerserkerRules.afterKill(29, false, settings));
        assertEquals(30, BerserkerRules.afterKill(30, false, settings));
    }

    @Test
    void meleeKillsGiveHalfHeartsThroughTwenty() {
        assertEquals(31, BerserkerRules.afterKill(30, true, settings));
        assertEquals(40, BerserkerRules.afterKill(39, true, settings));
        assertEquals(40, BerserkerRules.afterKill(40, true, settings));
    }

    @Test
    void deathRemovesFiveHeartsWithoutDroppingBelowBaseline() {
        assertEquals(30, BerserkerRules.afterDeath(40, settings));
        assertEquals(20, BerserkerRules.afterDeath(30, settings));
        assertEquals(20, BerserkerRules.afterDeath(20, settings));
    }

    @Test
    void armorFormulaUsesPositiveDifferenceAndCapsDisplayedArmor() {
        assertEquals(1.10D, BerserkerRules.armorDamageMultiplier(0.0D, 20.0D, settings));
        assertEquals(1.05D, BerserkerRules.armorDamageMultiplier(10.0D, 20.0D, settings));
        assertEquals(1.0D, BerserkerRules.armorDamageMultiplier(20.0D, 0.0D, settings));
        assertEquals(1.10D, BerserkerRules.armorDamageMultiplier(-20.0D, 80.0D, settings));
    }
}
