package me.jadehypixel.annihilation.classes.impl.spider;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.block.data.type.TrapDoor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Toggleable, silent, temporary vine trail shared by friends and foes. */
final class SpiderVineAbility implements Listener {
    private static final List<BlockFace> HORIZONTAL_FACES = List.of(
            BlockFace.NORTH,
            BlockFace.SOUTH,
            BlockFace.EAST,
            BlockFace.WEST);

    private final ClassEnvironment environment;
    private final SpiderSettings settings;
    private final ClassItemId controllerId;
    private final List<SpiderVineFootprint.Offset> footprint;
    private final Set<UUID> enabled = new HashSet<>();
    private final Map<BlockPosition, TemporaryVine> vines = new HashMap<>();
    private long elapsedTicks;

    SpiderVineAbility(
            ClassEnvironment environment,
            SpiderSettings settings,
            ClassItemId controllerId
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.controllerId = Objects.requireNonNull(controllerId, "controllerId");
        footprint = SpiderVineFootprint.offsets(
                settings.vineHorizontalRadius(),
                settings.vineVerticalBelow(),
                settings.vineVerticalAbove());
        environment.scheduler().runRepeating(
                0L, settings.vineScanPeriodTicks(), this::pulse);
    }

    void onUnequip(UUID playerId) {
        enabled.remove(Objects.requireNonNull(playerId, "playerId"));
    }

    void onResourceRegeneration(Location location) {
        BlockPosition position = BlockPosition.from(Objects.requireNonNull(location, "location"));
        TemporaryVine vine = vines.get(position);
        if (vine != null) {
            restore(position, vine);
        }
    }

    void onRoundEnd() {
        enabled.clear();
        for (Map.Entry<BlockPosition, TemporaryVine> entry
                : new ArrayList<>(vines.entrySet())) {
            restore(entry.getKey(), entry.getValue());
        }
        elapsedTicks = 0L;
    }

    boolean isEnabled(UUID playerId) {
        return enabled.contains(Objects.requireNonNull(playerId, "playerId"));
    }

    int vineCount() {
        return vines.size();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onToggle(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || !environment.itemTagger().is(event.getItem(), controllerId)
                || !isSpider(event.getPlayer())) {
            return;
        }
        event.setCancelled(true);
        UUID playerId = event.getPlayer().getUniqueId();
        boolean nowEnabled;
        if (enabled.remove(playerId)) {
            nowEnabled = false;
        } else {
            enabled.add(playerId);
            nowEnabled = true;
            placeNearby(event.getPlayer());
        }
        event.getPlayer().sendActionBar(Component.text(
                "Wall Climb " + (nowEnabled ? "enabled" : "disabled"),
                nowEnabled ? NamedTextColor.GREEN : NamedTextColor.GRAY));
        event.getPlayer().playSound(
                event.getPlayer().getLocation(), Sound.BLOCK_VINE_PLACE, 0.6F,
                nowEnabled ? 1.2F : 0.8F);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGeneratedVineBreak(BlockBreakEvent event) {
        BlockPosition position = BlockPosition.from(event.getBlock().getLocation());
        TemporaryVine vine = vines.get(position);
        if (vine != null) {
            release(position, vine);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onReplacementPlaced(BlockPlaceEvent event) {
        BlockPosition position = BlockPosition.from(event.getBlock().getLocation());
        TemporaryVine vine = vines.get(position);
        if (vine != null) {
            release(position, vine);
        }
    }

    private void pulse() {
        elapsedTicks += settings.vineScanPeriodTicks();
        for (Player player : environment.plugin().getServer().getOnlinePlayers()) {
            if (enabled.contains(player.getUniqueId()) && isSpider(player)) {
                placeNearby(player);
            }
        }
        for (Map.Entry<BlockPosition, TemporaryVine> entry
                : new ArrayList<>(vines.entrySet())) {
            TemporaryVine vine = entry.getValue();
            if (vine.block.getType() != Material.VINE) {
                release(entry.getKey(), vine);
            } else if (vine.expiresAtTick <= elapsedTicks) {
                restore(entry.getKey(), vine);
            }
        }
    }

    private void placeNearby(Player player) {
        if (environment.regions().isProtectedFor(
                player.getUniqueId(), player.getLocation()) || !hasGroundBelow(player)) {
            return;
        }
        Block center = player.getLocation().getBlock();
        long expiry = elapsedTicks + settings.vineLifetimeTicks();
        for (SpiderVineFootprint.Offset offset : footprint) {
            Block block = center.getRelative(offset.x(), offset.y(), offset.z());
            BlockPosition position = BlockPosition.from(block.getLocation());
            TemporaryVine existing = vines.get(position);
            if (existing != null) {
                if (block.getType() == Material.VINE) {
                    existing.expiresAtTick = expiry;
                } else {
                    release(position, existing);
                }
                continue;
            }
            if (!block.getType().isAir()) {
                continue;
            }

            MultipleFacing vineData = (MultipleFacing) Material.VINE.createBlockData();
            boolean attached = false;
            for (BlockFace face : HORIZONTAL_FACES) {
                Block support = block.getRelative(face);
                if (vineData.getAllowedFaces().contains(face)
                        && isValidBacking(support, face)) {
                    vineData.setFace(face, true);
                    attached = true;
                }
            }
            if (!attached) {
                continue;
            }
            TemporaryVine temporary = new TemporaryVine(
                    block, block.getBlockData(), expiry);
            vines.put(position, temporary);
            block.setBlockData(vineData, false);
        }
    }

    private void restore(BlockPosition position, TemporaryVine expected) {
        if (!vines.remove(position, expected)) {
            return;
        }
        if (expected.block.getType() == Material.VINE
                || expected.block.getType().isAir()) {
            expected.block.setBlockData(expected.original, false);
        }
    }

    private void release(BlockPosition position, TemporaryVine expected) {
        vines.remove(position, expected);
    }

    private boolean isSpider(Player player) {
        return environment.activeClassGuard().isActive(player, OfficialClassIds.SPIDER);
    }

    private static boolean isValidBacking(Block support, BlockFace face) {
        if (support.getType().isOccluding()) {
            return true;
        }
        if (!(support.getBlockData() instanceof TrapDoor trapDoor) || !trapDoor.isOpen()) {
            return false;
        }
        // An open trapdoor is a vertical surface. Only its back can anchor the temporary vine.
        return trapDoor.getFacing() == face.getOppositeFace();
    }

    private static boolean hasGroundBelow(Player player) {
        int minimum = player.getWorld().getMinHeight();
        int x = player.getLocation().getBlockX();
        int z = player.getLocation().getBlockZ();
        for (int y = player.getLocation().getBlockY() - 1; y >= minimum; y--) {
            Material material = player.getWorld().getBlockAt(x, y, z).getType();
            if (!material.isAir() && material != Material.WATER && material != Material.LAVA) {
                return true;
            }
        }
        return false;
    }

    private static final class TemporaryVine {
        private final Block block;
        private final BlockData original;
        private long expiresAtTick;

        private TemporaryVine(Block block, BlockData original, long expiresAtTick) {
            this.block = Objects.requireNonNull(block, "block");
            this.original = Objects.requireNonNull(original, "original").clone();
            this.expiresAtTick = expiresAtTick;
        }
    }
}
