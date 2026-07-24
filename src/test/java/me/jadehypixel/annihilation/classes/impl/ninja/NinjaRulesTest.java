package me.jadehypixel.annihilation.classes.impl.ninja;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NinjaRulesTest {
    private final NinjaSettings settings = NinjaSettings.from(
            new ClassConfig(OfficialClassIds.NINJA, ignored -> null));

    @Test
    void reservesTheFourthControllerItemAndSpreadsVolleysSymmetrically() {
        assertFalse(NinjaRules.canThrow(1));
        assertTrue(NinjaRules.canThrow(2));
        assertEquals(-5.0D, NinjaRules.spreadAngleDegrees(0, 3, 5.0D));
        assertEquals(0.0D, NinjaRules.spreadAngleDegrees(1, 3, 5.0D));
        assertEquals(5.0D, NinjaRules.spreadAngleDegrees(2, 3, 5.0D));
    }

    @Test
    void physicalKnockbackIsStrongerThanMagicKnockback() {
        Vector physical = NinjaRules.knockback(
                new Vector(0.0D, 0.0D, 2.0D), NinjaShurikenMode.PHYSICAL, settings);
        Vector magic = NinjaRules.knockback(
                new Vector(0.0D, 0.0D, 2.0D), NinjaShurikenMode.MAGIC, settings);

        assertEquals(settings.physicalKnockback(), physical.getZ(), 1.0E-9D);
        assertEquals(settings.magicKnockback(), magic.getZ(), 1.0E-9D);
        assertEquals(settings.shurikenVerticalKnockback(), physical.getY(), 1.0E-9D);
        assertTrue(physical.lengthSquared() > magic.lengthSquared());
    }

    @Test
    void matchingMagicEffectsStackDurationWithoutDowngradingStrongerEffects() {
        PotionEffect current = new PotionEffect(
                PotionEffectType.SLOWNESS, 50, 0, false, true, true);
        PotionEffect stacked = NinjaRules.stackedEffect(
                current, PotionEffectType.SLOWNESS, 0, 60);
        PotionEffect stronger = new PotionEffect(
                PotionEffectType.SLOWNESS, 20, 1, false, true, true);

        assertEquals(110, stacked.getDuration());
        assertEquals(0, stacked.getAmplifier());
        assertSame(stronger, NinjaRules.stackedEffect(
                stronger, PotionEffectType.SLOWNESS, 0, 60));
    }
}
