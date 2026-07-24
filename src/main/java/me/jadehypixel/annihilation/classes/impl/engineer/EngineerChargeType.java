package me.jadehypixel.annihilation.classes.impl.engineer;

enum EngineerChargeType {
    DYNAMITE("Dynamite"),
    C4("C4"),
    NUKE("Nuke");

    private final String displayName;

    EngineerChargeType(String displayName) {
        this.displayName = displayName;
    }

    String displayName() {
        return displayName;
    }

    EngineerChargeType next() {
        EngineerChargeType[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
