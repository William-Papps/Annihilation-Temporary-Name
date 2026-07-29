package me.jadehypixel.annihilation.combat.logout;

import me.jadehypixel.annihilation.game.rejoin.GameRejoinSession;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Creates, marks, locates and removes the non-authoritative body entity. */
final class CombatLogoutBodyManager {
    private final Plugin plugin;
    private final NamespacedKey bodyKey;
    private final NamespacedKey playerKey;
    private final NamespacedKey gameKey;
    private final NamespacedKey sessionKey;
    private final NamespacedKey teamKey;
    private final NamespacedKey expiryKey;
    private final Map<ChunkKey, Integer> retainedChunks =
            new HashMap<>();
    private final Map<UUID, ChunkKey> bodyChunks =
            new HashMap<>();

    CombatLogoutBodyManager(Plugin plugin) {
        this.plugin = java.util.Objects.requireNonNull(
                plugin, "plugin");
        bodyKey = new NamespacedKey(plugin, "combat_logout_body");
        playerKey = new NamespacedKey(plugin, "player_uuid");
        gameKey = new NamespacedKey(plugin, "game_instance_id");
        sessionKey = new NamespacedKey(plugin, "logout_session_id");
        teamKey = new NamespacedKey(plugin, "team_id");
        expiryKey = new NamespacedKey(plugin, "expiry");
    }

    Zombie spawn(
            Player player,
            GameRejoinSession rejoin,
            UUID logoutId,
            Instant createdAt,
            Duration lifetime
    ) {
        Instant expiresAt = createdAt.plus(lifetime);
        Zombie body = player.getWorld().spawn(
                player.getLocation(),
                Zombie.class,
                zombie -> configure(
                        zombie,
                        player,
                        rejoin,
                        logoutId,
                        expiresAt));
        retain(body);
        return body;
    }

    Optional<LivingEntity> find(UUID bodyId) {
        Entity entity = Bukkit.getEntity(bodyId);
        return entity instanceof LivingEntity living
                ? Optional.of(living) : Optional.empty();
    }

    boolean marked(Entity entity) {
        Byte value = entity.getPersistentDataContainer().get(
                bodyKey, PersistentDataType.BYTE);
        return value != null && value == (byte) 1;
    }

    void remove(UUID bodyId) {
        LivingEntity body = find(bodyId).orElse(null);
        if (body != null) {
            EntityEquipment equipment = body.getEquipment();
            if (equipment != null) {
                equipment.clear();
            }
            body.remove();
        }
        release(bodyId);
    }

    void removeOrphansFromLoadedChunks() {
        Bukkit.getWorlds().forEach(world -> {
            for (Chunk chunk : world.getLoadedChunks()) {
                removeOrphans(chunk);
            }
        });
    }

    void removeOrphans(Chunk chunk) {
        for (Entity entity : chunk.getEntities()) {
            if (marked(entity)
                    && !bodyChunks.containsKey(entity.getUniqueId())) {
                entity.remove();
            }
        }
    }

    void close() {
        for (UUID bodyId : java.util.List.copyOf(
                bodyChunks.keySet())) {
            remove(bodyId);
        }
        retainedChunks.clear();
        bodyChunks.clear();
    }

    private void configure(
            Zombie zombie,
            Player player,
            GameRejoinSession rejoin,
            UUID logoutId,
            Instant expiresAt
    ) {
        zombie.setAdult();
        optional(() -> zombie.setShouldBurnInDay(false));
        zombie.setAI(false);
        optional(() -> zombie.setAware(false));
        optional(() -> zombie.setCanPickupItems(false));
        optional(() -> zombie.setRemoveWhenFarAway(false));
        optional(() -> zombie.setPersistent(true));
        optional(() -> zombie.setGlowing(true));
        optional(() -> zombie.setGravity(false));
        optional(() -> zombie.setCustomNameVisible(true));
        zombie.customName(Component.text(
                "[LOGGER] " + player.getName(),
                NamedTextColor.RED));
        zombie.getAttribute(Attribute.MAX_HEALTH)
                .setBaseValue(Math.max(
                        1.0D,
                        rejoin.playerState().maximumHealth()));
        zombie.setHealth(Math.max(
                0.01D,
                Math.min(
                        zombie.getAttribute(Attribute.MAX_HEALTH)
                                .getValue(),
                        rejoin.playerState().health())));
        setAttribute(zombie, Attribute.KNOCKBACK_RESISTANCE, 1.0D);
        setAttribute(zombie, Attribute.MOVEMENT_SPEED, 0.0D);
        applyEquipment(zombie, player, rejoin);
        zombie.getPersistentDataContainer().set(
                bodyKey, PersistentDataType.BYTE, (byte) 1);
        zombie.getPersistentDataContainer().set(
                playerKey, PersistentDataType.STRING,
                rejoin.playerId().toString());
        zombie.getPersistentDataContainer().set(
                gameKey, PersistentDataType.STRING,
                rejoin.gameId().toString());
        zombie.getPersistentDataContainer().set(
                sessionKey, PersistentDataType.STRING,
                logoutId.toString());
        zombie.getPersistentDataContainer().set(
                teamKey, PersistentDataType.STRING,
                rejoin.team().name().toLowerCase(Locale.ROOT));
        zombie.getPersistentDataContainer().set(
                expiryKey, PersistentDataType.LONG,
                expiresAt.toEpochMilli());
    }

