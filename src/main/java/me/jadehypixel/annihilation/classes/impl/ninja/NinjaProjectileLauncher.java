package me.jadehypixel.annihilation.classes.impl.ninja;

import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.util.Vector;

@FunctionalInterface
interface NinjaProjectileLauncher {
    Snowball launch(Player caster, Vector velocity);

    static NinjaProjectileLauncher paper() {
        return (caster, velocity) -> caster.launchProjectile(Snowball.class, velocity);
    }
}
