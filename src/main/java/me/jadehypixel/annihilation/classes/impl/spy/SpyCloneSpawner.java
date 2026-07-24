package me.jadehypixel.annihilation.classes.impl.spy;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.Objects;

interface SpyCloneSpawner {
    CloneHandle spawn(Player source);

    static SpyCloneSpawner mannequin() {
        return source -> {
            Mannequin mannequin = source.getWorld().spawn(source.getLocation(), Mannequin.class, clone -> {
                clone.setProfile(ResolvableProfile.resolvableProfile(source.getPlayerProfile()));
                clone.setDescription(source.displayName());
                clone.setCollidable(true);
                clone.setImmovable(false);
                copyArmor(source.getEquipment(), clone.getEquipment());
            });
            return new MannequinHandle(mannequin);
        };
    }

    private static void copyArmor(EntityEquipment source, EntityEquipment target) {
        target.setHelmet(clone(source.getHelmet()));
        target.setChestplate(clone(source.getChestplate()));
        target.setLeggings(clone(source.getLeggings()));
        target.setBoots(clone(source.getBoots()));
        target.setItemInOffHand(null);
        target.setItemInMainHand(null);
    }

    private static ItemStack clone(ItemStack item) {
        return item == null ? null : item.clone();
    }

    interface CloneHandle {
        boolean isValid();

        Location location();

        void moveToward(Player target, double distance);

        void punch(Player target);

        void remove();
    }

    final class MannequinHandle implements CloneHandle {
        private final Mannequin mannequin;

        private MannequinHandle(Mannequin mannequin) {
            this.mannequin = Objects.requireNonNull(mannequin, "mannequin");
        }

        @Override
        public boolean isValid() {
            return mannequin.isValid() && !mannequin.isDead();
        }

        @Override
        public Location location() {
            return mannequin.getLocation();
        }

        @Override
        public void moveToward(Player target, double distance) {
            Location current = mannequin.getLocation();
            Vector difference = target.getLocation().toVector().subtract(current.toVector());
            if (difference.lengthSquared() == 0.0D) {
                return;
            }
            double remaining = difference.length();
            Vector step = difference.normalize().multiply(Math.min(distance, remaining));
            Location destination = current.add(step);
            destination.setDirection(difference);
            mannequin.teleport(destination);
        }

        @Override
        public void punch(Player target) {
            Location facing = mannequin.getLocation();
            facing.setDirection(target.getEyeLocation().toVector().subtract(facing.toVector()));
            mannequin.teleport(facing);
            mannequin.swingMainHand();
        }

        @Override
        public void remove() {
            mannequin.remove();
        }
    }
}
