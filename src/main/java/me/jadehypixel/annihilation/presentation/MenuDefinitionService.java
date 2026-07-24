package me.jadehypixel.annihilation.presentation;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Parses and creates configured inventory menus while Java retains semantic event routing. */
public final class MenuDefinitionService {
    private final Map<String, MenuDefinition> menus;
    private final ConfiguredItemService items;

    public MenuDefinitionService(ConfigurationSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        this.items = new ConfiguredItemService();
        Map<String, MenuDefinition> parsed = new LinkedHashMap<>();
        snapshot.documents().forEach((path, document) -> {
            if (path.startsWith("menus/") && path.endsWith(".yml")) {
                String id = path.substring("menus/".length(), path.length() - ".yml".length());
                parsed.put(id, parse(id, document));
            }
        });
        this.menus = Map.copyOf(parsed);
    }

    public MenuDefinition require(String id) {
        MenuDefinition menu = menus.get(Objects.requireNonNull(id, "id"));
        if (menu == null) {
            throw new IllegalArgumentException("Unknown configured menu: " + id);
        }
        return menu;
    }

    public Inventory create(InventoryHolder holder, String id) {
        MenuDefinition definition = require(id);
        Inventory inventory = Bukkit.createInventory(holder, definition.size(), definition.title());
        definition.entries().values().forEach(entry ->
                inventory.setItem(entry.slot(), items.create(entry.item())));
        return inventory;
    }

    private MenuDefinition parse(String id, ConfigurationDocument document) {
        int rows = document.integer("rows");
        List<Integer> slots = integerList(document.value("content-slots").orElse(List.of()),
                document.spec().path() + ":content-slots");
        Map<String, MenuDefinition.Entry> entries = new LinkedHashMap<>();
        collectEntries("", document.values(), rows * 9, entries, document.spec().path());
        return new MenuDefinition(
                id,
                MiniMessage.miniMessage().deserialize(document.text("title")),
                rows,
                slots,
                entries);
    }

    private void collectEntries(
            String prefix,
            Map<?, ?> values,
            int size,
            Map<String, MenuDefinition.Entry> entries,
            String file) {
        values.forEach((keyValue, value) -> {
            String key = String.valueOf(keyValue);
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            if (!(value instanceof Map<?, ?> child)) {
                return;
            }
            if (child.containsKey("slot") && child.containsKey("material") && child.containsKey("name")) {
                int slot = integer(child.get("slot"), file + ":" + path + ".slot");
                if (slot < 0 || slot >= size) {
                    throw new IllegalArgumentException(file + ":" + path + ".slot is outside menu size " + size);
                }
                if (entries.put(path, new MenuDefinition.Entry(slot, items.parse(child, file + ":" + path))) != null) {
                    throw new IllegalArgumentException(file + " contains duplicate menu entry " + path);
                }
            } else {
                collectEntries(path, child, size, entries, file);
            }
        });
    }

    private static List<Integer> integerList(Object value, String context) {
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException(context + " must be a list");
        }
        List<Integer> result = new ArrayList<>(list.size());
        list.forEach(entry -> result.add(integer(entry, context)));
        return result;
    }

    private static int integer(Object value, String context) {
        if (!(value instanceof Number number)
                || !Double.isFinite(number.doubleValue())
                || Double.compare(number.doubleValue(), number.intValue()) != 0) {
            throw new IllegalArgumentException(context + " must be an integer");
        }
        return number.intValue();
    }
}
