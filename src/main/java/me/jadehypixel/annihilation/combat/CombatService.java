package me.jadehypixel.annihilation.combat;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

public interface CombatService {
    void damage(Player attacker, Entity target, ClassDamage damage);

    /**
     * Applies attributed damage whose direct source differs from the responsible player.
     * Implementations that do not model native source chains may safely fall back to the
     * ordinary attributed damage boundary.
     */
    default void damage(Player attacker, Entity directSource, Entity target, ClassDamage damage) {
        damage(attacker, target, damage);
    }

    boolean isCombatTagged(Player player);
}
