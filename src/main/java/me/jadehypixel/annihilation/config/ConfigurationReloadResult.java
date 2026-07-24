package me.jadehypixel.annihilation.config;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Outcome of an initial load or atomic reload attempt. */
public record ConfigurationReloadResult(
        boolean successful,
        long activeRevision,
        List<ConfigurationProblem> problems,
        Set<ReloadCategory> changedCategories) {

    public ConfigurationReloadResult {
        problems = List.copyOf(problems);
        changedCategories = changedCategories.isEmpty()
                ? Collections.emptySet()
                : Collections.unmodifiableSet(EnumSet.copyOf(changedCategories));
    }

    public boolean hasErrors() {
        return problems.stream().anyMatch(problem -> problem.severity() == ConfigurationProblem.Severity.ERROR);
    }
}
