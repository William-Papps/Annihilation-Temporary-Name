package me.jadehypixel.annihilation.resource;

import me.jadehypixel.annihilation.classes.ClassEnvironment;

public interface LogRewardContributor {
    LogRewardHandler createLogRewardHandler(ClassEnvironment environment);
}
