package me.jadehypixel.annihilation.classes.impl.bard;

import org.bukkit.Material;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BardSongTest {
    @Test
    void currentSongsExposeOfficialEffectsAndLevels() {
        assertSong(
                BardSong.INVIGORATE,
                Material.MUSIC_DISC_MALL,
                PotionEffectType.REGENERATION,
                0,
                BardSong.Audience.ALLIES);
        assertSong(
                BardSong.ENLIGHTEN,
                Material.MUSIC_DISC_FAR,
                PotionEffectType.SPEED,
                0,
                BardSong.Audience.ALLIES);
        assertSong(
                BardSong.INTIMIDATE,
                Material.MUSIC_DISC_MELLOHI,
                PotionEffectType.WEAKNESS,
                2,
                BardSong.Audience.ENEMIES);
        assertSong(
                BardSong.SHACKLE,
                Material.MUSIC_DISC_STAL,
                PotionEffectType.SLOWNESS,
                1,
                BardSong.Audience.ENEMIES);
    }

    private static void assertSong(
            BardSong song,
            Material disc,
            PotionEffectType effect,
            int amplifier,
            BardSong.Audience audience
    ) {
        assertEquals(disc, song.recordMaterial());
        assertEquals(effect, song.effectType());
        assertEquals(amplifier, song.amplifier());
        assertEquals(audience, song.audience());
    }
}
