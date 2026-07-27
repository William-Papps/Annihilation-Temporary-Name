package me.jadehypixel.annihilation.boss;

import me.jadehypixel.annihilation.boss.loot.BossBuffLootRepository;
import me.jadehypixel.annihilation.boss.loot.BossLootRepository;
import me.jadehypixel.annihilation.stash.ItemStashService;
import me.jadehypixel.annihilation.stash.StashSourceType;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Predicate;

/** Legendary delivery, physical claim-star ownership, and team reward distribution. */
public final class BossRewardService implements Listener {
    private final Plugin plugin;
    private BossSystemSettings settings;
    private final BossLootRepository loot;
    private final BossBuffLootRepository buffLoot;
    private final ItemStashService stash;
    private final Function<UUID, Optional<TeamId>> teamResolver;
    private final Predicate<Player> eligibleParticipant;
    private final NamespacedKey claimMarker;
    private final NamespacedKey bossTypeKey;
    private final NamespacedKey matchKey;
    private final NamespacedKey encounterKey;
    private final NamespacedKey claimIdKey;
    private final NamespacedKey claimTimestampKey;
    private final BossBuffRewardFactory buffFactory;
    private final Set<UUID> resolvedEncounters = new HashSet<>();
    private final Set<UUID> claimedStars = new HashSet<>();
    private final Map<UUID, BukkitTask> starExpiryTasks = new HashMap<>();
    private String matchId;

    public BossRewardService(
            Plugin plugin,
            BossSystemSettings settings,
            BossLootRepository loot,
            BossBuffLootRepository buffLoot,
            ItemStashService stash,
            Function<UUID, Optional<TeamId>> teamResolver,
            Predicate<Player> eligibleParticipant
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.loot = Objects.requireNonNull(loot, "loot");
        this.buffLoot = Objects.requireNonNull(buffLoot, "buffLoot");
        this.stash = Objects.requireNonNull(stash, "stash");
        this.teamResolver = Objects.requireNonNull(teamResolver, "teamResolver");
        this.eligibleParticipant = Objects.requireNonNull(
                eligibleParticipant, "eligibleParticipant");
        claimMarker = new NamespacedKey(plugin, "boss_buff_claim");
        bossTypeKey = new NamespacedKey(plugin, "boss_type");
        matchKey = new NamespacedKey(plugin, "boss_match_id");
        encounterKey = new NamespacedKey(plugin, "boss_encounter_id");
        claimIdKey = new NamespacedKey(plugin, "boss_buff_claim_id");
        claimTimestampKey = new NamespacedKey(plugin, "boss_buff_spawn_timestamp");
        buffFactory = new BossBuffRewardFactory(
                new NamespacedKey(plugin, "boss_buff_item"),
                bossTypeKey,
                new NamespacedKey(plugin, "boss_buff_entry"));
    }

    public void beginMatch(String matchId) {
        cleanup();
        this.matchId = Objects.requireNonNull(matchId, "matchId");
    }

