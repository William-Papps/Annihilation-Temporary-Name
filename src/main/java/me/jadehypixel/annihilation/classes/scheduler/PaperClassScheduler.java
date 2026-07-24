package me.jadehypixel.annihilation.classes.scheduler;

import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Objects;

public final class PaperClassScheduler implements ClassScheduler {
    private final Plugin plugin;

    public PaperClassScheduler(Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public ScheduledTask runLater(long delayTicks, Runnable action) {
        if (delayTicks < 0) {
            throw new IllegalArgumentException("delayTicks cannot be negative");
        }
        BukkitTask task = plugin.getServer().getScheduler().runTaskLater(
                plugin, Objects.requireNonNull(action, "action"), delayTicks);
        return adapt(task);
    }

    @Override
    public ScheduledTask runRepeating(long delayTicks, long periodTicks, Runnable action) {
        if (delayTicks < 0) {
            throw new IllegalArgumentException("delayTicks cannot be negative");
        }
        if (periodTicks <= 0) {
            throw new IllegalArgumentException("periodTicks must be positive");
        }
        BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(
                plugin, Objects.requireNonNull(action, "action"), delayTicks, periodTicks);
        return adapt(task);
    }

    private static ScheduledTask adapt(BukkitTask task) {
        return new ScheduledTask() {
            @Override
            public void cancel() {
                task.cancel();
            }

            @Override
            public boolean isCancelled() {
                return task.isCancelled();
            }
        };
    }
}
