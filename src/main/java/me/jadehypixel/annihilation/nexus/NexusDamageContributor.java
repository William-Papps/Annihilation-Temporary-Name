package me.jadehypixel.annihilation.nexus;

import me.jadehypixel.annihilation.classes.ClassEnvironment;

public interface NexusDamageContributor {
    NexusDamageHandler createNexusDamageHandler(ClassEnvironment environment);
}