    public void replaceSettings(BossSystemSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public void resolve(
            BossType defeated,
            UUID encounterId,
            Location deathLocation,
            Optional<UUID> topContributor,
            int phase
    ) {
        if (!resolvedEncounters.add(Objects.requireNonNull(encounterId, "encounterId"))) {
            return;
        }
        awardLegendary(defeated, encounterId, topContributor, phase);
        spawnClaimStar(deathLocation, defeated, encounterId);
    }

    public void endMatch() {
        cleanup();
        matchId = null;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!isClaimStar(event.getItem())) {
            return;
        }
        event.setCancelled(true);
        if (isExpired(event.getItem())) {
            clearStarTask(event.getItem().getUniqueId());
            event.getItem().remove();
            return;
        }
        if (event.getEntity() instanceof Player player) {
            claim(player, event.getItem());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMerge(ItemMergeEvent event) {
        if (isClaimStar(event.getEntity()) || isClaimStar(event.getTarget())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHopper(InventoryPickupItemEvent event) {
        if (isClaimStar(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(EntityPortalEvent event) {
        if (event.getEntity() instanceof Item item && isClaimStar(item)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDespawn(ItemDespawnEvent event) {
        if (isClaimStar(event.getEntity())) {
            clearStarTask(event.getEntity().getUniqueId());
        }
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity loaded : event.getEntities()) {
            if (!(loaded instanceof Item item) || !isClaimStar(item)) {
                continue;
            }
            if (isExpired(item)) {
                item.remove();
                continue;
            }
            if (!starExpiryTasks.containsKey(item.getUniqueId())) {
                long spawnedAt = storedLong(item, claimTimestampKey)
                        .orElse(System.currentTimeMillis());
                scheduleExpiry(item, spawnedAt);
            }
        }
    }

    private void awardLegendary(
            BossType defeated,
            UUID encounterId,
            Optional<UUID> topContributor,
            int phase
    ) {
        if (topContributor.isEmpty()) {
            return;
        }
        Optional<ItemStack> reward = loot.select(
                defeated, phase, ThreadLocalRandom.current());
        if (reward.isEmpty()) {
            plugin.getLogger().warning("No Legendary loot is configured for "
                    + defeated.displayName() + "; no top-damage reward was awarded.");
            return;
        }
        UUID winnerId = topContributor.orElseThrow();
        Player online = Bukkit.getPlayer(winnerId);
        if (online != null && ItemStashService.canFit(online.getInventory(), reward.get())) {
            online.getInventory().addItem(reward.get());
            online.sendMessage(Component.text(
                    "You received a " + defeated.displayName() + " Legendary Item!",
                    NamedTextColor.GOLD));
        } else {
            stash.store(
                    winnerId,
                    reward.get(),
                    settings.stashExpiry(),
                    StashSourceType.BOSS_LEGENDARY,
                    defeated.id(),
                    matchId,
                    Optional.of(defeated.name()),
                    Optional.of(encounterId));
            if (online != null) {
                online.sendMessage(Component.text(
                        "Your inventory was full. The reward is in /stash for "
                                + settings.stashExpiry().toSeconds() + " seconds.",
                        NamedTextColor.YELLOW));
            }
        }
        String name = online == null
                ? Bukkit.getOfflinePlayer(winnerId).getName() : online.getName();
        Bukkit.broadcast(Component.text(
                (name == null ? winnerId.toString() : name)
                        + " dealt the most damage and received a "
                        + defeated.displayName() + " Legendary Item!",
                NamedTextColor.GOLD));
    }

    private void spawnClaimStar(
            Location location,
            BossType defeated,
            UUID encounterId
    ) {
        UUID claimId = UUID.randomUUID();
        ItemStack stack = new ItemStack(Material.NETHER_STAR);
        var meta = stack.getItemMeta();
        meta.displayName(Component.text("Boss Buff", NamedTextColor.GOLD)
                .decorate(TextDecoration.BOLD));
        meta.lore(List.of(Component.text(
                defeated.displayName() + " team reward", NamedTextColor.LIGHT_PURPLE)));
        tag(meta.getPersistentDataContainer(), defeated, encounterId, claimId);
        stack.setItemMeta(meta);
        Item entity = location.getWorld().dropItem(location, stack);
        entity.setGlowing(true);
        entity.setCanMobPickup(false);
        tag(entity.getPersistentDataContainer(), defeated, encounterId, claimId);
        scheduleExpiry(entity, System.currentTimeMillis());
    }

    private void scheduleExpiry(Item entity, long spawnedAt) {
        long remainingMillis = Math.max(0L,
                spawnedAt + settings.starExpiry().toMillis()
                        - System.currentTimeMillis());
        BukkitTask expiry = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Entity current = Bukkit.getEntity(entity.getUniqueId());
            if (current instanceof Item item && isClaimStar(item)) {
                current.remove();
            }
            clearStarTask(entity.getUniqueId());
        }, Math.max(1L, (remainingMillis + 49L) / 50L));
        starExpiryTasks.put(entity.getUniqueId(), expiry);
    }

    private void tag(
            org.bukkit.persistence.PersistentDataContainer data,
            BossType defeated,
            UUID encounterId,
            UUID claimId
    ) {
        data.set(claimMarker, PersistentDataType.BYTE, (byte) 1);
        data.set(bossTypeKey, PersistentDataType.STRING, defeated.name());
        data.set(matchKey, PersistentDataType.STRING, matchId);
        data.set(encounterKey, PersistentDataType.STRING, encounterId.toString());
        data.set(claimIdKey, PersistentDataType.STRING, claimId.toString());
        data.set(claimTimestampKey, PersistentDataType.LONG, System.currentTimeMillis());
    }

    private void claim(Player collector, Item star) {
        if (!eligibleParticipant.test(collector)
                || !Objects.equals(matchId, star.getPersistentDataContainer()
                .get(matchKey, PersistentDataType.STRING))) {
            collector.sendActionBar(Component.text(
                    "That Boss Buff does not belong to this match.",
                    NamedTextColor.RED));
            return;
        }
        UUID claimId = storedUuid(star, claimIdKey).orElse(null);
        UUID encounterId = storedUuid(star, encounterKey).orElse(null);
        BossType defeated = BossType.parse(star.getPersistentDataContainer()
                .get(bossTypeKey, PersistentDataType.STRING)).orElse(null);
        if (claimId == null || encounterId == null || defeated == null
                || !resolvedEncounters.contains(encounterId)
                || !claimedStars.add(claimId)) {
            return;
        }
        TeamId team = teamResolver.apply(collector.getUniqueId()).orElse(null);
        if (team == null) {
            claimedStars.remove(claimId);
            return;
        }
        clearStarTask(star.getUniqueId());
        star.remove();
        ItemStack reward = buffLoot.selectTemplate(
                defeated, ThreadLocalRandom.current())
                .orElseGet(() -> buffFactory.placeholder(defeated));
        Set<UUID> recipients = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (eligibleParticipant.test(player)
                    && teamResolver.apply(player.getUniqueId())
                    .filter(team::equals).isPresent()) {
                recipients.add(player.getUniqueId());
            }
        }
        recipients.forEach(recipientId ->
                deliverTeamReward(recipientId, reward, defeated, encounterId));
        Bukkit.broadcast(Component.text(
                team.name().charAt(0)
                        + team.name().substring(1).toLowerCase()
                        + " Team claimed " + defeated.displayName() + "'s Boss Buff!",
                team == TeamId.RED ? NamedTextColor.RED : NamedTextColor.BLUE));
    }

    private void deliverTeamReward(
            UUID recipientId,
            ItemStack reward,
            BossType defeated,
            UUID encounterId
    ) {
        Player recipient = Bukkit.getPlayer(recipientId);
        if (recipient == null) {
            return;
        }
        ItemStack clone = reward.clone();
        if (ItemStashService.canFit(recipient.getInventory(), clone)) {
            recipient.getInventory().addItem(clone);
            return;
        }
        stash.store(
                recipientId,
                clone,
                settings.stashExpiry(),
                StashSourceType.BOSS_BUFF,
                defeated.id(),
                matchId,
                Optional.of(defeated.name()),
                Optional.of(encounterId));
        recipient.sendMessage(Component.text(
                "Your Boss Buff is in /stash for "
                        + settings.stashExpiry().toSeconds() + " seconds.",
                NamedTextColor.YELLOW));
    }

    private boolean isClaimStar(Item item) {
        return item.getPersistentDataContainer()
                .has(claimMarker, PersistentDataType.BYTE)
                || item.getItemStack().hasItemMeta()
                && item.getItemStack().getItemMeta().getPersistentDataContainer()
                .has(claimMarker, PersistentDataType.BYTE);
    }

    private Optional<UUID> storedUuid(Item item, NamespacedKey key) {
        String value = item.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        try {
            return value == null ? Optional.empty() : Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private Optional<Long> storedLong(Item item, NamespacedKey key) {
        Long entityValue = item.getPersistentDataContainer()
                .get(key, PersistentDataType.LONG);
        if (entityValue != null) {
            return Optional.of(entityValue);
        }
        if (!item.getItemStack().hasItemMeta()) {
            return Optional.empty();
        }
        return Optional.ofNullable(item.getItemStack().getItemMeta()
                .getPersistentDataContainer().get(key, PersistentDataType.LONG));
    }

    private boolean isExpired(Item item) {
        return storedLong(item, claimTimestampKey)
                .map(spawnedAt -> System.currentTimeMillis()
                        >= spawnedAt + settings.starExpiry().toMillis())
                .orElse(true);
    }

    private void cleanup() {
        starExpiryTasks.values().forEach(BukkitTask::cancel);
        starExpiryTasks.clear();
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity instanceof Item item && isClaimStar(item)) {
                    entity.remove();
                }
            }
        }
        resolvedEncounters.clear();
        claimedStars.clear();
    }

    private void clearStarTask(UUID itemId) {
        BukkitTask task = starExpiryTasks.remove(itemId);
        if (task != null) {
            task.cancel();
        }
    }
}
