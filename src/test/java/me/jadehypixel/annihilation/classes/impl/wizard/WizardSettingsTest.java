package me.jadehypixel.annihilation.classes.impl.wizard;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WizardSettingsTest {
    @Test
    void defaultsMatchCurrentPublishedSpellTableAndSeparateProvisionalPhysics() {
        WizardSettings settings = WizardSettings.from(
                new ClassConfig(OfficialClassIds.WIZARD, ignored -> null));

        assertEquals(30.0D, settings.castRange());
        assertEquals(Duration.ofSeconds(25), settings.globalCooldown());
        assertEquals(Duration.ofSeconds(20), settings.sameSpellTargetImmunity());
        assertEquals(Duration.ofSeconds(45), settings.cooldown(WizardSpell.INFERNO));
        assertEquals(Duration.ofSeconds(45), settings.cooldown(WizardSpell.VOID_BOLT));
        assertEquals(Duration.ofSeconds(45), settings.cooldown(WizardSpell.ARCANE_BOLT));
        assertEquals(Duration.ofSeconds(45), settings.cooldown(WizardSpell.GLACIAL_NOVA));
        assertEquals(Duration.ofSeconds(45), settings.cooldown(WizardSpell.WHIRLWIND));
        assertEquals(1.0D, settings.radius(WizardSpell.INFERNO));
        assertEquals(1.0D, settings.radius(WizardSpell.VOID_BOLT));
        assertEquals(1.0D, settings.radius(WizardSpell.ARCANE_BOLT));
        assertEquals(2.0D, settings.radius(WizardSpell.GLACIAL_NOVA));
        assertEquals(3.0D, settings.radius(WizardSpell.WHIRLWIND));
        assertEquals(Duration.ofSeconds(10), settings.infernoBurnDuration());
        assertEquals(Duration.ofSeconds(5), settings.voidBoltDuration());
        assertEquals(0, settings.voidBoltAmplifier());
        assertEquals(7.0D, settings.arcaneBoltDamage());
        assertEquals(Duration.ofSeconds(10), settings.glacialNovaDuration());
        assertEquals(2, settings.glacialSlownessAmplifier());
        assertEquals(0, settings.glacialMiningFatigueAmplifier());
        assertEquals(Duration.ofSeconds(5), settings.whirlwindFallImmunity());
        assertEquals(1.25D, settings.whirlwindHorizontalVelocity());
        assertEquals(0.75D, settings.whirlwindVerticalVelocity());
    }

    @Test
    void acceptsValidatedFractionalOverridesAndPlayerFacingPotionLevels() {
        WizardSettings settings = WizardSettings.from(new ClassConfig(
                OfficialClassIds.WIZARD,
                path -> switch (path) {
                    case "classes.wizard.cast-range-blocks" -> 24.5D;
                    case "classes.wizard.global-cooldown-seconds" -> 12.5D;
                    case "classes.wizard.spells.inferno.radius-blocks" -> 1.5D;
                    case "classes.wizard.spells.void-bolt.level" -> 2;
                    case "classes.wizard.spells.glacial-nova.slowness-level" -> 4;
                    case "classes.wizard.spells.whirlwind.horizontal-velocity" -> 1.75D;
                    default -> null;
                }));

        assertEquals(24.5D, settings.castRange());
        assertEquals(Duration.ofMillis(12_500), settings.globalCooldown());
        assertEquals(1.5D, settings.radius(WizardSpell.INFERNO));
        assertEquals(1, settings.voidBoltAmplifier());
        assertEquals(3, settings.glacialSlownessAmplifier());
        assertEquals(1.75D, settings.whirlwindHorizontalVelocity());
    }
}
