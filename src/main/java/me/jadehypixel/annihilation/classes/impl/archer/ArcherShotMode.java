package me.jadehypixel.annihilation.classes.impl.archer;

enum ArcherShotMode {
    NONE,
    RAIN_OF_ARROWS,
    POISON_SHOT;

    ArcherShotMode next() {
        return switch (this) {
            case NONE -> RAIN_OF_ARROWS;
            case RAIN_OF_ARROWS -> POISON_SHOT;
            case POISON_SHOT -> NONE;
        };
    }
}
