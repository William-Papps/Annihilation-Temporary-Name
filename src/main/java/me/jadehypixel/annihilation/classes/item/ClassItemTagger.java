package me.jadehypixel.annihilation.classes.item;

import me.jadehypixel.annihilation.classes.ClassId;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Paper adapter that makes ability items distinguishable from ordinary materials.
 */
public final class ClassItemTagger {
    private final NamespacedKey classIdKey;
    private final NamespacedKey itemIdKey;
    private final NamespacedKey instanceIdKey;

    public ClassItemTagger(Plugin plugin) {
        Objects.requireNonNull(plugin, "plugin");
        classIdKey = new NamespacedKey(plugin, "class_id");
        itemIdKey = new NamespacedKey(plugin, "class_item_id");
        instanceIdKey = new NamespacedKey(plugin, "class_item_instance");
    }

    public ItemStack tag(ItemStack itemStack, ClassItemId id) {
        ItemStack checkedItem = Objects.requireNonNull(itemStack, "itemStack");
        ClassItemId checkedId = Objects.requireNonNull(id, "id");
        ItemMeta meta = checkedItem.getItemMeta();
        if (meta == null) {
            throw new IllegalArgumentException("Item does not support metadata: " + checkedItem.getType());
        }
        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.set(classIdKey, PersistentDataType.STRING, checkedId.classId().value());
        data.set(itemIdKey, PersistentDataType.STRING, checkedId.itemId());
        // Each generated class item is intentionally unique. This prevents two ability items
        // with identical material/meta from merging and losing their independent identity.
        data.set(instanceIdKey, PersistentDataType.STRING, UUID.randomUUID().toString());
        checkedItem.setItemMeta(meta);
        return checkedItem;
    }

    public Optional<ClassItemId> identify(ItemStack itemStack) {
        if (itemStack == null || itemStack.getType().isAir() || !itemStack.hasItemMeta()) {
            return Optional.empty();
        }
        PersistentDataContainer data = itemStack.getItemMeta().getPersistentDataContainer();
        String classId = data.get(classIdKey, PersistentDataType.STRING);
        String itemId = data.get(itemIdKey, PersistentDataType.STRING);
        if (classId == null || itemId == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(ClassItemId.of(ClassId.of(classId), itemId));
        } catch (IllegalArgumentException invalidStoredId) {
            return Optional.empty();
        }
    }

    public boolean is(ItemStack itemStack, ClassItemId expected) {
        return identify(itemStack).filter(expected::equals).isPresent();
    }
}
