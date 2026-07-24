package me.jadehypixel.annihilation.classes.item;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;

public final class ClassItemFactory {
    private final ClassItemTagger tagger;
    private final UnaryOperator<ItemStack> decorator;

    public ClassItemFactory(ClassItemTagger tagger) {
        this(tagger, UnaryOperator.identity());
    }

    public ClassItemFactory(ClassItemTagger tagger, UnaryOperator<ItemStack> decorator) {
        this.tagger = Objects.requireNonNull(tagger, "tagger");
        this.decorator = Objects.requireNonNull(decorator, "decorator");
    }

    public ItemStack create(ClassItemDefinition definition) {
        ClassItemDefinition checked = Objects.requireNonNull(definition, "definition");
        Material material = Material.matchMaterial(checked.materialKey());
        if (material == null || material.isAir()) {
            throw new IllegalArgumentException("Unknown item material: " + checked.materialKey());
        }

        ItemStack item = new ItemStack(material, checked.amount());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            throw new IllegalArgumentException("Material has no item metadata: " + material);
        }
        meta.displayName(Component.text(checked.displayName(), NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false));
        if (!checked.lore().isEmpty()) {
            List<? extends Component> lore = checked.lore().stream()
                    .map(line -> Component.text(line, NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false))
                    .toList();
            meta.lore(lore);
        }
        meta.setUnbreakable(checked.unbreakable());
        checked.enchantments().forEach((key, level) -> {
            NamespacedKey namespacedKey = NamespacedKey.fromString(key);
            Enchantment enchantment = namespacedKey == null ? null
                    : RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(namespacedKey);
            if (enchantment == null) {
                throw new IllegalArgumentException("Unknown enchantment: " + key);
            }
            meta.addEnchant(enchantment, level, true);
        });
        checked.potion().ifPresent(potion -> applyPotion(meta, potion));
        item.setItemMeta(meta);
        ItemStack tagged = tagger.tag(item, checked.id());
        return decorate(tagged);
    }

    public ItemStack decorate(ItemStack item) {
        return Objects.requireNonNull(
                decorator.apply(Objects.requireNonNull(item, "item")),
                "decorated item");
    }

    private static void applyPotion(ItemMeta meta, PotionItemData potion) {
        if (!(meta instanceof PotionMeta potionMeta)) {
            throw new IllegalArgumentException("Potion data requires potion item metadata");
        }
        PotionType potionType = java.util.Arrays.stream(PotionType.values())
                .filter(type -> type.getKey().toString().equals(potion.potionTypeKey()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown potion type: " + potion.potionTypeKey()));
        potionMeta.setBasePotionType(potionType);
    }
}
