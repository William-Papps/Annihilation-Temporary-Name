package me.jadehypixel.annihilation.classes.item;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** Bukkit-independent base-potion data for a class loadout item. */
public record PotionItemData(String potionTypeKey) {
    private static final Pattern NAMESPACED_KEY =
            Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public PotionItemData {
        potionTypeKey = Objects.requireNonNull(potionTypeKey, "potionTypeKey")
                .trim()
                .toLowerCase(Locale.ROOT);
        if (!NAMESPACED_KEY.matcher(potionTypeKey).matches()) {
            throw new IllegalArgumentException("Invalid potion type key: " + potionTypeKey);
        }
    }
}
