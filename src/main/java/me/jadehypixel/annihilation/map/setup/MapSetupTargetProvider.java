package me.jadehypixel.annihilation.map.setup;

import me.jadehypixel.annihilation.map.GameMapDefinition;
import org.bukkit.World;

import java.util.Objects;
import java.util.Optional;

/** Optional map-edit targets outside the currently active match arena. */
public interface MapSetupTargetProvider {
    Optional<Target> target(World world);

    default Optional<Target> target(String id) {
        return Optional.empty();
    }

    Optional<GameMapDefinition> definition(World world);

    default void afterAnchorSaved(Target target) {
    }

    static MapSetupTargetProvider none() {
        return new MapSetupTargetProvider() {
            @Override
            public Optional<Target> target(World world) {
                return Optional.empty();
            }

            @Override
            public Optional<GameMapDefinition> definition(World world) {
                return Optional.empty();
            }
        };
    }

    record Target(
            String id,
            String displayName,
            String relativeMapFile
    ) {
        public Target {
            id = requireText(id, "id");
            displayName = requireText(displayName, "displayName");
            relativeMapFile = requireText(relativeMapFile, "relativeMapFile");
        }

        private static String requireText(String value, String name) {
            String checked = Objects.requireNonNull(value, name).trim();
            if (checked.isEmpty()) {
                throw new IllegalArgumentException(name + " cannot be blank");
            }
            return checked;
        }
    }
}
