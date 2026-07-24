package me.jadehypixel.annihilation.config;

import me.jadehypixel.annihilation.presentation.MenuDefinitionService;

import java.util.List;

/** Ensures every menu and configured item can be parsed before publication. */
final class MenuConfigurationValidator implements ConfigurationValidator {
    @Override
    public void validate(ConfigurationSnapshot candidate, List<ConfigurationProblem> problems) {
        try {
            new MenuDefinitionService(candidate);
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error("<bundle>", "menus", exception.getMessage()));
        }
    }
}
