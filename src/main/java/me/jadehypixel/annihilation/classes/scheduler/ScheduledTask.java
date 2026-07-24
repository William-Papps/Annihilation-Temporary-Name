package me.jadehypixel.annihilation.classes.scheduler;

public interface ScheduledTask {
    void cancel();

    boolean isCancelled();
}
