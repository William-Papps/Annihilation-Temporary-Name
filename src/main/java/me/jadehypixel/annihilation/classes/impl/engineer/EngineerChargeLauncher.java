package me.jadehypixel.annihilation.classes.impl.engineer;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.util.Vector;

import java.util.Objects;
import java.util.UUID;

@FunctionalInterface
interface EngineerChargeLauncher {
    ChargeEntity launch(Player engineer, double velocity);

    static EngineerChargeLauncher paper() {
        return (engineer, velocity) -> {
            Location eye = engineer.getEyeLocation();
            Vector direction = eye.getDirection();
            TNTPrimed tnt = engineer.getWorld().spawn(
                    eye.clone().add(direction.clone().multiply(0.75D)),
                    TNTPrimed.class,
                    spawned -> {
                        spawned.setSource(engineer);
                        spawned.setYield(0.0F);
                        spawned.setIsIncendiary(false);
                        spawned.setFuseTicks(Integer.MAX_VALUE);
                        spawned.setBlockData(Material.TNT.createBlockData());
                        spawned.setVelocity(direction.clone().multiply(velocity));
                    });
            return new ChargeEntity() {
                @Override
                public Entity entity() {
                    return tnt;
                }

                @Override
                public boolean isOnGround() {
                    return tnt.isOnGround();
                }

                @Override
                public void beginFuse(int fuseTicks) {
                    // The ability detonates two ticks before this native zero-power fuse.
                    tnt.setFuseTicks(Math.addExact(fuseTicks, 2));
                }
            };
        };
    }

    interface ChargeEntity {
        Entity entity();

        boolean isOnGround();

        void beginFuse(int fuseTicks);

        default UUID id() {
            return entity().getUniqueId();
        }

        default Location location() {
            return entity().getLocation();
        }

        default boolean isValid() {
            return entity().isValid();
        }

        default void setGlowing(boolean glowing) {
            entity().setGlowing(glowing);
        }

        default void remove() {
            Entity checked = Objects.requireNonNull(entity(), "entity");
            checked.remove();
        }
    }
}
