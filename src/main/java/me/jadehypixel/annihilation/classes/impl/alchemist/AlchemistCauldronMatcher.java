package me.jadehypixel.annihilation.classes.impl.alchemist;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class AlchemistCauldronMatcher {
    private AlchemistCauldronMatcher() {
    }

    static Optional<Match> find(List<ItemStack> items) {
        List<ItemStack> checked = List.copyOf(Objects.requireNonNull(items, "items"));
        for (int potionIndex = 0; potionIndex < checked.size(); potionIndex++) {
            Optional<AlchemistPotionRecipe> recipe =
                    AlchemistPotionRecipe.fromDustedPotion(checked.get(potionIndex));
            if (recipe.isEmpty()) {
                continue;
            }
            int ingredientIndex = firstMaterial(checked, recipe.get().ingredient(), potionIndex);
            if (ingredientIndex < 0) {
                continue;
            }
            int gunpowderIndex = firstMaterial(
                    checked, Material.GUNPOWDER, potionIndex, ingredientIndex);
            return Optional.of(new Match(
                    recipe.get(), potionIndex, ingredientIndex,
                    gunpowderIndex < 0 ? Optional.empty() : Optional.of(gunpowderIndex)));
        }
        return Optional.empty();
    }

    private static int firstMaterial(List<ItemStack> items, Material material, int... excluded) {
        outer:
        for (int index = 0; index < items.size(); index++) {
            for (int excludedIndex : excluded) {
                if (index == excludedIndex) {
                    continue outer;
                }
            }
            ItemStack item = items.get(index);
            if (item != null && item.getType() == material && item.getAmount() > 0) {
                return index;
            }
        }
        return -1;
    }

    record Match(
            AlchemistPotionRecipe recipe,
            int potionIndex,
            int ingredientIndex,
            Optional<Integer> gunpowderIndex
    ) {
        Match {
            Objects.requireNonNull(recipe, "recipe");
            Objects.requireNonNull(gunpowderIndex, "gunpowderIndex");
            if (potionIndex < 0 || ingredientIndex < 0) {
                throw new IllegalArgumentException("matched indexes cannot be negative");
            }
        }

        boolean splash() {
            return gunpowderIndex.isPresent();
        }
    }
}
