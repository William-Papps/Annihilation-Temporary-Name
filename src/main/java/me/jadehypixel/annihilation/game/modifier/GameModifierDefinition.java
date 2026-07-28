package me.jadehypixel.annihilation.game.modifier;

import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.instance.GameCategory;

import java.util.Objects;
import java.util.Set;

/** Immutable registry metadata plus narrow modifier behavior hooks. */
public record GameModifierDefinition(
        GameModifierId id,
        String displayName,
        String description,
        Set<GameCategory> categories,
        boolean enabledByDefault,
        PlayerNexusDamageRule playerNexusDamage,
        boolean phaseFiveBleed
) {
    public GameModifierDefinition {
        Objects.requireNonNull(id, "id");
        displayName = requireText(displayName, "displayName");
        description = requireText(description, "description");
        categories = Set.copyOf(Objects.requireNonNull(
                categories, "categories"));
        if (categories.isEmpty()) {
            throw new IllegalArgumentException(
                    "A modifier needs an applicable category");
        }
        playerNexusDamage = Objects.requireNonNull(
                playerNexusDamage, "playerNexusDamage");
    }

    public int modifyPlayerNexusDamage(GamePhase phase, int baseDamage) {
        if (baseDamage < 0) {
            throw new IllegalArgumentException(
                    "Nexus damage cannot be negative");
        }
        return playerNexusDamage.apply(
                Objects.requireNonNull(phase, "phase"), baseDamage);
    }

    private static String requireText(String value, String name) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
        return checked;
    }

    @FunctionalInterface
    public interface PlayerNexusDamageRule {
        int apply(GamePhase phase, int baseDamage);
    }
}
