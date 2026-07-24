package me.jadehypixel.annihilation.classes.impl.wizard;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Owns Inferno's temporary fire without overwriting map resources or later player blocks. */
final class WizardFireBlocks {
    private final ClassEnvironment environment;
    private final Map<BlockPosition, TemporaryFire> fires = new HashMap<>();

    WizardFireBlocks(ClassEnvironment environment) {
        this.environment = Objects.requireNonNull(environment, "environment");
    }

    boolean placeAtFeet(Player target, Duration duration) {
        Player checkedTarget = Objects.requireNonNull(target, "target");
        Duration checkedDuration = Objects.requireNonNull(duration, "duration");
        if (checkedDuration.isNegative() || checkedDuration.isZero()) {
            throw new IllegalArgumentException("fire-block duration must be positive");
        }
        Block block = checkedTarget.getLocation().getBlock();
        BlockPosition position = BlockPosition.from(block.getLocation());
        TemporaryFire existing = fires.get(position);
        if (existing == null && block.getType() != Material.AIR) {
            return false;
        }
        if (existing != null
                && block.getType() != Material.FIRE
                && block.getType() != Material.AIR) {
            forget(position, existing);
            return false;
        }
        if (!block.getRelative(0, -1, 0).getType().isSolid()) {
            return false;
        }

        BlockData original = existing == null ? block.getBlockData().clone() : existing.original;
        if (existing != null && !existing.cleanup.isCancelled()) {
            existing.cleanup.cancel();
        }
        block.setType(Material.FIRE, false);
        ScheduledTask cleanup = environment.scheduler().runLater(
                durationTicks(checkedDuration), () -> remove(position));
        fires.put(position, new TemporaryFire(block, original, cleanup));
        return true;
    }

    void clear() {
        for (BlockPosition position : new ArrayList<>(fires.keySet())) {
            remove(position);
        }
    }

    int size() {
        return fires.size();
    }

    private void remove(BlockPosition position) {
        TemporaryFire fire = fires.remove(position);
        if (fire == null) {
            return;
        }
        if (!fire.cleanup.isCancelled()) {
            fire.cleanup.cancel();
        }
        if (fire.block.getType() == Material.FIRE) {
            fire.block.setBlockData(fire.original, false);
        }
    }

    private void forget(BlockPosition position, TemporaryFire fire) {
        fires.remove(position, fire);
        if (!fire.cleanup.isCancelled()) {
            fire.cleanup.cancel();
        }
    }

    private static long durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        return Math.max(1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L);
    }

    private record TemporaryFire(
            Block block,
            BlockData original,
            ScheduledTask cleanup
    ) {
    }
}
