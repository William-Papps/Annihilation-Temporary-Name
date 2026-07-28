package me.jadehypixel.annihilation.map;

import java.util.Objects;

/** Immutable source definition from which disposable match worlds are created. */
public record MapTemplate(
        String id,
        String displayName,
        String archiveResource,
        GameMapDefinition definition,
        boolean enabled
) {
    public MapTemplate {
        id = requireId(id);
        displayName = requireText(displayName, "displayName");
        archiveResource = requireArchive(archiveResource);
        definition = Objects.requireNonNull(definition, "definition");
        if (!id.equals(definition.id())) {
            throw new IllegalArgumentException(
                    "Template ID " + id + " does not match map definition "
                            + definition.id());
        }
        if (!displayName.equals(definition.displayName())) {
            throw new IllegalArgumentException(
                    "Template display name does not match its map definition");
        }
    }

    public GameMapDefinition definitionForWorld(String worldId) {
        return definition.inWorld(worldId);
    }

    private static String requireId(String value) {
        String checked = requireText(value, "id");
        if (!checked.matches("[a-z0-9_-]+")) {
            throw new IllegalArgumentException(
                    "Map template ID must use lower-case letters, digits, _ or -");
        }
        return checked;
    }

    private static String requireArchive(String value) {
        String checked = requireText(value, "archiveResource");
        if (checked.startsWith("/")
                || checked.contains("..")
                || checked.contains("\\")
                || !checked.endsWith(".zip")) {
            throw new IllegalArgumentException(
                    "Map template archive must be a safe relative .zip path");
        }
        return checked;
    }

    private static String requireText(String value, String name) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
        return checked;
    }
}
