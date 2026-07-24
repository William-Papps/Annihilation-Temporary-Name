package me.jadehypixel.annihilation.classes.impl.hunter;

import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ShulkerBullet;

@FunctionalInterface
interface HunterMissileLauncher {
    Projectile launch(Player hunter, Player target);

    static HunterMissileLauncher paper() {
        return (hunter, target) -> hunter.getWorld().spawn(
                hunter.getEyeLocation().add(
                        hunter.getEyeLocation().getDirection().multiply(0.75D)),
                ShulkerBullet.class,
                bullet -> {
                    bullet.setShooter(hunter);
                    bullet.setTarget(target);
                    bullet.setGlowing(true);
                });
    }
}
