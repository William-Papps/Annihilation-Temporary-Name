package me.jadehypixel.annihilation.classes;

import me.jadehypixel.annihilation.classes.unlock.UnlockRequirement;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Immutable player-facing and administrative information for one class.
 */
public record ClassMetadata(
        ClassId id,
        String displayName,
        String iconKey,
        String shortDescription,
        List<String> description,
        UnlockRequirement unlockRequirement,
        List<ClassSource> sources
) {
    private static final Pattern NAMESPACED_KEY =
            Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public ClassMetadata {
        id = Objects.requireNonNull(id, "id");
        displayName = requireText(displayName, "displayName");
        iconKey = requireText(iconKey, "iconKey").toLowerCase(Locale.ROOT);
        if (!NAMESPACED_KEY.matcher(iconKey).matches()) {
            throw new IllegalArgumentException("Invalid namespaced icon key: " + iconKey);
        }
        shortDescription = requireText(shortDescription, "shortDescription");
        description = List.copyOf(Objects.requireNonNull(description, "description"));
        if (description.isEmpty() || description.stream().anyMatch(line -> line == null || line.isBlank())) {
            throw new IllegalArgumentException("description must contain non-blank lines");
        }
        unlockRequirement = Objects.requireNonNull(unlockRequirement, "unlockRequirement");
        sources = List.copyOf(Objects.requireNonNull(sources, "sources"));
        if (sources.isEmpty()) {
            throw new IllegalArgumentException("At least one official source is required");
        }
    }

    private static String requireText(String value, String field) {
        String checked = Objects.requireNonNull(value, field).trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(field + " cannot be blank");
        }
        return checked;
    }
}
