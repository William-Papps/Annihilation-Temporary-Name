package me.jadehypixel.annihilation.classes.impl.sniper;

enum SniperBowMode {
    NORMAL,
    SNIPER;

    SniperBowMode toggled() {
        return this == NORMAL ? SNIPER : NORMAL;
    }
}
