package me.jadehypixel.annihilation.classes.impl.farmer;

import org.bukkit.Location;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;

import java.util.Objects;

final class FarmerRules {
    private FarmerRules() {
    }

    static boolean isWithinRadius(Location source, Location target, double radius) {
        Location checkedSource = Objects.requireNonNull(source, "source");
        Location checkedTarget = Objects.requireNonNull(target, "target");
        if (!Double.isFinite(radius) || radius < 0.0D) {
            throw new IllegalArgumentException("Radius must be finite and non-negative");
        }
        return checkedSource.getWorld() != null
                && checkedSource.getWorld().equals(checkedTarget.getWorld())
                && checkedSource.distanceSquared(checkedTarget) <= radius * radius;
    }

    static boolean isMature(BlockData data) {
        return data instanceof Ageable ageable && ageable.getAge() == ageable.getMaximumAge();
    }

    static int famineFoodLevel(int requestedFoodLevel, int minimumFoodLevel) {
        if (requestedFoodLevel < 0 || requestedFoodLevel > 20
                || minimumFoodLevel < 0 || minimumFoodLevel > 20) {
            throw new IllegalArgumentException("Food levels must be between 0 and 20");
        }
        return Math.max(requestedFoodLevel, minimumFoodLevel);
    }

    static float saturationAfterBonus(float current, int foodLevel, float bonus) {
        if (!Float.isFinite(current) || current < 0.0F
                || !Float.isFinite(bonus) || bonus < 0.0F
                || foodLevel < 0 || foodLevel > 20) {
            throw new IllegalArgumentException("Invalid saturation inputs");
        }
        return Math.min(foodLevel, current + bonus);
    }
}
