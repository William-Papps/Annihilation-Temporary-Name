package me.jadehypixel.annihilation.classes.scheduler;

public interface ClassScheduler {
    ScheduledTask runLater(long delayTicks, Runnable action);

    ScheduledTask runRepeating(long delayTicks, long periodTicks, Runnable action);
}
