package me.jadehypixel.annihilation.config;

import java.util.List;

/** Standard validators applied to every operator configuration candidate. */
public final class ConfigurationValidators {
    private ConfigurationValidators() {
    }

    public static List<ConfigurationValidator> standard() {
        return List.of(
                new StandardConfigurationValidator(),
                new ClassSettingsConfigurationValidator(),
                new MenuConfigurationValidator(),
                new MessageConfigurationValidator());
    }
}
