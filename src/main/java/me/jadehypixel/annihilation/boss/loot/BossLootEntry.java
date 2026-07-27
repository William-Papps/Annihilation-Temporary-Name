package me.jadehypixel.annihilation.boss.loot;

import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.Objects;

public record BossLootEntry(
        String id,
        ItemStack template,
        int weight,
        boolean enabled,
        int minimumPhase,
        Map<String, String> metadata
) {
    public BossLootEntry {
        id = Objects.requireNonNull(id, "id").trim();
        if (!id.matches("[a-z0-9_-]+")) {
            throw new IllegalArgumentException("Invalid boss loot entry ID");
        }
        template = Objects.requireNonNull(template, "template").clone();
        if (weight <= 0) {
            throw new IllegalArgumentException("Boss loot weight must be positive");
        }
        if (minimumPhase < 1 || minimumPhase > 5) {
            throw new IllegalArgumentException("Minimum phase must be 1-5");
        }
        metadata = Map.copyOf(metadata);
    }

    @Override
    public ItemStack template() {
        return template.clone();
    }
}
