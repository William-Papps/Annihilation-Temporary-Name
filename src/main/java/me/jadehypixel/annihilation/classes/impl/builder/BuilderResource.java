package me.jadehypixel.annihilation.classes.impl.builder;

import org.bukkit.Material;

enum BuilderResource {
    OAK_PLANKS("oak-planks", Material.OAK_PLANKS, 70),
    DIRT("dirt", Material.DIRT, 60),
    STONE("stone", Material.STONE, 50),
    BRICKS("bricks", Material.BRICKS, 40),
    WOOL("wool", Material.WHITE_WOOL, 30),
    GLASS("glass", Material.GLASS, 20),
    SPRUCE_STAIRS("spruce-stairs", Material.SPRUCE_STAIRS, 20),
    SPRUCE_FENCE("spruce-fence", Material.SPRUCE_FENCE, 10),
    IRON_BARS("iron-bars", Material.IRON_BARS, 10),
    TORCH("torch", Material.TORCH, 5);

    private final String configKey;
    private final Material material;
    private final int officialMaximum;

    BuilderResource(String configKey, Material material, int officialMaximum) {
        this.configKey = configKey;
        this.material = material;
        this.officialMaximum = officialMaximum;
    }

    String configKey() {
        return configKey;
    }

    Material material() {
        return material;
    }

    int officialMaximum() {
        return officialMaximum;
    }
}
