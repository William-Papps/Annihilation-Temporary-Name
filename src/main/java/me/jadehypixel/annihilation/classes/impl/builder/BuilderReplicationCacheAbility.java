package me.jadehypixel.annihilation.classes.impl.builder;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

final class BuilderReplicationCacheAbility implements Listener {
    private static final String BREAK_COOLDOWN_ID = "replication_cache_break";
    private static final int VIEW_SIZE = 18;

    private final ClassEnvironment environment;
    private final BuilderSettings settings;
    private final ClassItemDefinition definition;
    private final ClassItemId itemId;
    private final Map<BlockPosition, CacheState> caches = new HashMap<>();
    private final Map<UUID, BlockPosition> cacheByOwner = new HashMap<>();
    private final Set<UUID> pendingReturns = new HashSet<>();
    private final Map<UUID, StashState> stashes = new HashMap<>();

    BuilderReplicationCacheAbility(
            ClassEnvironment environment,
            BuilderSettings settings,
            ClassItemDefinition definition
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.definition = Objects.requireNonNull(definition, "definition");
        this.itemId = definition.id();
        environment.scheduler().runRepeating(
                settings.cacheProductionPeriodTicks(),
                settings.cacheProductionPeriodTicks(),
                this::produce);
        environment.scheduler().runRepeating(
                settings.stashRetryPeriodTicks(),
                settings.stashRetryPeriodTicks(),
                this::retryStashes);
    }

    void onEquip(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        environment.scheduler().runLater(1L, () -> reconcileOwner(checked));
    }

    void onUnequip(UUID playerId) {
        Player player = environment.plugin().getServer().getPlayer(playerId);
        Inventory top = player == null ? null : player.getOpenInventory().getTopInventory();
        if (top != null
                && top.getHolder() instanceof CacheViewHolder holder
                && holder.ownerId().equals(playerId)) {
            player.closeInventory();
        }
    }

    void onResourceRegeneration(Location location) {
        CacheState cache = caches.get(BlockPosition.from(location));
        if (cache != null) {
            removeCache(cache, true);
        }
    }

    void onRoundEnd() {
        for (CacheState cache : List.copyOf(caches.values())) {
            removeCache(cache, false);
        }
        pendingReturns.clear();
        for (StashState stash : List.copyOf(stashes.values())) {
            stash.expiry.cancel();
        }
        stashes.clear();
    }

    int cacheCount() {
        return caches.size();
    }

    int stored(UUID ownerId) {
        BlockPosition position = cacheByOwner.get(ownerId);
        CacheState cache = position == null ? null : caches.get(position);
        return cache == null ? 0 : cache.stored;
    }

    Material replicatedMaterial(UUID ownerId) {
        BlockPosition position = cacheByOwner.get(ownerId);
        CacheState cache = position == null ? null : caches.get(position);
        return cache == null ? null : cache.material;
    }

