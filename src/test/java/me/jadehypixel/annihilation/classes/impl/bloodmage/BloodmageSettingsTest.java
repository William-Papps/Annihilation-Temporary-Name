package me.jadehypixel.annihilation.classes.impl.bloodmage;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BloodmageSettingsTest {
    @Test
    void defaultsSeparateOfficialValuesFromProvisionalTerraformDimensions() {
        BloodmageSettings settings = BloodmageSettings.from(
                new ClassConfig(OfficialClassIds.BLOODMAGE, ignored -> null));

        assertEquals(0.33D, settings.poisonChance());
        assertEquals(Duration.ofSeconds(2), settings.poisonDuration());
        assertEquals(5.0D, settings.corruptRadius());
        assertEquals(4.0D, settings.corruptMaximumHealthReduction());
        assertEquals(Duration.ofSeconds(5), settings.corruptWitherDuration());
        assertEquals(Duration.ofSeconds(60), settings.corruptCooldown());
        assertEquals(5, settings.terraformHorizontalRadius());
        assertEquals(3, settings.terraformVerticalSearch());
        assertEquals(2, settings.terraformDepth());
        assertEquals(Duration.ofSeconds(20), settings.terraformLifetime());
        assertEquals(Duration.ofSeconds(90), settings.terraformCooldown());
        assertEquals(Duration.ofSeconds(10), settings.terraformInitialImmunity());
        assertEquals(Duration.ofSeconds(10), settings.terraformEffectDuration());
        assertEquals(5L, settings.terraformPulsePeriodTicks());
    }

    @Test
    void acceptsValidatedTerraformOverrides() {
        BloodmageSettings settings = BloodmageSettings.from(new ClassConfig(
                OfficialClassIds.BLOODMAGE,
                path -> switch (path) {
                    case "classes.bloodmage.poison.chance" -> 0.5D;
                    case "classes.bloodmage.terraform.horizontal-radius-blocks" -> 4;
                    case "classes.bloodmage.terraform.vertical-search-blocks" -> 2;
                    case "classes.bloodmage.terraform.depth-blocks" -> 3;
                    case "classes.bloodmage.terraform.lifetime-seconds" -> 12.5D;
                    case "classes.bloodmage.terraform.cooldown-seconds" -> 75.5D;
                    case "classes.bloodmage.terraform.initial-immunity-seconds" -> 8.5D;
                    case "classes.bloodmage.terraform.effect-duration-seconds" -> 6.5D;
                    case "classes.bloodmage.terraform.pulse-period-ticks" -> 4;
                    default -> null;
                }));

        assertEquals(0.5D, settings.poisonChance());
        assertEquals(4, settings.terraformHorizontalRadius());
        assertEquals(2, settings.terraformVerticalSearch());
        assertEquals(3, settings.terraformDepth());
        assertEquals(Duration.ofMillis(12_500), settings.terraformLifetime());
        assertEquals(Duration.ofMillis(75_500), settings.terraformCooldown());
        assertEquals(Duration.ofMillis(8_500), settings.terraformInitialImmunity());
        assertEquals(Duration.ofMillis(6_500), settings.terraformEffectDuration());
        assertEquals(4L, settings.terraformPulsePeriodTicks());
    }
}
