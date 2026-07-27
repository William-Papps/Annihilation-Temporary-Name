package me.jadehypixel.annihilation.map.setup;

/** Editable per-team anchors in a map definition. */
public enum MapAnchorType {
    SPAWN("spawn"),
    DEFENDER_SPAWN("defender-spawn"),
    RIFT_ENEMY_LANDING("rift-enemy-landing"),
    NEXUS("nexus");

    private final String yamlKey;

    MapAnchorType(String yamlKey) {
        this.yamlKey = yamlKey;
    }

    public String yamlKey() {
        return yamlKey;
    }
}
