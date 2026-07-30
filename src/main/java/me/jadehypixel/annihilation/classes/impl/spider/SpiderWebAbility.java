package me.jadehypixel.annihilation.classes.impl.spider;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Throwable/behind-placement Web ability with bounded, restorable temporary terrain. */
final class SpiderWebAbility implements Listener {
    private final ClassEnvironment environment;
    private final SpiderSettings settings;
    private final ClassItemId webItemId;
    private final ClassItemDefinition webDefinition;
    private final Map<UUID, WebSession> sessions = new HashMap<>();
    private final Map<UUID, Set<UUID>> sessionsByOwner = new HashMap<>();
    private final Map<UUID, UUID> sessionsByProjectile = new HashMap<>();
    private final Map<BlockPosition, TemporaryWeb> webBlocks = new HashMap<>();

    SpiderWebAbility(
            ClassEnvironment environment,
            SpiderSettings settings,
            ClassItemId webItemId,
            ClassItemDefinition webDefinition
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.webItemId = Objects.requireNonNull(webItemId, "webItemId");
        this.webDefinition = Objects.requireNonNull(webDefinition, "webDefinition");
    }

    void onUnequip(UUID playerId) {
        removeOwner(Objects.requireNonNull(playerId, "playerId"), false);
    }

    void onResourceRegeneration(Location location) {
        BlockPosition position = BlockPosition.from(Objects.requireNonNull(location, "location"));
        TemporaryWeb web = webBlocks.get(position);
        if (web != null) {
            restoreBlock(position, web);
        }
    }

    void onRoundEnd() {
        for (WebSession session : new ArrayList<>(sessions.values())) {
            finishSession(session, false);
        }
        for (Map.Entry<BlockPosition, TemporaryWeb> entry
                : new ArrayList<>(webBlocks.entrySet())) {
            restoreBlock(entry.getKey(), entry.getValue());
        }
        sessions.clear();
        sessionsByOwner.clear();
        sessionsByProjectile.clear();
    }

    int activeCount(UUID ownerId) {
        Set<UUID> owned = sessionsByOwner.get(Objects.requireNonNull(ownerId, "ownerId"));
        return owned == null ? 0 : owned.size();
    }

    int projectileCount() {
        return sessionsByProjectile.size();
    }

    int deployedBlockCount() {
        return webBlocks.size();
    }

