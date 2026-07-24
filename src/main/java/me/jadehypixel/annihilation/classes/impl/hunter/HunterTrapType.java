package me.jadehypixel.annihilation.classes.impl.hunter;

import org.bukkit.Material;

import java.util.Locale;

enum HunterTrapType {
    FREEZE("Freeze", Material.ICE),
    BLAST("Blast", Material.TNT),
    DECAY("Decay", Material.COAL_BLOCK),
    LEVITATION("Levitation", Material.EMERALD_BLOCK);

    private final String displayName;
    private final Material markerMaterial;

    HunterTrapType(String displayName, Material markerMaterial) {
        this.displayName = displayName;
        this.markerMaterial = markerMaterial;
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    String displayName() {
        return displayName;
    }

    Material markerMaterial() {
        return markerMaterial;
    }

    HunterTrapType next() {
        HunterTrapType[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
