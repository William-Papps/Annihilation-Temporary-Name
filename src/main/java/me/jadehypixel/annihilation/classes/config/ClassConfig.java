package me.jadehypixel.annihilation.classes.config;

import me.jadehypixel.annihilation.classes.ClassId;

import java.time.Duration;
import java.util.Objects;

/**
 * Validating, typed view of one `classes.<id>` configuration section.
 */
public final class ClassConfig {
    private final ClassId classId;
    private final ConfigurationSource source;

    public ClassConfig(ClassId classId, ConfigurationSource source) {
        this.classId = Objects.requireNonNull(classId, "classId");
        this.source = Objects.requireNonNull(source, "source");
    }

    public ClassId classId() {
        return classId;
    }

    public int integer(String key, int defaultValue, int minimum, int maximum) {
        validateRange(minimum, maximum, key);
        Object raw = raw(key);
        int value = defaultValue;
        if (raw != null) {
            if (!(raw instanceof Number number)
                    || !Double.isFinite(number.doubleValue())
                    || Math.rint(number.doubleValue()) != number.doubleValue()) {
                throw invalid(key, "must be an integer", raw);
            }
            try {
                value = Math.toIntExact(number.longValue());
            } catch (ArithmeticException outOfRange) {
                throw invalid(key, "is outside the integer range", raw);
            }
        }
        if (value < minimum || value > maximum) {
            throw invalid(key, "must be between " + minimum + " and " + maximum, value);
        }
        return value;
    }

    public double decimal(String key, double defaultValue, double minimum, double maximum) {
        validateRange(minimum, maximum, key);
        Object raw = raw(key);
        double value = defaultValue;
        if (raw != null) {
            if (!(raw instanceof Number number) || !Double.isFinite(number.doubleValue())) {
                throw invalid(key, "must be a finite number", raw);
            }
            value = number.doubleValue();
        }
        if (!Double.isFinite(value) || value < minimum || value > maximum) {
            throw invalid(key, "must be between " + minimum + " and " + maximum, value);
        }
        return value;
    }

    public double probability(String key, double defaultValue) {
        return decimal(key, defaultValue, 0.0D, 1.0D);
    }

    public boolean bool(String key, boolean defaultValue) {
        Object raw = raw(key);
        if (raw == null) {
            return defaultValue;
        }
        if (!(raw instanceof Boolean value)) {
            throw invalid(key, "must be true or false", raw);
        }
        return value;
    }

    public String text(String key, String defaultValue) {
        Object raw = raw(key);
        String value = raw == null ? defaultValue : raw instanceof String string ? string : null;
        if (value == null || value.isBlank()) {
            throw invalid(key, "must be non-blank text", raw);
        }
        return value.trim();
    }

    public Duration seconds(String key, Duration defaultValue, Duration minimum, Duration maximum) {
        Objects.requireNonNull(defaultValue, "defaultValue");
        Objects.requireNonNull(minimum, "minimum");
        Objects.requireNonNull(maximum, "maximum");
        if (minimum.isNegative() || maximum.compareTo(minimum) < 0) {
            throw new IllegalArgumentException("Invalid duration bounds for " + path(key));
        }
        Object raw = raw(key);
        Duration value = defaultValue;
        if (raw != null) {
            if (!(raw instanceof Number number) || !Double.isFinite(number.doubleValue())) {
                throw invalid(key, "must be a finite number of seconds", raw);
            }
            double seconds = number.doubleValue();
            if (seconds < 0.0D) {
                throw invalid(key, "cannot be negative", raw);
            }
            try {
                value = Duration.ofNanos(Math.round(seconds * 1_000_000_000.0D));
            } catch (ArithmeticException overflow) {
                throw invalid(key, "is too large", raw);
            }
        }
        if (value.compareTo(minimum) < 0 || value.compareTo(maximum) > 0) {
            throw invalid(key, "must be between " + minimum + " and " + maximum, value);
        }
        return value;
    }

    private Object raw(String key) {
        return source.get(path(key));
    }

    private String path(String key) {
        String checked = Objects.requireNonNull(key, "key").trim();
        if (checked.isEmpty() || checked.startsWith(".") || checked.endsWith(".") || checked.contains("..")) {
            throw new IllegalArgumentException("Invalid class configuration key: " + key);
        }
        return "classes." + classId.value() + "." + checked;
    }

    private IllegalArgumentException invalid(String key, String message, Object value) {
        return new IllegalArgumentException(path(key) + " " + message + " (was " + value + ")");
    }

    private static void validateRange(double minimum, double maximum, String key) {
        if (!Double.isFinite(minimum) || !Double.isFinite(maximum) || maximum < minimum) {
            throw new IllegalArgumentException("Invalid numeric bounds for " + key);
        }
    }
}
