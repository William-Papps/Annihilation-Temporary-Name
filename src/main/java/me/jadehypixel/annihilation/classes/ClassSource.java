package me.jadehypixel.annihilation.classes;

import java.net.URI;
import java.util.Objects;

/**
 * Source attached to class metadata so implemented mechanics remain auditable.
 */
public record ClassSource(String label, URI uri) {
    public ClassSource {
        label = requireText(label, "label");
        uri = Objects.requireNonNull(uri, "uri");
        String scheme = uri.getScheme();
        if (!("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("Class source must use HTTP(S): " + uri);
        }
    }

    public static ClassSource of(String label, String uri) {
        return new ClassSource(label, URI.create(uri));
    }

    private static String requireText(String value, String field) {
        String checked = Objects.requireNonNull(value, field).trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(field + " cannot be blank");
        }
        return checked;
    }
}
