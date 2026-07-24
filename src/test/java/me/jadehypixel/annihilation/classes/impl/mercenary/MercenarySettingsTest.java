package me.jadehypixel.annihilation.classes.impl.mercenary;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MercenarySettingsTest {
    @Test
    void loadsCurrentOfficialValuesAndProvisionalUserCooldown() {
        MercenarySettings settings = MercenarySettings.from(new ClassConfig(
                OfficialClassIds.MERCENARY, ignored -> null));

        assertEquals(20, settings.rangeBlocks());
        assertEquals(Duration.ofSeconds(10), settings.markDuration());
        assertEquals(Duration.ofSeconds(10), settings.targetImmunity());
        assertEquals(Duration.ofSeconds(20), settings.targetLockDuration());
        assertEquals(Duration.ofSeconds(20), settings.userCooldown());
        assertEquals(1.3D, settings.finalDamageMultiplier());
    }

    @Test
    void rejectsDamageReductionAsAMarkMultiplier() {
        ClassConfig config = new ClassConfig(
                OfficialClassIds.MERCENARY,
                Map.of("classes.mercenary.mark.final-damage-multiplier", 0.9D)::get);

        assertThrows(IllegalArgumentException.class, () -> MercenarySettings.from(config));
    }
}
