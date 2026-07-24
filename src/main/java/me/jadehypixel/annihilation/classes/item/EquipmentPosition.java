package me.jadehypixel.annihilation.classes.item;

import java.util.Objects;

public record EquipmentPosition(EquipmentSlot slot) implements LoadoutPosition {
    public EquipmentPosition {
        slot = Objects.requireNonNull(slot, "slot");
    }

    public enum EquipmentSlot {
        HEAD,
        CHEST,
        LEGS,
        FEET,
        OFF_HAND
    }
}
