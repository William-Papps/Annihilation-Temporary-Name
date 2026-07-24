package me.jadehypixel.annihilation.classes.item;

import me.jadehypixel.annihilation.classes.ClassId;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

public record ClassItemId(ClassId classId, String itemId) {
    private static final Pattern VALID_ITEM_ID = Pattern.compile("[a-z][a-z0-9]*(?:_[a-z0-9]+)*");

    public ClassItemId {
        classId = Objects.requireNonNull(classId, "classId");
        itemId = Objects.requireNonNull(itemId, "itemId").trim().toLowerCase(Locale.ROOT);
        if (!VALID_ITEM_ID.matcher(itemId).matches()) {
            throw new IllegalArgumentException("Invalid class item id: " + itemId);
        }
    }

    public static ClassItemId of(ClassId classId, String itemId) {
        return new ClassItemId(classId, itemId);
    }
}
