package me.jadehypixel.annihilation.classes.impl.wizard;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Optional;

@FunctionalInterface
interface WizardImpactResolver {
    Optional<Location> resolve(Player player, double maximumRange);

    static WizardImpactResolver paper() {
        return (player, maximumRange) -> {
            Location eye = player.getEyeLocation();
            World world = eye.getWorld();
            if (world == null) {
                return Optional.empty();
            }
            Vector direction = eye.getDirection().normalize();
            RayTraceResult hit = world.rayTrace(
                    eye,
                    direction,
                    maximumRange,
                    FluidCollisionMode.NEVER,
                    true,
                    0.0D,
                    entity -> entity instanceof LivingEntity
                            && !entity.getUniqueId().equals(player.getUniqueId()));
            Vector position = hit == null
                    ? eye.toVector().add(direction.multiply(maximumRange))
                    : hit.getHitPosition();
            return Optional.of(position.toLocation(world, eye.getYaw(), eye.getPitch()));
        };
    }
}
