package me.jadehypixel.annihilation.classes.config;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;

public final class BukkitConfigurationSource implements ConfigurationSource {
    private final ConfigurationSection configuration;

    public BukkitConfigurationSource(ConfigurationSection configuration) {
        this.configuration = Objects.requireNonNull(configuration, "configuration");
    }

    @Override
    public Object get(String path) {
        return configuration.get(path);
    }
}
