package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.integration.DefaultAnticheatIntegration;
import dev.annihilation.anticheat.common.observation.DigObservation;
import dev.annihilation.anticheat.checks.mining.MiningContext;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDamageAbortEvent;
import org.bukkit.event.block.BlockDamageEvent;

/**
 * Main-thread bridge for the original pre-break block state. It closes the gap between asynchronous
 * packet receipt and the next scheduled packet drain without accessing Bukkit from a packet thread.
 */
final class PaperMiningObservationCache implements Listener {
    private static final int MAXIMUM_ENTRIES = 256;
    private static final long EXPIRY_NANOS = Duration.ofSeconds(5).toNanos();
    private final DefaultAnticheatIntegration integration;
    private final LinkedHashMap<Key, Entry> entries = new LinkedHashMap<>(32, 0.75F, true);

    PaperMiningObservationCache(DefaultAnticheatIntegration integration) {
        this.integration = Objects.requireNonNull(integration, "integration");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(BlockDamageEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        DigObservation observation = observation(player, block, DigObservation.Action.START);
        boolean clientOnGround = player.getVelocity().getY() <= 0.01D && player.getFallDistance() <= 0.01F;
        MiningContext context = PaperMiningContext.capture(player, observation,
                integration.activeActions(new PlayerKey(player.getUniqueId())), clientOnGround);
        entries.put(key(player, block), new Entry(System.nanoTime(), context));
        trim();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAbort(BlockDamageAbortEvent event) {
        entries.remove(key(event.getPlayer(), event.getBlock()));
    }

    Optional<MiningContext> consume(DigObservation dig) {
        purge();
        Entry entry = entries.remove(new Key(dig.player(), dig.world().value(), dig.x(), dig.y(), dig.z()));
        return entry == null ? Optional.empty() : Optional.of(entry.context);
    }

    void clear(PlayerKey player) {
        entries.keySet().removeIf(key -> key.player.equals(player));
    }

    private void purge() {
        long cutoff = System.nanoTime() - EXPIRY_NANOS;
        entries.entrySet().removeIf(entry -> entry.getValue().capturedNanos < cutoff);
    }

    private void trim() {
        purge();
        while (entries.size() > MAXIMUM_ENTRIES) {
            var iterator = entries.entrySet().iterator();
            if (!iterator.hasNext()) return;
            iterator.next();
            iterator.remove();
        }
    }

    private static DigObservation observation(Player player, Block block, DigObservation.Action action) {
        return new DigObservation(new PlayerKey(player.getUniqueId()), 0L, 0L, 1L, 0L,
                PaperLifecycleListener.world(player), block.getX(), block.getY(), block.getZ(), action, 0);
    }

    private static Key key(Player player, Block block) {
        return new Key(new PlayerKey(player.getUniqueId()), block.getWorld().getKey().toString(),
                block.getX(), block.getY(), block.getZ());
    }

    private record Key(PlayerKey player, String world, int x, int y, int z) { }
    private record Entry(long capturedNanos, MiningContext context) { }
}
