package me.jadehypixel.annihilation.classes.impl.bard;

import org.bukkit.Material;
import org.bukkit.potion.PotionEffectType;

import java.util.Objects;

/** The four songs on the current Shotbow Bard page. */
enum BardSong {
    INVIGORATE(
            "Invigorate",
            Material.MUSIC_DISC_MALL,
            PotionEffectType.REGENERATION,
            0,
            Audience.ALLIES,
            "Regeneration I"),
    ENLIGHTEN(
            "Enlighten",
            Material.MUSIC_DISC_FAR,
            PotionEffectType.SPEED,
            0,
            Audience.ALLIES,
            "Speed I"),
    INTIMIDATE(
            "Intimidate",
            Material.MUSIC_DISC_MELLOHI,
            PotionEffectType.WEAKNESS,
            2,
            Audience.ENEMIES,
            "Weakness III"),
    SHACKLE(
            "Shackle",
            Material.MUSIC_DISC_STAL,
            PotionEffectType.SLOWNESS,
            1,
            Audience.ENEMIES,
            "Slowness II");

    private final String displayName;
    private final Material recordMaterial;
    private final PotionEffectType effectType;
    private final int amplifier;
    private final Audience audience;
    private final String effectDescription;

    BardSong(
            String displayName,
            Material recordMaterial,
            PotionEffectType effectType,
            int amplifier,
            Audience audience,
            String effectDescription
    ) {
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.recordMaterial = Objects.requireNonNull(recordMaterial, "recordMaterial");
        this.effectType = Objects.requireNonNull(effectType, "effectType");
        this.amplifier = amplifier;
        this.audience = Objects.requireNonNull(audience, "audience");
        this.effectDescription = Objects.requireNonNull(
                effectDescription, "effectDescription");
    }

    String displayName() {
        return displayName;
    }

    Material recordMaterial() {
        return recordMaterial;
    }

    PotionEffectType effectType() {
        return effectType;
    }

    int amplifier() {
        return amplifier;
    }

    Audience audience() {
        return audience;
    }

    String effectDescription() {
        return effectDescription;
    }

    enum Audience {
        ALLIES,
        ENEMIES
    }
}
