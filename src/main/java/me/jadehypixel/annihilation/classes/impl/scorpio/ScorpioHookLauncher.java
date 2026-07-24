package me.jadehypixel.annihilation.classes.impl.scorpio;

import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;

@FunctionalInterface
interface ScorpioHookLauncher {
    Snowball launch(Player caster);

    static ScorpioHookLauncher paper() {
        return caster -> caster.launchProjectile(Snowball.class);
    }
}
