package me.jadehypixel.annihilation.presentation;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Parses and creates Bukkit items from validated configuration values. */
public final class ConfiguredItemService {
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public ConfiguredItemDefinition parse(Map<?, ?> values, String context) {
        Objects.requireNonNull(values, "values");
        String materialKey = text(values, "material", context);
        Material material = Material.matchMaterial(materialKey);
        if (material == null) {
            throw new IllegalArgumentException(context + ".material is not a registered material: " + materialKey);
        }
        int amount = integer(valueOr(values, "amount", 1), context + ".amount");
        String name = text(values, "name", context);
        List<Component> lore = components(values.get("lore"), context + ".lore");
        Map<Enchantment, Integer> enchantments = enchantments(values.get("enchantments"), context);
        boolean unbreakable = bool(valueOr(values, "unbreakable", false), context + ".unbreakable");
        Integer model = values.containsKey("custom-model-data")
                ? integer(values.get("custom-model-data"), context + ".custom-model-data") : null;
        boolean glint = bool(valueOr(values, "glint", false), context + ".glint");
        boolean hideTooltip = bool(valueOr(values, "hide-tooltip", false), context + ".hide-tooltip");
        List<ItemFlag> flags = flags(values.get("flags"), context);
        String action = values.containsKey("action") ? text(values, "action", context) : "none";
        return new ConfiguredItemDefinition(
                material,
                amount,
                miniMessage.deserialize(name),
                lore,
                enchantments,
                unbreakable,
                model,
                glint,
                hideTooltip,
                flags,
                action);
    }

    public ItemStack create(ConfiguredItemDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        ItemStack item = new ItemStack(definition.material(), definition.amount());
        ItemMeta meta = item.getItemMeta();
        meta.displayName(definition.displayName());
        meta.lore(definition.lore());
        meta.setUnbreakable(definition.unbreakable());
        if (definition.customModelData() != null) {
            var modelData = meta.getCustomModelDataComponent();
            modelData.setFloats(List.of(definition.customModelData().floatValue()));
            meta.setCustomModelDataComponent(modelData);
        }
        if (definition.hideTooltip()) {
            meta.setHideTooltip(true);
        }
        if (!definition.flags().isEmpty()) {
            meta.addItemFlags(definition.flags().toArray(ItemFlag[]::new));
        }
        definition.enchantments().forEach((enchantment, level) ->
                meta.addEnchant(enchantment, level, true));
        if (definition.glint() && definition.enchantments().isEmpty()) {
            meta.setEnchantmentGlintOverride(true);
        }
        item.setItemMeta(meta);
        return item;
    }

    private List<Component> components(Object value, String context) {
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException(context + " must be a list");
        }
        List<Component> components = new ArrayList<>(list.size());
        for (Object line : list) {
            if (!(line instanceof String text)) {
                throw new IllegalArgumentException(context + " entries must be text");
            }
            components.add(miniMessage.deserialize(text));
        }
        return components;
    }

    @SuppressWarnings({"deprecation", "removal"})
    private static Map<Enchantment, Integer> enchantments(Object value, String context) {
        if (value == null) {
            return Map.of();
        }
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException(context + ".enchantments must be a section");
        }
        Map<Enchantment, Integer> enchantments = new LinkedHashMap<>();
        map.forEach((keyValue, levelValue) -> {
            String keyText = String.valueOf(keyValue);
            NamespacedKey key = NamespacedKey.fromString(keyText);
            Enchantment enchantment = key == null ? null : Registry.ENCHANTMENT.get(key);
            if (enchantment == null) {
                throw new IllegalArgumentException(context + ".enchantments has unknown key " + keyText);
            }
            enchantments.put(enchantment, integer(levelValue, context + ".enchantments." + keyText));
        });
        return enchantments;
    }

    private static List<ItemFlag> flags(Object value, String context) {
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException(context + ".flags must be a list");
        }
        List<ItemFlag> flags = new ArrayList<>();
        for (Object flagValue : list) {
            try {
                flags.add(ItemFlag.valueOf(String.valueOf(flagValue).toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException(context + ".flags contains unknown flag " + flagValue, exception);
            }
        }
        return flags;
    }

    private static String text(Map<?, ?> values, String key, String context) {
        Object value = values.get(key);
        if (!(value instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException(context + "." + key + " must be nonblank text");
        }
        return text;
    }

    private static Object valueOr(Map<?, ?> values, String key, Object fallback) {
        return values.containsKey(key) ? values.get(key) : fallback;
    }

    private static int integer(Object value, String context) {
        if (!(value instanceof Number number)
                || !Double.isFinite(number.doubleValue())
                || Double.compare(number.doubleValue(), number.intValue()) != 0) {
            throw new IllegalArgumentException(context + " must be an integer");
        }
        return number.intValue();
    }

    private static boolean bool(Object value, String context) {
        if (!(value instanceof Boolean bool)) {
            throw new IllegalArgumentException(context + " must be a boolean");
        }
        return bool;
    }
}
