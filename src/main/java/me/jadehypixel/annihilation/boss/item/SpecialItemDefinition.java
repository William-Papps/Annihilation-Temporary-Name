package me.jadehypixel.annihilation.boss.item;

import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;

public record SpecialItemDefinition(
        SpecialItemId id,
        String displayName,
        SpecialItemCategory category,
        SpecialItemSource source,
        OptionalInt shopSlot,
        OptionalInt catalogueSlot,
        List<String> abilityLore,
        String cooldownLore,
        String durabilityLore
) {
    public SpecialItemDefinition {
        id = Objects.requireNonNull(id, "id");
        displayName = Objects.requireNonNull(displayName, "displayName");
        category = Objects.requireNonNull(category, "category");
        source = Objects.requireNonNull(source, "source");
        shopSlot = Objects.requireNonNull(shopSlot, "shopSlot");
        catalogueSlot = Objects.requireNonNull(catalogueSlot, "catalogueSlot");
        abilityLore = List.copyOf(abilityLore);
        cooldownLore = Objects.requireNonNull(cooldownLore, "cooldownLore");
        durabilityLore = Objects.requireNonNull(durabilityLore, "durabilityLore");
    }
}
