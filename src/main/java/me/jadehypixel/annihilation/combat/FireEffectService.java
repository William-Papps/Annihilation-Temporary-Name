package me.jadehypixel.annihilation.combat;

import me.jadehypixel.annihilation.classes.cooldown.MonotonicClock;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.projectiles.ProjectileSource;

import java.time.Duration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Applies class-created fire through Bukkit's combustion event and retains its
 * player source for burn-tick kill attribution until the requested burn ends.
 */
public final class FireEffectService implements Listener {
    private final MonotonicClock clock;
    private final Map<UUID, OwnedFire> ownership = new HashMap<>();

    public FireEffectService() {
        this(MonotonicClock.system());
    }

    public FireEffectService(MonotonicClock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public boolean ignite(Entity source, LivingEntity target, Duration duration) {
        Entity checkedSource = Objects.requireNonNull(source, "source");
        LivingEntity checkedTarget = Objects.requireNonNull(target, "target");
        Duration checkedDuration = Objects.requireNonNull(duration, "duration");
        if (checkedDuration.isNegative() || checkedDuration.isZero()) {
            throw new IllegalArgumentException("fire duration must be positive");
        }
        double seconds = checkedDuration.toNanos() / 1_000_000_000.0D;
        if (!Double.isFinite(seconds) || seconds > Float.MAX_VALUE) {
            throw new IllegalArgumentException("fire duration is too large");
        }

        EntityCombustByEntityEvent event = new EntityCombustByEntityEvent(
                checkedSource, checkedTarget, (float) seconds);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled() || event.getDuration() <= 0.0F) {
            return false;
        }

        int ticks = secondsToTicks(event.getDuration());
        checkedTarget.setFireTicks(Math.max(checkedTarget.getFireTicks(), ticks));
        return true;
    }

    public void extinguish(LivingEntity target) {
        LivingEntity checked = Objects.requireNonNull(target, "target");
        checked.setFireTicks(0);
        ownership.remove(checked.getUniqueId());
    }

    public Optional<UUID> ownerOf(UUID targetId) {
        OwnedFire owned = activeOwnership(Objects.requireNonNull(targetId, "targetId"));
        return owned == null ? Optional.empty() : Optional.of(owned.ownerId());
    }

    public int activeOwnershipCount() {
        purgeExpired();
        return ownership.size();
    }

    public void clear() {
        ownership.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCombust(EntityCombustByEntityEvent event) {
        UUID ownerId = playerSource(event.getCombuster());
        if (ownerId == null || event.getDuration() <= 0.0F) {
            return;
        }
        long durationNanos = secondsToDuration(event.getDuration()).toNanos();
        ownership.put(
                event.getEntity().getUniqueId(),
                new OwnedFire(ownerId, Math.addExact(clock.nanoTime(), durationNanos)));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFireTick(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FIRE_TICK
                || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        OwnedFire owned = activeOwnership(target.getUniqueId());
        if (owned == null) {
            return;
        }
        Player owner = Bukkit.getPlayer(owned.ownerId());
        if (owner != null && owner.isOnline() && !owner.getUniqueId().equals(target.getUniqueId())) {
            target.setKiller(owner);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        ownership.remove(event.getEntity().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        ownership.remove(playerId);
        ownership.values().removeIf(owned -> owned.ownerId().equals(playerId));
    }

    private OwnedFire activeOwnership(UUID targetId) {
        OwnedFire owned = ownership.get(targetId);
        if (owned != null && owned.deadlineNanos() - clock.nanoTime() <= 0L) {
            ownership.remove(targetId, owned);
            return null;
        }
        return owned;
    }

    private void purgeExpired() {
        long now = clock.nanoTime();
        Iterator<OwnedFire> iterator = ownership.values().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().deadlineNanos() - now <= 0L) {
                iterator.remove();
            }
        }
    }

    private static UUID playerSource(Entity source) {
        if (source instanceof Player player) {
            return player.getUniqueId();
        }
        if (source instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            if (shooter instanceof Player player) {
                return player.getUniqueId();
            }
        }
        return null;
    }

    private static int secondsToTicks(float seconds) {
        return Math.max(1, Math.toIntExact((long) Math.ceil(seconds * 20.0D)));
    }

    private static Duration secondsToDuration(float seconds) {
        return Duration.ofNanos(Math.max(1L, (long) Math.ceil(seconds * 1_000_000_000.0D)));
    }

    private record OwnedFire(UUID ownerId, long deadlineNanos) {
        private OwnedFire {
            Objects.requireNonNull(ownerId, "ownerId");
        }
    }
}
