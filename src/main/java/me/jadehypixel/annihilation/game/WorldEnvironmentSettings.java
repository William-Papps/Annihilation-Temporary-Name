package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;

import java.util.Objects;

/** Typed server-wide world restrictions shared by every loaded game world. */
public record WorldEnvironmentSettings(
        boolean netherEnabled,
        boolean endEnabled,
        boolean minecraftAdvancementsEnabled,
        boolean fireSpreadEnabled,
        boolean naturalCreatureSpawningEnabled
) {
    public static WorldEnvironmentSettings from(ConfigurationSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        ConfigurationDocument gameplay = snapshot.require("gameplay.yml");
        String path = "worlds.environment.";
        return new WorldEnvironmentSettings(
                gameplay.bool(path + "nether-enabled"),
                gameplay.bool(path + "end-enabled"),
                gameplay.bool(path + "minecraft-advancements-enabled"),
                gameplay.bool(path + "fire-spread-enabled"),
                gameplay.bool(path + "natural-creature-spawning-enabled"));
    }
}
