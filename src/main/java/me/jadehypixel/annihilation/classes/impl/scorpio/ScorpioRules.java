package me.jadehypixel.annihilation.classes.impl.scorpio;

import org.bukkit.util.Vector;

final class ScorpioRules {
    private ScorpioRules() {
    }

    static EnemyHookProgress successfulEnemyHook(
            int completedSuccesses,
            int successesBeforeWeakness
    ) {
        if (completedSuccesses < 0 || successesBeforeWeakness <= 0) {
            throw new IllegalArgumentException("Hook progress values are outside their valid range");
        }
        if (completedSuccesses >= successesBeforeWeakness) {
            return new EnemyHookProgress(0, true);
        }
        return new EnemyHookProgress(completedSuccesses + 1, false);
    }

    static Vector horizontalLaunch(Vector from, Vector to, double speed) {
        if (!Double.isFinite(speed) || speed < 0.0D) {
            throw new IllegalArgumentException("speed must be finite and non-negative");
        }
        Vector direction = to.clone().subtract(from).setY(0.0D);
        if (direction.lengthSquared() == 0.0D || speed == 0.0D) {
            return new Vector();
        }
        return direction.normalize().multiply(speed);
    }

    record EnemyHookProgress(int completedSuccesses, boolean appliesWeakness) {
    }
}
