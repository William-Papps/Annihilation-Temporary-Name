package me.jadehypixel.annihilation.config;

import java.util.List;

/** Adds domain or cross-document diagnostics to a candidate bundle. */
@FunctionalInterface
public interface ConfigurationValidator {
    void validate(ConfigurationSnapshot candidate, List<ConfigurationProblem> problems);
}
