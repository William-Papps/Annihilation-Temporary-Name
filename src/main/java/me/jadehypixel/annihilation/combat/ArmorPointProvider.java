package me.jadehypixel.annihilation.combat;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

@FunctionalInterface
public interface ArmorPointProvider {
    double armorPoints(Player player);

    static ArmorPointProvider paper() {
        return player -> {
            AttributeInstance armor = player.getAttribute(Attribute.ARMOR);
            return armor == null ? 0.0D : armor.getValue();
        };
    }
}
