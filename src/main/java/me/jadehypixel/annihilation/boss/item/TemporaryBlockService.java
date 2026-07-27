package me.jadehypixel.annihilation.boss.item;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Exact-restoring bounded temporary terrain and logical Tundra trail owner. */
public final class TemporaryBlockService implements Listener, AutoCloseable {
    private static final long TRAIL_LIFETIME_MILLIS = 5_000L;
    private final SpecialItemContext context;
    private final Map<BlockKey, Snapshot> changed = new HashMap<>();
    private final Map<BlockKey, Segment> segments = new HashMap<>();
    private final BukkitTask task;

    public TemporaryBlockService(SpecialItemContext context) {
        this.context = context;
        task = Bukkit.getScheduler().runTaskTimer(
                context.plugin(), this::tick, 1L, 5L);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!context.eligible().test(player)
                    || !context.tagger().is(
                    player.getInventory().getBoots(), SpecialItemId.TUNDRA_STRIDERS)) {
                continue;
            }
            createTrail(player, now);
        }
        for (Map.Entry<BlockKey, Segment> entry :
                new ArrayList<>(segments.entrySet())) {
            if (entry.getValue().expiresAt() <= now) {
                expire(entry.getKey());
                continue;
            }
            Segment segment = entry.getValue();
            Location location = entry.getKey().location();
            location.getWorld().spawnParticle(
                    Particle.SNOWFLAKE, location.clone().add(0.5D, 1.05D, 0.5D),
                    2, 0.35D, 0.05D, 0.35D, 0.0D);
            Player owner = Bukkit.getPlayer(segment.owner());
            if (owner == null) {
                continue;
            }
            for (Player target : location.getWorld().getNearbyPlayers(
                    location.clone().add(0.5D, 1.0D, 0.5D), 1.25D)) {
                if (context.validEnemy(owner, target)) {
                    target.addPotionEffect(new PotionEffect(
                            PotionEffectType.SLOWNESS, 40, 0,
                            false, true, true));
                }
            }
        }
    }

    private void createTrail(Player player, long now) {
        Block floor = player.getLocation().clone().subtract(0.0D, 1.0D, 0.0D).getBlock();
        BlockKey key = BlockKey.of(floor);
        segments.put(key, new Segment(player.getUniqueId(), now + TRAIL_LIFETIME_MILLIS));
        if (floor.getType() != Material.WATER || !safeToReplace(player, floor)) {
            return;
        }
        changed.computeIfAbsent(key, ignored ->
                new Snapshot(floor.getBlockData().clone(), Material.FROSTED_ICE));
        floor.setType(Material.FROSTED_ICE, false);
    }

    private boolean safeToReplace(Player owner, Block block) {
        Material type = block.getType();
        BlockState state = block.getState();
        return !context.regions().isProtectedFor(
                owner.getUniqueId(), block.getLocation())
                && !(state instanceof InventoryHolder)
                && type != Material.NETHER_PORTAL
                && type != Material.END_PORTAL
                && type != Material.END_GATEWAY
                && type != Material.BEDROCK
                && type != Material.BARRIER
                && type != Material.REINFORCED_DEEPSLATE;
    }

    private void expire(BlockKey key) {
        segments.remove(key);
        Snapshot snapshot = changed.remove(key);
        if (snapshot == null) {
            return;
        }
        Block block = key.location().getBlock();
        if (block.getType() == snapshot.temporaryType()) {
            block.setBlockData(snapshot.original(), false);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        clearOwner(event.getEntity().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clearOwner(event.getPlayer().getUniqueId());
    }

    private void clearOwner(UUID owner) {
        new ArrayList<>(segments.entrySet()).stream()
                .filter(entry -> entry.getValue().owner().equals(owner))
                .map(Map.Entry::getKey)
                .forEach(this::expire);
    }

    public void clearMatch() {
        new ArrayList<>(segments.keySet()).forEach(this::expire);
        new ArrayList<>(changed.keySet()).forEach(this::expire);
    }

    @Override
    public void close() {
        task.cancel();
        clearMatch();
    }

    private record Snapshot(BlockData original, Material temporaryType) {
    }

    private record Segment(UUID owner, long expiresAt) {
    }

    private record BlockKey(UUID world, int x, int y, int z) {
        static BlockKey of(Block block) {
            return new BlockKey(block.getWorld().getUID(),
                    block.getX(), block.getY(), block.getZ());
        }

        Location location() {
            org.bukkit.World current = Bukkit.getWorld(world);
            if (current == null) {
                throw new IllegalStateException("Temporary block world unloaded");
            }
            return new Location(current, x, y, z);
        }
    }
}
