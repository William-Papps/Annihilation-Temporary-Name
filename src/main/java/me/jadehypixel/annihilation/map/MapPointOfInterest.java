package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/** A stable, optionally team-owned map feature anchor. */
public record MapPointOfInterest(
        String id,
        MapPointOfInterestType type,
        MapPoint location,
        Optional<TeamId> owner
) {
    public MapPointOfInterest {
        id = normalizeId(id);
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(location, "location");
        owner = Objects.requireNonNull(owner, "owner");
    }

    public static MapPointOfInterest neutral(
            String id,
            MapPointOfInterestType type,
            MapPoint location
    ) {
        return new MapPointOfInterest(id, type, location, Optional.empty());
    }

    public static MapPointOfInterest owned(
            String id,
            MapPointOfInterestType type,
            MapPoint location,
            TeamId owner
    ) {
        return new MapPointOfInterest(id, type, location, Optional.of(
                Objects.requireNonNull(owner, "owner")));
    }

    private static String normalizeId(String value) {
        String normalized = Objects.requireNonNull(value, "id")
                .trim()
                .toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || !normalized.matches("[a-z0-9_-]+")) {
            throw new IllegalArgumentException(
                    "Map point-of-interest ID must use lower-case letters, digits, '_' or '-'");
        }
        return normalized;
    }
}
