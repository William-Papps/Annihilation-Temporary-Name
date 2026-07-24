package me.jadehypixel.annihilation.classes.impl.warrior;

import org.bukkit.Material;
import org.bukkit.Tag;

final class WarriorDamageRules {
    private WarriorDamageRules() {
    }

    static boolean isMeleeWeapon(Material material) {
        return material != null && Tag.ITEMS_ENCHANTABLE_MELEE_WEAPON.isTagged(material);
    }

    static double bonusDamage(boolean frenzyActive) {
        return frenzyActive ? 2.0D : 1.0D;
    }
}