    int stashCount(UUID ownerId) {
        StashState stash = stashes.get(ownerId);
        return stash == null ? 0 : stash.count;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!environment.itemTagger().is(event.getItemInHand(), itemId)) {
            return;
        }
        Player player = event.getPlayer();
        UUID ownerId = player.getUniqueId();
        if (!environment.activeClassGuard().isActive(player, OfficialClassIds.BUILDER)) {
            event.setCancelled(true);
            return;
        }
        CooldownKey cooldown = breakCooldown(ownerId);
        if (!environment.cooldowns().isReady(cooldown)) {
            event.setCancelled(true);
            environment.cooldownDisplay().show(
                    player, "Replication Cache", environment.cooldowns().remaining(cooldown));
            return;
        }
        if (cacheByOwner.containsKey(ownerId)) {
            event.setCancelled(true);
            player.sendActionBar(Component.text(
                    "You already have a Replication Cache.", NamedTextColor.RED));
            return;
        }
        TeamId team = environment.teams().teamOf(ownerId).orElse(null);
        if (team == null) {
            event.setCancelled(true);
            return;
        }
        Block block = event.getBlockPlaced();
        CacheState cache = new CacheState(
                BlockPosition.from(block.getLocation()),
                block.getLocation(),
                ownerId,
                team,
                event.getBlockReplacedState().getBlockData());
        caches.put(cache.position, cache);
        cacheByOwner.put(ownerId, cache.position);
        pendingReturns.remove(ownerId);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || event.getClickedBlock() == null
                || event.getAction() != Action.LEFT_CLICK_BLOCK
                && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        CacheState cache = caches.get(BlockPosition.from(event.getClickedBlock().getLocation()));
        if (cache == null) {
            return;
        }
        Player player = event.getPlayer();
        if (!cache.ownerId.equals(player.getUniqueId())) {
            boolean teammate = environment.teams().teamOf(player.getUniqueId())
                    .filter(cache.team::equals)
                    .isPresent();
            if (teammate || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                event.setCancelled(true);
                player.sendActionBar(Component.text(
                        "Only the Cache owner can use it.", NamedTextColor.RED));
            }
            return;
        }

