package me.jadehypixel.annihilation.boss.item;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.Optional;
import java.util.UUID;

/** PDC identity boundary; names, materials and lore are never trusted. */
public final class SpecialItemTagger {
    private final NamespacedKey itemIdKey;
    private final NamespacedKey categoryKey;
    private final NamespacedKey instanceKey;
    private final NamespacedKey projectileIdKey;
    private final NamespacedKey projectileOwnerKey;
    private final NamespacedKey projectileMatchKey;

    public SpecialItemTagger(Plugin plugin) {
        itemIdKey = new NamespacedKey(plugin, "special_item_id");
        categoryKey = new NamespacedKey(plugin, "special_item_category");
        instanceKey = new NamespacedKey(plugin, "special_item_instance_id");
        projectileIdKey = new NamespacedKey(plugin, "custom_projectile_id");
        projectileOwnerKey = new NamespacedKey(plugin, "projectile_owner");
        projectileMatchKey = new NamespacedKey(plugin, "projectile_match_id");
    }

    public ItemStack tag(ItemStack source, SpecialItemId id, SpecialItemCategory category) {
        ItemStack item = source.clone();
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.set(itemIdKey, PersistentDataType.STRING, id.id());
        data.set(categoryKey, PersistentDataType.STRING, category.name());
        data.set(instanceKey, PersistentDataType.STRING, UUID.randomUUID().toString());
        item.setItemMeta(meta);
        return item;
    }

    public Optional<SpecialItemId> identify(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return Optional.empty();
        }
        return SpecialItemId.parse(item.getItemMeta().getPersistentDataContainer()
                .get(itemIdKey, PersistentDataType.STRING));
    }

    public boolean is(ItemStack item, SpecialItemId id) {
        return identify(item).filter(id::equals).isPresent();
    }

    public void tagProjectile(Entity entity, String projectileId, UUID owner, String matchId) {
        PersistentDataContainer data = entity.getPersistentDataContainer();
        data.set(projectileIdKey, PersistentDataType.STRING, projectileId);
        data.set(projectileOwnerKey, PersistentDataType.STRING, owner.toString());
        data.set(projectileMatchKey, PersistentDataType.STRING, matchId);
    }

    public Optional<String> projectileId(Entity entity) {
        return Optional.ofNullable(entity.getPersistentDataContainer()
                .get(projectileIdKey, PersistentDataType.STRING));
    }

    public Optional<UUID> projectileOwner(Entity entity) {
        String value = entity.getPersistentDataContainer()
                .get(projectileOwnerKey, PersistentDataType.STRING);
        try {
            return value == null ? Optional.empty() : Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }
}
