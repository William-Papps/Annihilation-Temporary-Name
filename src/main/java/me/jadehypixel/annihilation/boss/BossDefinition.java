package me.jadehypixel.annihilation.boss;

import org.bukkit.entity.EntityType;

import java.util.Objects;

public record BossDefinition(
        BossType type,
        boolean enabled,
        int selectionWeight,
        EntityType entityType,
        double maximumHealth
) {
    public BossDefinition {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(entityType, "entityType");
        if (!entityType.isAlive()) {
            throw new IllegalArgumentException("Boss entity must be living");
        }
        if (selectionWeight <= 0) {
            throw new IllegalArgumentException("Boss weight must be positive");
        }
        if (!Double.isFinite(maximumHealth) || maximumHealth <= 0.0D) {
            throw new IllegalArgumentException("Boss health must be positive");
        }
    }
}
