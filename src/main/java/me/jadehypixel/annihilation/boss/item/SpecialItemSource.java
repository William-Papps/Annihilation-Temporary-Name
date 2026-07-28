package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.boss.BossType;

import java.util.Optional;

public enum SpecialItemSource {
    BOSS_SHOP("Boss Shop", null, true),
    THE_WITHER("The Wither", BossType.THE_WITHER, true),
    CELARIEL("Celariel", BossType.CELARIEL, true),
    FIRWEN("Firwen", BossType.FIRWEN, true),
    TARUS("Tarus", null, false),
    EASTER_BUNNY("Easter Bunny", null, false);

    private final String displayName;
    private final BossType bossType;
    private final boolean active;

    SpecialItemSource(String displayName, BossType bossType, boolean active) {
        this.displayName = displayName;
        this.bossType = bossType;
        this.active = active;
    }

    public String displayName() {
        return displayName;
    }

    public Optional<BossType> bossType() {
        return Optional.ofNullable(bossType);
    }

    public boolean active() {
        return active;
    }
}
