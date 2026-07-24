package me.jadehypixel.annihilation.classes.unlock;

import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.ClassSource;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerClassAccessTest {
    @Test
    void permanentTemporaryAndAllClassPathsRemainDistinct() {
        ClassMetadata transporter = metadata(new XpPurchase(15_000));
        PlayerClassAccess locked = new PlayerClassAccess(0, Set.of(), Set.of(), false);
        PlayerClassAccess purchased = new PlayerClassAccess(
                0, Set.of(OfficialClassIds.TRANSPORTER), Set.of(), false);
        PlayerClassAccess temporary = new PlayerClassAccess(
                0, Set.of(), Set.of(OfficialClassIds.TRANSPORTER), false);
        PlayerClassAccess allClasses = new PlayerClassAccess(0, Set.of(), Set.of(), true);

        assertFalse(locked.canUse(transporter));
        assertTrue(purchased.canUse(transporter));
        assertTrue(temporary.canUse(transporter));
        assertTrue(allClasses.canUse(transporter));
    }

    private static ClassMetadata metadata(UnlockRequirement requirement) {
        return new ClassMetadata(
                OfficialClassIds.TRANSPORTER,
                "Transporter",
                "minecraft:quartz",
                "Test",
                List.of("Test"),
                requirement,
                List.of(ClassSource.of("Official wiki", "https://wiki.shotbow.net/Transporter"))
        );
    }
}
