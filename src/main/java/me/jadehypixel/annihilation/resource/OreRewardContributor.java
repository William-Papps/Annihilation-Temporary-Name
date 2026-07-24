package me.jadehypixel.annihilation.resource;

import me.jadehypixel.annihilation.classes.ClassEnvironment;

public interface OreRewardContributor {
    OreRewardHandler createOreRewardHandler(ClassEnvironment environment);
}