        event.setCancelled(true);
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            withdraw(cache, player, player.isSneaking());
            return;
        }
        ItemStack held = event.getItem();
        if (cache.material == null && isReplicable(held)
                || player.isSneaking() && isReplicable(held)) {
            insert(cache, player, held);
        } else if (player.isSneaking()) {
            player.sendActionBar(Component.text(
                    "Hold a replicable full block to replace the Cache item.",
                    NamedTextColor.RED));
        } else {
            openView(cache, player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        CacheState cache = caches.get(BlockPosition.from(event.getBlock().getLocation()));
        if (cache == null) {
            return;
        }
        UUID breakerId = event.getPlayer().getUniqueId();
        boolean owner = cache.ownerId.equals(breakerId);
        boolean teammate = environment.teams().teamOf(breakerId)
                .filter(cache.team::equals)
                .isPresent();
        boolean enemy = environment.teams().teamOf(breakerId)
                .filter(team -> team != cache.team)
                .isPresent();
        event.setCancelled(true);
        if (owner || enemy) {
            removeCache(cache, true);
        } else if (teammate) {
            event.getPlayer().sendActionBar(Component.text(
                    "Only the owner or an enemy can break this Cache.", NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onViewClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof CacheViewHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onViewDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof CacheViewHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onViewClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof CacheViewHolder) {
            event.getInventory().clear();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        environment.scheduler().runLater(1L, () -> reconcileOwner(playerId));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        environment.scheduler().runLater(1L, () -> reconcileOwner(playerId));
    }

    private void produce() {
        for (CacheState cache : caches.values()) {
            if (cache.material == null || cache.stored >= settings.cacheCapacity()) {
                continue;
            }
            cache.stored = Math.min(
                    settings.cacheCapacity(),
                    cache.stored + settings.cacheProductionAmount());
            cache.location.getWorld().spawnParticle(
                    Particle.COMPOSTER,
                    cache.location.clone().add(0.5D, 0.8D, 0.5D),
                    3,
                    0.25D,
                    0.15D,
                    0.25D,
                    0.0D);
        }
    }

    private void insert(CacheState cache, Player player, ItemStack held) {
        Material material = held.getType();
        if (held.getAmount() == 1) {
            player.getInventory().setItemInMainHand(null);
        } else {
            held.setAmount(held.getAmount() - 1);
        }
        cache.material = material;
        cache.stored = 1;
        player.sendActionBar(Component.text(
                "Replication Cache set to " + readable(material) + ".",
                NamedTextColor.GREEN));
        player.playSound(
                cache.location, Sound.BLOCK_COMPOSTER_FILL_SUCCESS, 0.8F, 1.1F);
    }

    private void withdraw(CacheState cache, Player player, boolean all) {
        if (cache.material == null || cache.stored == 0) {
            player.sendActionBar(Component.text("The Cache is empty.", NamedTextColor.RED));
            return;
        }
        int requested = all ? cache.stored : Math.min(64, cache.stored);
        int leftover = addToInventory(player, cache.material, requested);
        if (all) {
            cache.stored = 0;
            if (leftover > 0) {
                addToStash(player.getUniqueId(), cache.material, leftover);
            }
        } else {
            cache.stored -= requested - leftover;
        }
        player.playSound(
                cache.location, Sound.ENTITY_ITEM_PICKUP, 0.7F, all ? 0.9F : 1.2F);
    }

    private void openView(CacheState cache, Player player) {
        Inventory inventory = environment.menus().openChest(
                player,
                new CacheViewHolder(player.getUniqueId()),
                VIEW_SIZE,
                Component.text("Replication Cache", NamedTextColor.GREEN));
        if (cache.material == null) {
            return;
        }
        int remaining = cache.stored;
        int slot = 0;
        while (remaining > 0 && slot < VIEW_SIZE) {
            int amount = Math.min(cache.material.getMaxStackSize(), remaining);
            inventory.setItem(slot++, new ItemStack(cache.material, amount));
            remaining -= amount;
        }
    }

    private void removeCache(CacheState cache, boolean returnItem) {
        if (!caches.remove(cache.position, cache)) {
            return;
        }
        cacheByOwner.remove(cache.ownerId, cache.position);
        cache.location.getBlock().setBlockData(cache.originalData, false);
        if (!returnItem) {
            return;
        }
        environment.cooldowns().start(
                breakCooldown(cache.ownerId), settings.cacheBreakCooldown());
        pendingReturns.add(cache.ownerId);
        deliverReturn(cache.ownerId);
    }

    private void reconcileOwner(UUID ownerId) {
        Player player = environment.plugin().getServer().getPlayer(ownerId);
        if (player == null) {
            return;
        }
        if (cacheByOwner.containsKey(ownerId)) {
            removeTaggedCacheItems(player);
            return;
        }
        deliverReturn(ownerId);
        retryStash(ownerId);
    }

    private void deliverReturn(UUID ownerId) {
        if (!pendingReturns.contains(ownerId)) {
            return;
        }
        Player owner = environment.plugin().getServer().getPlayer(ownerId);
        if (owner == null || owner.isDead()
                || !environment.activeClassGuard().isActive(owner, OfficialClassIds.BUILDER)) {
            return;
        }
        if (hasTaggedCache(owner)) {
            pendingReturns.remove(ownerId);
            return;
        }
        ItemStack item = environment.itemFactory().create(definition);
        owner.getInventory().addItem(item).values().forEach(leftover ->
                owner.getWorld().dropItemNaturally(owner.getLocation(), leftover));
        pendingReturns.remove(ownerId);
    }

    private void addToStash(UUID ownerId, Material material, int amount) {
        StashState existing = stashes.get(ownerId);
        if (existing != null && existing.material != material) {
            expireStash(ownerId, existing);
            existing = null;
        }
        if (existing != null) {
            existing.count += amount;
            existing.expiry.cancel();
            existing.expiry = scheduleStashExpiry(ownerId, existing);
            return;
        }
        StashState stash = new StashState(material, amount);
        stash.expiry = scheduleStashExpiry(ownerId, stash);
        stashes.put(ownerId, stash);
    }

    private ScheduledTask scheduleStashExpiry(UUID ownerId, StashState stash) {
        return environment.scheduler().runLater(
                durationTicks(settings.stashDuration()),
                () -> expireStash(ownerId, stash));
    }

    private void retryStashes() {
        for (UUID ownerId : List.copyOf(stashes.keySet())) {
            retryStash(ownerId);
        }
    }

    private void retryStash(UUID ownerId) {
        StashState stash = stashes.get(ownerId);
        Player player = environment.plugin().getServer().getPlayer(ownerId);
        if (stash == null || player == null || player.isDead()) {
            return;
        }
        stash.count = addToInventory(player, stash.material, stash.count);
        if (stash.count == 0 && stashes.remove(ownerId, stash)) {
            stash.expiry.cancel();
        }
    }

    private void expireStash(UUID ownerId, StashState expected) {
        if (!stashes.remove(ownerId, expected)) {
            return;
        }
        expected.expiry.cancel();
        Player player = environment.plugin().getServer().getPlayer(ownerId);
        if (player == null || expected.count <= 0) {
            return;
        }
        int remaining = expected.count;
        while (remaining > 0) {
            int amount = Math.min(expected.material.getMaxStackSize(), remaining);
            player.getWorld().dropItemNaturally(
                    player.getLocation(), new ItemStack(expected.material, amount));
            remaining -= amount;
        }
    }

    private int addToInventory(Player player, Material material, int amount) {
        int remaining = amount;
        while (remaining > 0) {
            int stackAmount = Math.min(material.getMaxStackSize(), remaining);
            Map<Integer, ItemStack> leftovers = player.getInventory().addItem(
                    new ItemStack(material, stackAmount));
            int notInserted = leftovers.values().stream().mapToInt(ItemStack::getAmount).sum();
            remaining -= stackAmount - notInserted;
            if (notInserted > 0) {
                break;
            }
        }
        return remaining;
    }

    private boolean hasTaggedCache(Player player) {
        return java.util.Arrays.stream(player.getInventory().getStorageContents())
                .anyMatch(item -> environment.itemTagger().is(item, itemId));
    }

    private void removeTaggedCacheItems(Player player) {
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            if (environment.itemTagger().is(contents[slot], itemId)) {
                player.getInventory().setItem(slot, null);
            }
        }
    }

    static boolean isReplicable(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        Material material = item.getType();
        String name = material.name();
        return material == Material.GLASS
                || name.endsWith("_STAINED_GLASS")
                || Tag.PLANKS.isTagged(material)
                || material == Material.BRICKS
                || material == Material.STONE
                || material == Material.STONE_BRICKS
                || Tag.WOOL.isTagged(material)
                || material == Material.DIRT
                || material == Material.GRASS_BLOCK
                || name.endsWith("_CONCRETE")
                || material == Material.TERRACOTTA
                || name.endsWith("_TERRACOTTA")
                && !name.endsWith("_GLAZED_TERRACOTTA");
    }

    private static CooldownKey breakCooldown(UUID ownerId) {
        return new CooldownKey(
                OfficialClassIds.BUILDER,
                BREAK_COOLDOWN_ID,
                CooldownScope.PLAYER,
                ownerId.toString());
    }

    private static int durationTicks(java.time.Duration duration) {
        return Math.toIntExact(Math.max(1L, (duration.toMillis() + 49L) / 50L));
    }

    private static String readable(Material material) {
        String[] words = material.name().toLowerCase(java.util.Locale.ROOT).split("_");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (!result.isEmpty()) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    private static final class CacheState {
        private final BlockPosition position;
        private final Location location;
        private final UUID ownerId;
        private final TeamId team;
        private final BlockData originalData;
        private Material material;
        private int stored;

        private CacheState(
                BlockPosition position,
                Location location,
                UUID ownerId,
                TeamId team,
                BlockData originalData
        ) {
            this.position = Objects.requireNonNull(position, "position");
            this.location = Objects.requireNonNull(location, "location").clone();
            this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
            this.team = Objects.requireNonNull(team, "team");
            this.originalData = Objects.requireNonNull(originalData, "originalData").clone();
        }
    }

    private static final class StashState {
        private final Material material;
        private int count;
        private ScheduledTask expiry;

        private StashState(Material material, int count) {
            this.material = Objects.requireNonNull(material, "material");
            this.count = count;
        }
    }

    private record CacheViewHolder(UUID ownerId) implements InventoryHolder {
        private CacheViewHolder {
            Objects.requireNonNull(ownerId, "ownerId");
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
