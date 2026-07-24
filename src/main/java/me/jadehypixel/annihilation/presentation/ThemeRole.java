package me.jadehypixel.annihilation.presentation;

/** Semantic style roles used instead of scattered concrete colors. */
public enum ThemeRole {
    ERROR("error"),
    WARNING("warning"),
    SUCCESS("success"),
    INFO("info"),
    ACCENT("accent"),
    ITEM_NAME("item-name"),
    ITEM_LORE("item-lore"),
    COOLDOWN_READY("cooldown-ready"),
    COOLDOWN_ACTIVE("cooldown-active");

    private final String path;

    ThemeRole(String path) {
        this.path = path;
    }

    String path() {
        return path;
    }
}
