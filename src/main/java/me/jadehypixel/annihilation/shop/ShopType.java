package me.jadehypixel.annihilation.shop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import java.util.Locale;
import java.util.Optional;

public enum ShopType {
    WEAPONS("weapons", "Weapons", "Weapon Shop", 54),
    BREWING("brewing", "Brewing", "Brewing Shop", 36);

    private static final TextColor TITLE_COLOR = TextColor.color(0xFFAA00);

    private final String id;
    private final String displayName;
    private final String inventoryTitle;
    private final int inventorySize;

    ShopType(String id, String displayName, String inventoryTitle, int inventorySize) {
        this.id = id;
        this.displayName = displayName;
        this.inventoryTitle = inventoryTitle;
        this.inventorySize = inventorySize;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public String shopDisplayName() {
        return displayName + " Shop";
    }

    public Component inventoryTitle() {
        return Component.text(inventoryTitle, TITLE_COLOR);
    }

    public int inventorySize() {
        return inventorySize;
    }

    public static Optional<ShopType> parse(String value) {
        if (value == null) {
            return Optional.empty();
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "weapon", "weapons" -> Optional.of(WEAPONS);
            case "brewery", "brewing" -> Optional.of(BREWING);
            default -> Optional.empty();
        };
    }
}