    private void applyEquipment(
            Zombie body,
            Player player,
            GameRejoinSession rejoin
    ) {
        EntityEquipment equipment = body.getEquipment();
        ItemStack[] armor = rejoin.playerState().armorContents();
        if (armor.length < 4 || empty(armor[3])) {
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setPlayerProfile(Bukkit.createProfile(
                    player.getUniqueId(), player.getName()));
            head.setItemMeta(meta);
            if (armor.length < 4) {
                ItemStack[] expanded = new ItemStack[4];
                System.arraycopy(
                        armor, 0, expanded, 0, armor.length);
                armor = expanded;
            }
            armor[3] = head;
        }
        equipment.setArmorContents(armor);
        ItemStack[] storage = rejoin.playerState().storageContents();
        int heldSlot = player.getInventory().getHeldItemSlot();
        equipment.setItemInMainHand(
                heldSlot >= 0 && heldSlot < storage.length
                        && storage[heldSlot] != null
                        ? storage[heldSlot].clone()
                        : new ItemStack(Material.AIR));
        ItemStack offhand = rejoin.playerState().offhand();
        equipment.setItemInOffHand(
                offhand == null ? new ItemStack(Material.AIR) : offhand);
        equipment.setHelmetDropChance(0.0F);
        equipment.setChestplateDropChance(0.0F);
        equipment.setLeggingsDropChance(0.0F);
        equipment.setBootsDropChance(0.0F);
        equipment.setItemInMainHandDropChance(0.0F);
        equipment.setItemInOffHandDropChance(0.0F);
    }

    private void retain(LivingEntity body) {
        Chunk chunk = body.getChunk();
        ChunkKey key = ChunkKey.of(chunk);
        int references = retainedChunks.getOrDefault(key, 0);
        if (references == 0) {
            optional(() -> chunk.addPluginChunkTicket(plugin));
        }
        retainedChunks.put(key, references + 1);
        bodyChunks.put(body.getUniqueId(), key);
    }

    private void release(UUID bodyId) {
        ChunkKey key = bodyChunks.remove(bodyId);
        if (key == null) {
            return;
        }
        int references = retainedChunks.getOrDefault(key, 0);
        if (references > 1) {
            retainedChunks.put(key, references - 1);
            return;
        }
        retainedChunks.remove(key);
        World world = Bukkit.getWorld(key.worldId());
        if (world != null && world.isChunkLoaded(key.x(), key.z())) {
            Chunk chunk = world.getChunkAt(key.x(), key.z());
            optional(() -> chunk.removePluginChunkTicket(plugin));
        }
    }

    private static void setAttribute(
            LivingEntity entity,
            Attribute attribute,
            double value
    ) {
        if (entity.getAttribute(attribute) != null) {
            entity.getAttribute(attribute).setBaseValue(value);
        }
    }

    private static boolean empty(ItemStack item) {
        return item == null
                || item.getType().isAir()
                || item.getAmount() <= 0;
    }

    private static void optional(Runnable setting) {
        try {
            setting.run();
        } catch (RuntimeException failure) {
            if (!failure.getClass().getSimpleName()
                    .equals("UnimplementedOperationException")) {
                throw failure;
            }
        }
    }

    private record ChunkKey(UUID worldId, int x, int z) {
        private static ChunkKey of(Chunk chunk) {
            return new ChunkKey(
                    chunk.getWorld().getUID(),
                    chunk.getX(),
                    chunk.getZ());
        }
    }
}
