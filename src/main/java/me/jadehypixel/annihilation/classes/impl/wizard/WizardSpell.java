package me.jadehypixel.annihilation.classes.impl.wizard;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Particle;

enum WizardSpell {
    INFERNO("Inferno", Material.FIRE_CHARGE, Particle.FLAME, NamedTextColor.GOLD, 0),
    VOID_BOLT("Void Bolt", Material.COAL, Particle.SQUID_INK, NamedTextColor.DARK_PURPLE, 2),
    ARCANE_BOLT("Arcane Bolt", Material.NETHER_STAR, Particle.ENCHANT, NamedTextColor.LIGHT_PURPLE, 4),
    GLACIAL_NOVA("Glacial Nova", Material.SNOWBALL, Particle.SNOWFLAKE, NamedTextColor.AQUA, 6),
    WHIRLWIND("Whirlwind", Material.STRING, Particle.CLOUD, NamedTextColor.WHITE, 8);

    private static final WizardSpell[] VALUES = values();

    private final String displayName;
    private final Material menuMaterial;
    private final Particle particle;
    private final NamedTextColor color;
    private final int menuSlot;

    WizardSpell(
            String displayName,
            Material menuMaterial,
            Particle particle,
            NamedTextColor color,
            int menuSlot
    ) {
        this.displayName = displayName;
        this.menuMaterial = menuMaterial;
        this.particle = particle;
        this.color = color;
        this.menuSlot = menuSlot;
    }

    String displayName() {
        return displayName;
    }

    Material menuMaterial() {
        return menuMaterial;
    }

    Particle particle() {
        return particle;
    }

    NamedTextColor color() {
        return color;
    }

    int menuSlot() {
        return menuSlot;
    }

    boolean hasSameSpellTargetImmunity() {
        return this == INFERNO || this == VOID_BOLT || this == ARCANE_BOLT;
    }

    WizardSpell next() {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }

    static WizardSpell atMenuSlot(int slot) {
        for (WizardSpell spell : VALUES) {
            if (spell.menuSlot == slot) {
                return spell;
            }
        }
        return null;
    }
}
