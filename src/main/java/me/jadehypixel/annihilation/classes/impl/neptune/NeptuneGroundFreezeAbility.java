package me.jadehypixel.annihilation.classes.impl.neptune;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

final class NeptuneGroundFreezeAbility implements Listener {
    private static final Set<Material> FREEZABLE = Set.of(Material.WATER, Material.LAVA);

    private final ClassEnvironment environment;
    private final NeptuneSettings settings;
    private final ClassItemId controllerId;
    private final NeptuneEnvironmentProbe probe;
    private final Set<UUID> enabled = new HashSet<>();
    private final Map<BlockPosition, FrozenBlock> frozenBlocks = new HashMap<>();

    NeptuneGroundFreezeAbility(
            ClassEnvironment environment,
            NeptuneSettings settings,
            ClassItemId controllerId,
            NeptuneEnvironmentProbe probe
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.controllerId = Objects.requireNonNull(controllerId, "controllerId");
        this.probe = Objects.requireNonNull(probe, "probe");
    }

    void onUnequip(UUID playerId) {
        enabled.remove(Objects.requireNonNull(playerId, "playerId"));
    }

    void onResourceRegeneration(Location location) {
        BlockPosition position = BlockPosition.from(Objects.requireNonNull(location, "location"));
        FrozenBlock frozen = frozenBlocks.get(position);
        if (frozen != null) {
            restore(position, frozen);
        }
    }

    void onRoundEnd() {
        enabled.clear();
        for (Map.Entry<BlockPosition, FrozenBlock> entry
                : new ArrayList<>(frozenBlocks.entrySet())) {
            restore(entry.getKey(), entry.getValue());
        }
    }

    boolean isEnabled(UUID playerId) {
        return enabled.contains(Objects.requireNonNull(playerId, "playerId"));
    }

    int frozenBlockCount() {
        return frozenBlocks.size();
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onToggle(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || !environment.itemTagger().is(event.getItem(), controllerId)
                || !isNeptune(event.getPlayer())) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        boolean nowEnabled;
        if (enabled.remove(playerId)) {
            nowEnabled = false;
        } else {
            enabled.add(playerId);
            nowEnabled = true;
        }
        player.sendActionBar(Component.text(
                "Ground Freeze " + (nowEnabled ? "enabled" : "disabled"),
                nowEnabled ? NamedTextColor.AQUA : NamedTextColor.GRAY));
        player.playSound(player.getLocation(), Sound.BLOCK_GLASS_PLACE, 0.7F,
                nowEnabled ? 1.4F : 0.8F);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null
                || from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()) {
            return;
        }
        Player player = event.getPlayer();
        if (!enabled.contains(player.getUniqueId())
                || !isNeptune(player)
                || probe.inWater(player)
                || probe.inLava(player)
                || FREEZABLE.contains(to.getBlock().getType())) {
            return;
        }
        freezeSurface(player, to);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGeneratedIceFade(BlockFadeEvent event) {
        if (frozenBlocks.containsKey(BlockPosition.from(event.getBlock().getLocation()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onReplacementPlaced(BlockPlaceEvent event) {
        BlockPosition position = BlockPosition.from(event.getBlock().getLocation());
        FrozenBlock frozen = frozenBlocks.get(position);
        if (frozen != null) {
            release(position, frozen);
        }
    }

    private void freezeSurface(Player player, Location center) {
        int y = center.getBlockY() - 1;
        for (NeptuneFreezeFootprint.Offset offset : NeptuneFreezeFootprint.offsets(
                player.getYaw(),
                settings.cardinalForwardReach(),
                settings.diagonalForwardReach(),
                settings.backwardReach(),
                settings.halfWidth())) {
            Block block = center.getWorld().getBlockAt(
                    center.getBlockX() + offset.x(), y, center.getBlockZ() + offset.z());
            BlockPosition position = BlockPosition.from(block.getLocation());
            FrozenBlock existing = frozenBlocks.get(position);
            if (existing != null) {
                if (block.getType() == Material.ICE) {
                    refresh(position, existing);
                }
                continue;
            }
            if (!FREEZABLE.contains(block.getType())) {
                continue;
            }
            FrozenBlock frozen = new FrozenBlock(block, block.getBlockData());
            frozenBlocks.put(position, frozen);
            block.setType(Material.ICE, false);
            refresh(position, frozen);
        }
    }

    private void refresh(BlockPosition position, FrozenBlock frozen) {
        if (frozen.expiry != null && !frozen.expiry.isCancelled()) {
            frozen.expiry.cancel();
        }
        frozen.expiry = environment.scheduler().runLater(
                durationTicks(settings.frozenBlockLifetime()),
                () -> restore(position, frozen));
    }

    private void restore(BlockPosition position, FrozenBlock expected) {
        if (!frozenBlocks.remove(position, expected)) {
            return;
        }
        cancelExpiry(expected);
        Material current = expected.block.getType();
        if (current == Material.ICE || current.isAir()) {
            expected.block.setBlockData(expected.original, false);
        }
    }

    private void release(BlockPosition position, FrozenBlock expected) {
        if (frozenBlocks.remove(position, expected)) {
            cancelExpiry(expected);
        }
    }

    private static void cancelExpiry(FrozenBlock expected) {
        if (expected.expiry != null && !expected.expiry.isCancelled()) {
            expected.expiry.cancel();
        }
    }

    private boolean isNeptune(Player player) {
        return environment.activeClassGuard().isActive(player, OfficialClassIds.NEPTUNE);
    }

    private static int durationTicks(Duration duration) {
        return Math.toIntExact(Math.max(1L, (duration.toMillis() + 49L) / 50L));
    }

    private static final class FrozenBlock {
        private final Block block;
        private final BlockData original;
        private ScheduledTask expiry;

        private FrozenBlock(Block block, BlockData original) {
            this.block = Objects.requireNonNull(block, "block");
            this.original = Objects.requireNonNull(original, "original").clone();
        }
    }
}
