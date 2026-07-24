package me.jadehypixel.annihilation.config;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Immutable merged values for one configuration file. */
public final class ConfigurationDocument {
    private final ConfigurationFileSpec spec;
    private final Map<String, Object> values;

    public ConfigurationDocument(ConfigurationFileSpec spec, Map<String, Object> values) {
        this.spec = Objects.requireNonNull(spec, "spec");
        this.values = immutableMap(Objects.requireNonNull(values, "values"));
    }

    public ConfigurationFileSpec spec() {
        return spec;
    }

    public Map<String, Object> values() {
        return values;
    }

    public Optional<Object> value(String path) {
        Objects.requireNonNull(path, "path");
        if (path.isEmpty()) {
            return Optional.of(values);
        }
        Object current = values;
        for (String part : path.split("\\.")) {
            if (!(current instanceof Map<?, ?> map) || !map.containsKey(part)) {
                return Optional.empty();
            }
            current = map.get(part);
        }
        return Optional.ofNullable(current);
    }

    public String text(String path) {
        Object value = required(path);
        if (!(value instanceof String text)) {
            throw typeError(path, "text", value);
        }
        return text;
    }

    public boolean bool(String path) {
        Object value = required(path);
        if (!(value instanceof Boolean bool)) {
            throw typeError(path, "boolean", value);
        }
        return bool;
    }

    public int integer(String path) {
        Object value = required(path);
        if (!(value instanceof Number number)) {
            throw typeError(path, "integer", value);
        }
        double decimal = number.doubleValue();
        int integer = number.intValue();
        if (!Double.isFinite(decimal) || Double.compare(decimal, integer) != 0) {
            throw typeError(path, "integer", value);
        }
        return integer;
    }

    public double decimal(String path) {
        Object value = required(path);
        if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
            throw typeError(path, "finite number", value);
        }
        return number.doubleValue();
    }

    @SuppressWarnings("unchecked")
    public List<Object> list(String path) {
        Object value = required(path);
        if (!(value instanceof List<?> list)) {
            throw typeError(path, "list", value);
        }
        return (List<Object>) list;
    }

    private Object required(String path) {
        return value(path).orElseThrow(() -> new IllegalArgumentException(
                "Missing configuration value " + spec.path() + ":" + path));
    }

    private IllegalArgumentException typeError(String path, String expected, Object value) {
        return new IllegalArgumentException("Expected " + expected + " at " + spec.path() + ":" + path
                + " but found " + (value == null ? "null" : value.getClass().getSimpleName()));
    }

    private static Map<String, Object> immutableMap(Map<?, ?> source) {
        Map<String, Object> copy = new LinkedHashMap<>();
        source.forEach((key, value) -> copy.put(String.valueOf(key), immutableValue(value)));
        return Collections.unmodifiableMap(copy);
    }

    private static Object immutableValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            return immutableMap(map);
        }
        if (value instanceof List<?> list) {
            List<Object> copy = new ArrayList<>(list.size());
            list.forEach(element -> copy.add(immutableValue(element)));
            return Collections.unmodifiableList(copy);
        }
        if (value instanceof Collection<?> collection) {
            List<Object> copy = new ArrayList<>(collection.size());
            collection.forEach(element -> copy.add(immutableValue(element)));
            return Collections.unmodifiableList(copy);
        }
        return value;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ConfigurationDocument document
                && spec.equals(document.spec)
                && values.equals(document.values);
    }

    @Override
    public int hashCode() {
        return Objects.hash(spec, values);
    }
}
