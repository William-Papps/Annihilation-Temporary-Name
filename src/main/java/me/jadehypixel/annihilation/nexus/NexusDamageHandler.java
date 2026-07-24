package me.jadehypixel.annihilation.nexus;

@FunctionalInterface
public interface NexusDamageHandler {
    void afterDamage(NexusDamageContext context);
}
