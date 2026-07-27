package me.jadehypixel.annihilation.shop;

import me.jadehypixel.annihilation.game.GamePhase;
import org.bukkit.Material;

import java.util.Objects;
import java.util.Optional;

public record ShopEntry(
        String id,
        int slot,
        Material displayMaterial,
        String rewardProvider,
        Material rewardMaterial,
        int rewardAmount,
        Material currencyMaterial,
        int currencyAmount,
        GamePhase minimumPhase,
        String singularName,
        String pluralName,
        boolean customRewardName
) {
    public ShopEntry {
        id = requireText(id, "id");
        displayMaterial = Objects.requireNonNull(displayMaterial, "displayMaterial");
        rewardProvider = requireText(rewardProvider, "rewardProvider");
        rewardMaterial = Objects.requireNonNull(rewardMaterial, "rewardMaterial");
        currencyMaterial = Objects.requireNonNull(currencyMaterial, "currencyMaterial");
        singularName = requireText(singularName, "singularName");
        pluralName = requireText(pluralName, "pluralName");
        if (slot < 0) {
            throw new IllegalArgumentException("slot must not be negative");
        }
        if (rewardAmount <= 0) {
            throw new IllegalArgumentException("rewardAmount must be positive");
        }
        if (currencyAmount <= 0) {
            throw new IllegalArgumentException("currencyAmount must be positive");
        }
        if (currencyMaterial != Material.GOLD_INGOT
                && currencyMaterial != Material.DIAMOND) {
            throw new IllegalArgumentException("Unsupported physical currency " + currencyMaterial);
        }
    }

    public Optional<GamePhase> requiredPhase() {
        return Optional.ofNullable(minimumPhase);
    }

    public boolean isAvailable(GamePhase phase) {
        return minimumPhase == null || (phase != null && phase.isAtLeast(minimumPhase));
    }

    public String rewardName() {
        return rewardAmount == 1 ? singularName : pluralName;
    }

    public String currencyName() {
        return materialName(currencyMaterial, currencyAmount);
    }

    public static String materialName(Material material, int amount) {
        return switch (material) {
            case GOLD_INGOT -> amount == 1 ? "Gold Ingot" : "Gold Ingots";
            case DIAMOND -> amount == 1 ? "Diamond" : "Diamonds";
            default -> material.name();
        };
    }

    private static String requireText(String value, String field) {
        String checked = Objects.requireNonNull(value, field).trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return checked;
    }
}
