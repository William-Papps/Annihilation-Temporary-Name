package me.jadehypixel.annihilation.rank;

import org.bukkit.entity.Player;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/** Paper-facing activity and damage ingestion for the match-scoped Rank XP service. */
public final class RankProgressionListener implements Listener {
    private static final double MEANINGFUL_MOVE_DISTANCE_SQUARED = 0.25D;

    private final RankMatchService matches;
    private final Predicate<Player> activeParticipant;
    private final Function<EntityDamageEvent, Optional<UUID>> damageSource;
    private final Predicate<PlayerInteractEvent> meaningfulClassInteraction;
    private final Map<UUID, Location> movementAnchors = new HashMap<>();
    private final BukkitTask activeTick;

    public RankProgressionListener(
            Plugin plugin,
            RankMatchService matches,
            Predicate<Player> activeParticipant,
            Function<EntityDamageEvent, Optional<UUID>> damageSource,
            Predicate<PlayerInteractEvent> meaningfulClassInteraction
    ) {
        Plugin checkedPlugin = Objects.requireNonNull(plugin, "plugin");
        this.matches = Objects.requireNonNull(matches, "matches");
        this.activeParticipant = Objects.requireNonNull(
                activeParticipant, "activeParticipant");
        this.damageSource = Objects.requireNonNull(damageSource, "damageSource");
        this.meaningfulClassInteraction = Objects.requireNonNull(
                meaningfulClassInteraction, "meaningfulClassInteraction");
        this.activeTick = checkedPlugin.getServer().getScheduler().runTaskTimer(
                checkedPlugin,
                () -> matches.tickActivePlay(
                        Instant.now(),
                        playerId -> Optional.ofNullable(
                                        checkedPlugin.getServer().getPlayer(playerId))
                                .filter(activeParticipant)
                                .isPresent()),
                20L,
                20L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)
                || !activeParticipant.test(victim)
                || event.getFinalDamage() <= 0.0D) {
            return;
        }
        damageSource.apply(event).ifPresent(attackerId -> matches.recordDamage(
                attackerId, victim.getUniqueId(), event.getFinalDamage(), Instant.now()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!activeParticipant.test(player) || event.getTo() == null) {
            return;
        }
        Location anchor = movementAnchors.computeIfAbsent(
                player.getUniqueId(), ignored -> event.getFrom().clone());
        if (anchor.getWorld() != event.getTo().getWorld()) {
            movementAnchors.put(player.getUniqueId(), event.getTo().clone());
            return;
        }
        if (anchor.distanceSquared(event.getTo())
                < MEANINGFUL_MOVE_DISTANCE_SQUARED) {
            return;
        }
        movementAnchors.put(player.getUniqueId(), event.getTo().clone());
        matches.recordActivity(player.getUniqueId(), Instant.now());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (activeParticipant.test(event.getPlayer())) {
            matches.recordActivity(event.getPlayer().getUniqueId(), Instant.now());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClassInteraction(PlayerInteractEvent event) {
        if (activeParticipant.test(event.getPlayer())
                && meaningfulClassInteraction.test(event)) {
            matches.recordActivity(event.getPlayer().getUniqueId(), Instant.now());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        matches.onRespawn(event.getPlayer().getUniqueId(), Instant.now());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        movementAnchors.remove(event.getPlayer().getUniqueId());
        matches.removeTransientPlayerData(event.getPlayer().getUniqueId());
    }

    public void shutdown() {
        activeTick.cancel();
        movementAnchors.clear();
    }
}
