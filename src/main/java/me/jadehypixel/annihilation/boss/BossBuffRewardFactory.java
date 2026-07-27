package me.jadehypixel.annihilation.boss;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Objects;

/** Replaceable provider for the temporary team-wide Boss Buff item. */
public final class BossBuffRewardFactory {
    private final NamespacedKey itemKey;
    private final NamespacedKey typeKey;
    private final NamespacedKey entryKey;

    public BossBuffRewardFactory(
            NamespacedKey itemKey,
            NamespacedKey typeKey,
            NamespacedKey entryKey
    ) {
        this.itemKey = Objects.requireNonNull(itemKey, "itemKey");
        this.typeKey = Objects.requireNonNull(typeKey, "typeKey");
        this.entryKey = Objects.requireNonNull(entryKey, "entryKey");
    }

    public ItemStack placeholder(BossType type) {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Boss Buff", NamedTextColor.GOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("Defeated Boss: " + type.displayName(),
                                NamedTextColor.LIGHT_PURPLE)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Placeholder reward", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Boss Buff effects will be configured later",
                                NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.ITALIC, false)));
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, type.name());
        meta.getPersistentDataContainer().set(
                entryKey, PersistentDataType.STRING, "placeholder");
        item.setItemMeta(meta);
        return item;
    }
}
