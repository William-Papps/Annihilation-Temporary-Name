package me.jadehypixel.annihilation.classes.impl.tinkerer;

import me.jadehypixel.annihilation.classes.item.ClassItemTagger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Moves every supported enchantment from one eligible item into one ordinary book. */
final class TinkererEnchantExtraction {
    private final ClassItemTagger itemTagger;
    private final NamespacedKey autoSmeltKey;
    private final NamespacedKey thorLevelKey;
    private final NamespacedKey replenishLevelKey;

    TinkererEnchantExtraction(Plugin plugin, ClassItemTagger itemTagger) {
        Plugin checkedPlugin = Objects.requireNonNull(plugin, "plugin");
        this.itemTagger = Objects.requireNonNull(itemTagger, "itemTagger");
        autoSmeltKey = new NamespacedKey(checkedPlugin, "auto_smelt");
        thorLevelKey = new NamespacedKey(checkedPlugin, "thor_level");
        replenishLevelKey = new NamespacedKey(checkedPlugin, "replenish_level");
    }

    Optional<Result> extract(ItemStack input) {
        if (!isEligible(input)) {
            return Optional.empty();
        }

        ItemStack stripped = input.clone();
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        EnchantmentStorageMeta bookMeta = (EnchantmentStorageMeta) book.getItemMeta();
        int count = 0;

        for (Map.Entry<Enchantment, Integer> enchantment
                : input.getEnchantments().entrySet()) {
            bookMeta.addStoredEnchant(
                    enchantment.getKey(), enchantment.getValue(), true);
            stripped.removeEnchantment(enchantment.getKey());
            count++;
        }
        book.setItemMeta(bookMeta);

        if (hasByte(input, autoSmeltKey)) {
            applyByteEnchant(book, autoSmeltKey, "Auto Smelt", NamedTextColor.GOLD);
            removeCustomEnchant(stripped, autoSmeltKey, "Auto Smelt");
            count++;
        }
        int thorLevel = integer(input, thorLevelKey);
        if (thorLevel > 0) {
            applyLevelEnchant(book, thorLevelKey, "Thor", thorLevel, NamedTextColor.YELLOW);
            removeCustomEnchant(stripped, thorLevelKey, "Thor ");
            count++;
        }
        int replenishLevel = integer(input, replenishLevelKey);
        if (replenishLevel > 0) {
            applyLevelEnchant(
                    book, replenishLevelKey, "Replenish", replenishLevel, NamedTextColor.GREEN);
            removeCustomEnchant(stripped, replenishLevelKey, "Replenish ");
            count++;
        }

        return count == 0
                ? Optional.empty()
                : Optional.of(new Result(stripped, book, count));
    }

    boolean isEligible(ItemStack item) {
        if (item == null || item.getType().isAir()
                || item.getType().getMaxDurability() <= 0
                || isArmor(item.getType())
                || itemTagger.identify(item).isPresent()
                || !(item.getItemMeta() instanceof Damageable damageable)
                || damageable.getDamage() != 0) {
            return false;
        }
        return !item.getEnchantments().isEmpty()
                || hasByte(item, autoSmeltKey)
                || integer(item, thorLevelKey) > 0
                || integer(item, replenishLevelKey) > 0;
    }

    static boolean isArmor(Material material) {
        String name = Objects.requireNonNull(material, "material").name();
        return name.endsWith("_HELMET")
                || name.endsWith("_CHESTPLATE")
                || name.endsWith("_LEGGINGS")
                || name.endsWith("_BOOTS")
                || material == Material.ELYTRA;
    }

    private static boolean hasByte(ItemStack item, NamespacedKey key) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        Byte value = item.getItemMeta().getPersistentDataContainer()
                .get(key, PersistentDataType.BYTE);
        return value != null && value == (byte) 1;
    }

    private static int integer(ItemStack item, NamespacedKey key) {
        if (item == null || !item.hasItemMeta()) {
            return 0;
        }
        Integer value = item.getItemMeta().getPersistentDataContainer()
                .get(key, PersistentDataType.INTEGER);
        return value == null ? 0 : Math.max(0, value);
    }

    private static void applyByteEnchant(
            ItemStack item,
            NamespacedKey key,
            String name,
            NamedTextColor color
    ) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        appendLore(meta, name, color);
        item.setItemMeta(meta);
    }

    private static void applyLevelEnchant(
            ItemStack item,
            NamespacedKey key,
            String name,
            int level,
            NamedTextColor color
    ) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, level);
        appendLore(meta, name + " " + roman(level), color);
        item.setItemMeta(meta);
    }

    private static void appendLore(ItemMeta meta, String text, NamedTextColor color) {
        List<Component> lore = meta.lore() == null
                ? new ArrayList<>()
                : new ArrayList<>(meta.lore());
        lore.add(Component.text(text, color).decoration(TextDecoration.ITALIC, false));
        meta.lore(lore);
    }

    private static void removeCustomEnchant(
            ItemStack item,
            NamespacedKey key,
            String loreText
    ) {
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.remove(key);
        List<Component> lore = meta.lore() == null
                ? new ArrayList<>()
                : new ArrayList<>(meta.lore());
        lore.removeIf(component -> component.toString().contains(loreText));
        meta.lore(lore.isEmpty() ? null : lore);
        item.setItemMeta(meta);
    }

    private static String roman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> Integer.toString(level);
        };
    }

    record Result(ItemStack strippedItem, ItemStack enchantedBook, int enchantmentCount) {
        Result {
            strippedItem = Objects.requireNonNull(strippedItem, "strippedItem").clone();
            enchantedBook = Objects.requireNonNull(enchantedBook, "enchantedBook").clone();
            if (enchantmentCount <= 0) {
                throw new IllegalArgumentException("An extraction must contain an enchantment");
            }
        }

        @Override
        public ItemStack strippedItem() {
            return strippedItem.clone();
        }

        @Override
        public ItemStack enchantedBook() {
            return enchantedBook.clone();
        }
    }
}
