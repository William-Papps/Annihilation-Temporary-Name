package me.jadehypixel.annihilation.classes.impl.bard;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BardEffectRulesTest {
    @Test
    void friendlySongsTargetOnlyTheOwnerTeam() {
        assertTrue(BardEffectRules.targets(
                BardSong.INVIGORATE, TeamId.RED, TeamId.RED));
        assertFalse(BardEffectRules.targets(
                BardSong.INVIGORATE, TeamId.RED, TeamId.BLUE));
        assertFalse(BardEffectRules.targets(
                BardSong.INVIGORATE, TeamId.RED, null));
    }

    @Test
    void hostileSongsTargetOnlyOtherTeams() {
        assertFalse(BardEffectRules.targets(
                BardSong.SHACKLE, TeamId.RED, TeamId.RED));
        assertTrue(BardEffectRules.targets(
                BardSong.SHACKLE, TeamId.RED, TeamId.BLUE));
        assertFalse(BardEffectRules.targets(
                BardSong.SHACKLE, TeamId.RED, null));
    }

    @Test
    void loopWaitsForExistingEffectToExpire() {
        assertTrue(BardEffectRules.canApply(null));
        assertFalse(BardEffectRules.canApply(new PotionEffect(
                PotionEffectType.SPEED, 1, 0)));
    }
}
