package me.jadehypixel.annihilation.config;

import java.util.Objects;

/** One precise configuration diagnostic suitable for logs and admin commands. */
public record ConfigurationProblem(
        Severity severity,
        String file,
        String path,
        String message) {

    public ConfigurationProblem {
        Objects.requireNonNull(severity, "severity");
        file = requireText(file, "file");
        path = path == null || path.isBlank() ? "<root>" : path;
        message = requireText(message, "message");
    }

    public static ConfigurationProblem error(String file, String path, String message) {
        return new ConfigurationProblem(Severity.ERROR, file, path, message);
    }

    public static ConfigurationProblem warning(String file, String path, String message) {
        return new ConfigurationProblem(Severity.WARNING, file, path, message);
    }

    public String formatted() {
        return severity + " " + file + ":" + path + " - " + message;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    public enum Severity {
        WARNING,
        ERROR
    }
}
