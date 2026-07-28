package me.jadehypixel.annihilation.portal;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Logger;

/** Exact BlockData portal activation/restoration and scoped travel/protection. */
public final class BossPortalService implements Listener {
    private final Logger logger;
    private final Predicate<Player> eligible;
    private final Consumer<Player> teleporter;
    private Map<String, BossPortalAnchor> configured = Map.of();
    private Map<String, BossPortalAnchor> pendingConfigured;
    private final Map<BlockKey, BlockData> originalInteriors = new LinkedHashMap<>();
    private final Set<BlockKey> protectedBlocks = new HashSet<>();
    private boolean active;

    public BossPortalService(
            Logger logger,
            Predicate<Player> eligible,
            Consumer<Player> teleporter
    ) {
        this.logger = Objects.requireNonNull(logger, "logger");
        this.eligible = Objects.requireNonNull(eligible, "eligible");
        this.teleporter = Objects.requireNonNull(teleporter, "teleporter");
    }

    public void replaceConfigured(Map<String, BossPortalAnchor> configured) {
        Map<String, BossPortalAnchor> replacement = Map.copyOf(configured);
        if (active) {
            pendingConfigured = replacement;
            return;
        }
        close();
        this.configured = replacement;
    }

    public OpenResult open(List<String> enabledIds) {
        close();
        List<String> opened = new ArrayList<>();
        List<String> failures = new ArrayList<>();
        for (String id : enabledIds) {
            BossPortalAnchor anchor = configured.get(id);
            if (anchor == null) {
                failures.add(id + ": not configured");
                continue;
            }
            World world = Bukkit.getWorld(anchor.worldName());
            if (world == null) {
                failures.add(id + ": world is not loaded");
                continue;
            }
            List<String> missing = PortalWandCommand.missingFrames(
                    world.getBlockAt(anchor.x(), anchor.y(), anchor.z()));
            if (!missing.isEmpty()) {
                failures.add(id + ": invalid frame ring");
                continue;
            }
            BlockBox interior = anchor.interior();
            for (int x = interior.minimumX(); x <= interior.maximumX(); x++) {
                for (int z = interior.minimumZ(); z <= interior.maximumZ(); z++) {
                    Block block = world.getBlockAt(x, interior.minimumY(), z);
                    BlockKey key = BlockKey.of(block);
                    originalInteriors.putIfAbsent(key, block.getBlockData().clone());
                    protectedBlocks.add(key);
                    block.setType(Material.END_PORTAL, false);
                }
            }
            for (int offset = -1; offset <= 1; offset++) {
                protectedBlocks.add(new BlockKey(world.getName(),
                        anchor.x() + offset, anchor.y(), anchor.z() - 2));
                protectedBlocks.add(new BlockKey(world.getName(),
                        anchor.x() + offset, anchor.y(), anchor.z() + 2));
                protectedBlocks.add(new BlockKey(world.getName(),
                        anchor.x() - 2, anchor.y(), anchor.z() + offset));
                protectedBlocks.add(new BlockKey(world.getName(),
                        anchor.x() + 2, anchor.y(), anchor.z() + offset));
            }
            opened.add(id);
        }
        active = !opened.isEmpty();
        failures.forEach(failure -> logger.warning("Boss portal " + failure));
        if (!failures.isEmpty()) {
            close();
        }
        return new OpenResult(opened, failures);
    }

    public void close() {
        for (Map.Entry<BlockKey, BlockData> entry : originalInteriors.entrySet()) {
            World world = Bukkit.getWorld(entry.getKey().worldName());
            if (world != null) {
                world.getBlockAt(entry.getKey().x(), entry.getKey().y(), entry.getKey().z())
                        .setBlockData(entry.getValue(), false);
            }
        }
        originalInteriors.clear();
        protectedBlocks.clear();
        active = false;
        if (pendingConfigured != null) {
            configured = pendingConfigured;
            pendingConfigured = null;
        }
    }

    public boolean active() {
        return active;
    }

    public boolean containsActive(Location location) {
        return active && originalInteriors.containsKey(BlockKey.of(location));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        if (event.getCause() != PlayerTeleportEvent.TeleportCause.END_PORTAL
                || !containsActive(event.getFrom())) {
            return;
        }
        event.setCancelled(true);
        if (eligible.test(event.getPlayer())) {
            teleporter.accept(event.getPlayer());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (protectedBlock(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (protectedBlock(event.getBlock()) || protectedBlock(event.getBlockAgainst())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (protectedBlock(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFade(BlockFadeEvent event) {
        if (protectedBlock(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onForm(BlockFormEvent event) {
        if (protectedBlock(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent event) {
        if (protectedBlock(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFluid(BlockFromToEvent event) {
        if (protectedBlock(event.getBlock()) || protectedBlock(event.getToBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPiston(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(this::protectedBlock)
                || event.getBlocks().stream().map(block ->
                        block.getRelative(event.getDirection())).anyMatch(this::protectedBlock)
                || protectedBlock(event.getBlock().getRelative(event.getDirection()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPiston(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(this::protectedBlock)
                || event.getBlocks().stream().map(block ->
                        block.getRelative(event.getDirection().getOppositeFace()))
                .anyMatch(this::protectedBlock)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::protectedBlock);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::protectedBlock);
    }

    private boolean protectedBlock(Block block) {
        return protectedBlocks.contains(BlockKey.of(block));
    }

    public record OpenResult(List<String> opened, List<String> failures) {
        public OpenResult {
            opened = List.copyOf(opened);
            failures = List.copyOf(failures);
        }

        public boolean successful() {
            return !opened.isEmpty() && failures.isEmpty();
        }
    }

    private record BlockKey(String worldName, int x, int y, int z) {
        static BlockKey of(Block block) {
            return new BlockKey(block.getWorld().getName(),
                    block.getX(), block.getY(), block.getZ());
        }

        static BlockKey of(Location location) {
            if (location.getWorld() == null) {
                return new BlockKey("", location.getBlockX(),
                        location.getBlockY(), location.getBlockZ());
            }
            return new BlockKey(location.getWorld().getName(),
                    location.getBlockX(), location.getBlockY(), location.getBlockZ());
        }
    }
}