    Snowball firstTrackedProjectile() {
        return sessions.values().stream()
                .map(session -> session.projectile)
                .filter(Snowball.class::isInstance)
                .map(Snowball.class::cast)
                .findFirst()
                .orElse(null);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onWebUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || !environment.itemTagger().is(event.getItem(), webItemId)
                || !isSpider(event.getPlayer())) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR
                && action != Action.RIGHT_CLICK_BLOCK
                && action != Action.LEFT_CLICK_AIR
                && action != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (activeCount(player.getUniqueId()) >= settings.activeWebLimit()) {
            player.sendActionBar(Component.text(
                    "You already have " + settings.activeWebLimit() + " active webs.",
                    NamedTextColor.RED));
            return;
        }

        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            CooldownKey cooldown = throwCooldown(player.getUniqueId());
            if (!environment.cooldowns().isReady(cooldown)) {
                environment.cooldownDisplay().show(
                        player, "Web", environment.cooldowns().remaining(cooldown));
                return;
            }
            throwWeb(player);
            environment.cooldowns().start(cooldown, settings.webThrowCooldown());
        } else {
            placeBehind(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClassWebPlacement(BlockPlaceEvent event) {
        if (environment.itemTagger().is(event.getItemInHand(), webItemId)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGeneratedWebBreakDrops(BlockBreakEvent event) {
        if (webBlocks.containsKey(BlockPosition.from(event.getBlock().getLocation()))) {
            // Shotbow explicitly fixed shears harvesting these webs for infinite cobwebs.
            event.setDropItems(false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGeneratedWebBreak(BlockBreakEvent event) {
        releaseDestroyed(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onReplacementPlaced(BlockPlaceEvent event) {
        releaseDestroyed(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplosion(BlockExplodeEvent event) {
        event.blockList().forEach(this::releaseDestroyed);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplosion(EntityExplodeEvent event) {
        event.blockList().forEach(this::releaseDestroyed);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTrackedSnowballDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Snowball snowball
                && sessionsByProjectile.containsKey(snowball.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onProjectileHit(ProjectileHitEvent event) {
        UUID sessionId = sessionsByProjectile.remove(event.getEntity().getUniqueId());
        if (sessionId == null) {
            return;
        }
        WebSession session = sessions.get(sessionId);
        if (session == null) {
            return;
        }
        cancel(session.projectileExpiry);
        session.projectileExpiry = null;
        session.projectile = null;

        Surface surface = resolveSurface(event);
        int placed = surface == null ? 0
                : placePyramid(session, surface.origin(), surface.normal());
        event.getEntity().remove();
        if (placed == 0) {
            finishSession(session, true);
            return;
        }
        startDeployedExpiry(session);
    }

    private void throwWeb(Player player) {
        Snowball projectile = player.launchProjectile(Snowball.class);
        WebSession session = beginSession(player.getUniqueId());
        session.projectile = projectile;
        sessionsByProjectile.put(projectile.getUniqueId(), session.id);
        session.projectileExpiry = environment.scheduler().runLater(
                settings.projectileLifetimeTicks(),
                () -> finishSession(session, true));
        consumeOne(player);
        player.playSound(player.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 0.8F, 1.1F);
    }

    private void placeBehind(Player player) {
        WebSession session = beginSession(player.getUniqueId());
        SpiderWebGeometry.Offset behind = SpiderWebGeometry.behind(
                player.getYaw(), settings.behindDistance());
        Block origin = player.getLocation().getBlock().getRelative(
                behind.x(), behind.y(), behind.z());
        if (placePyramid(session, origin, BlockFace.UP) == 0) {
            // A rejected placement must leave the existing stack untouched. Returning a
            // newly-created class item here split the tagged stack near protected Nexuses.
            finishSession(session, false);
            return;
        }
        consumeOne(player);
        startDeployedExpiry(session);
        player.playSound(player.getLocation(), Sound.BLOCK_COBWEB_PLACE, 0.8F, 1.0F);
    }

    private WebSession beginSession(UUID ownerId) {
        WebSession session = new WebSession(UUID.randomUUID(), ownerId);
        sessions.put(session.id, session);
        sessionsByOwner.computeIfAbsent(ownerId, ignored -> new LinkedHashSet<>())
                .add(session.id);
        return session;
    }

    private int placePyramid(WebSession session, Block origin, BlockFace normal) {
        if (!SpiderWebGeometry.isCardinal(normal)
                || !origin.getType().isAir()
                || environment.regions().isProtectedFor(
                session.ownerId, origin.getLocation())) {
            return 0;
        }
        Block support = origin.getRelative(normal.getOppositeFace());
        if (!support.getType().isSolid()) {
            return 0;
        }

        int placed = 0;
        for (SpiderWebGeometry.Offset offset : SpiderWebGeometry.pyramid(
                normal, settings.pyramidRadius())) {
            Block block = origin.getRelative(offset.x(), offset.y(), offset.z());
            BlockPosition position = BlockPosition.from(block.getLocation());
            if (!block.getType().isAir()
                    || webBlocks.containsKey(position)
                    || environment.regions().isProtectedFor(
                    session.ownerId, block.getLocation())) {
                continue;
            }
            TemporaryWeb web = new TemporaryWeb(
                    session.id, block, block.getBlockData());
            webBlocks.put(position, web);
            session.blocks.add(position);
            block.setType(Material.COBWEB, false);
            placed++;
        }
        return placed;
    }

    private Surface resolveSurface(ProjectileHitEvent event) {
        Block hitBlock = event.getHitBlock();
        if (hitBlock != null) {
            BlockFace face = event.getHitBlockFace();
            if (!SpiderWebGeometry.isCardinal(face)) {
                Vector velocity = event.getEntity().getVelocity();
                face = SpiderWebGeometry.impactFaceFromVelocity(
                        velocity.getX(), velocity.getY(), velocity.getZ());
            }
            return new Surface(hitBlock.getRelative(face), face);
        }
        Entity hitEntity = event.getHitEntity();
        if (hitEntity == null) {
            return null;
        }
        Block origin = hitEntity.getLocation().getBlock();
        if (!origin.getType().isAir()) {
            origin = origin.getRelative(BlockFace.UP);
        }
        return new Surface(origin, BlockFace.UP);
    }

    private void startDeployedExpiry(WebSession session) {
        session.deployedExpiry = environment.scheduler().runLater(
                settings.webLifetimeTicks(),
                () -> finishSession(session, true));
    }

    private void finishSession(WebSession expected, boolean returnItem) {
        if (!sessions.remove(expected.id, expected)) {
            return;
        }
        Set<UUID> owned = sessionsByOwner.get(expected.ownerId);
        if (owned != null) {
            owned.remove(expected.id);
            if (owned.isEmpty()) {
                sessionsByOwner.remove(expected.ownerId);
            }
        }
        if (expected.projectile != null) {
            sessionsByProjectile.remove(expected.projectile.getUniqueId(), expected.id);
            expected.projectile.remove();
        }
        cancel(expected.projectileExpiry);
        cancel(expected.deployedExpiry);
        for (BlockPosition position : new ArrayList<>(expected.blocks)) {
            TemporaryWeb web = webBlocks.get(position);
            if (web != null && web.sessionId.equals(expected.id)) {
                restoreBlock(position, web);
            }
        }
        if (returnItem) {
            returnWeb(expected.ownerId);
        }
    }

    private void removeOwner(UUID ownerId, boolean returnItems) {
        Set<UUID> owned = sessionsByOwner.get(ownerId);
        if (owned == null) {
            return;
        }
        for (UUID sessionId : new ArrayList<>(owned)) {
            WebSession session = sessions.get(sessionId);
            if (session != null) {
                finishSession(session, returnItems);
            }
        }
    }

    private void restoreBlock(BlockPosition position, TemporaryWeb expected) {
        if (!webBlocks.remove(position, expected)) {
            return;
        }
        WebSession session = sessions.get(expected.sessionId);
        if (session != null) {
            session.blocks.remove(position);
        }
        Material current = expected.block.getType();
        if (current == Material.COBWEB || current.isAir()) {
            expected.block.setBlockData(expected.original, false);
        }
    }

    private void releaseDestroyed(Block block) {
        BlockPosition position = BlockPosition.from(block.getLocation());
        TemporaryWeb web = webBlocks.remove(position);
        if (web == null) {
            return;
        }
        WebSession session = sessions.get(web.sessionId);
        if (session != null) {
            session.blocks.remove(position);
        }
    }

    private void returnWeb(UUID ownerId) {
        Player owner = environment.plugin().getServer().getPlayer(ownerId);
        if (owner == null || !owner.isOnline() || !isSpider(owner)) {
            return;
        }
        ItemStack item = environment.itemFactory().create(webDefinition);
        item.setAmount(1);
        owner.getInventory().addItem(item).values().forEach(leftover -> {
            Item dropped = owner.getWorld().dropItemNaturally(owner.getLocation(), leftover);
            dropped.setOwner(ownerId);
            dropped.setPickupDelay(0);
        });
    }

    private void consumeOne(Player player) {
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held.getAmount() <= 1) {
            player.getInventory().setItemInMainHand(null);
        } else {
            held.setAmount(held.getAmount() - 1);
        }
    }

    private boolean isSpider(Player player) {
        return environment.activeClassGuard().isActive(player, OfficialClassIds.SPIDER);
    }

    private static CooldownKey throwCooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.SPIDER,
                "web_throw",
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static void cancel(ScheduledTask task) {
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private record Surface(Block origin, BlockFace normal) {
        private Surface {
            Objects.requireNonNull(origin, "origin");
            Objects.requireNonNull(normal, "normal");
        }
    }

    private static final class WebSession {
        private final UUID id;
        private final UUID ownerId;
        private final Set<BlockPosition> blocks = new LinkedHashSet<>();
        private Projectile projectile;
        private ScheduledTask projectileExpiry;
        private ScheduledTask deployedExpiry;

        private WebSession(UUID id, UUID ownerId) {
            this.id = Objects.requireNonNull(id, "id");
            this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        }
    }

    private static final class TemporaryWeb {
        private final UUID sessionId;
        private final Block block;
        private final BlockData original;

        private TemporaryWeb(UUID sessionId, Block block, BlockData original) {
            this.sessionId = Objects.requireNonNull(sessionId, "sessionId");
            this.block = Objects.requireNonNull(block, "block");
            this.original = Objects.requireNonNull(original, "original").clone();
        }
    }
}
