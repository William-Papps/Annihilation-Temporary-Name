package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.combat.DamageKind;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-controlled ray-traced Wither Shot entities with bounded lifetime. */
public final class CustomProjectileService implements Listener, AutoCloseable {
    private static final long MAXIMUM_LIFETIME_TICKS = 100L;
    private final SpecialItemContext context;
    private final Map<UUID, Shot> shots = new HashMap<>();
    private final BukkitTask task;

    public CustomProjectileService(SpecialItemContext context) {
        this.context = context;
        task = Bukkit.getScheduler().runTaskTimer(
                context.plugin(), this::tick, 1L, 1L);
    }

    public void launch(Player owner, Location start, Vector velocity, double damage) {
        WitherSkeleton entity = start.getWorld().spawn(start, WitherSkeleton.class, skeleton -> {
            skeleton.setAI(false);
            skeleton.setAware(false);
            skeleton.setCanPickupItems(false);
            skeleton.setCollidable(false);
            skeleton.setGravity(false);
            skeleton.setInvulnerable(true);
            skeleton.setSilent(true);
            skeleton.setRemoveWhenFarAway(false);
            skeleton.setPersistent(false);
        });
        context.tagger().tagProjectile(entity, "wither_shot",
                owner.getUniqueId(), context.matchId().get());
        shots.put(entity.getUniqueId(), new Shot(
                entity, owner.getUniqueId(), velocity.clone().multiply(0.35D),
                Math.max(1.0D, damage), 0L));
    }

    private void tick() {
        for (Shot shot : new ArrayList<>(shots.values())) {
            WitherSkeleton entity = shot.entity();
            Player owner = Bukkit.getPlayer(shot.owner());
            if (owner == null || !owner.isOnline() || !entity.isValid()
                    || shot.age() >= MAXIMUM_LIFETIME_TICKS
                    || !context.matchId().get().equals(
                    entity.getPersistentDataContainer().get(
                            new org.bukkit.NamespacedKey(context.plugin(),
                                    "projectile_match_id"),
                            org.bukkit.persistence.PersistentDataType.STRING))) {
                remove(entity.getUniqueId());
                continue;
            }
            Location from = entity.getLocation();
            Vector movement = shot.velocity();
            double distance = movement.length();
            if (distance <= 0.001D) {
                remove(entity.getUniqueId());
                continue;
            }
            RayTraceResult block = from.getWorld().rayTraceBlocks(
                    from, movement.clone().normalize(), distance,
                    org.bukkit.FluidCollisionMode.ALWAYS, true);
            if (block != null) {
                remove(entity.getUniqueId());
                continue;
            }
            Player hit = firstPlayer(owner, from, movement);
            if (hit != null) {
                context.damage(owner, entity, hit, shot.damage(), DamageKind.PROJECTILE);
                hit.addPotionEffect(new org.bukkit.potion.PotionEffect(
                        org.bukkit.potion.PotionEffectType.WITHER,
                        100, 1, false, true, true));
                remove(entity.getUniqueId());
                continue;
            }
            Location next = from.add(movement);
            entity.teleport(next);
            next.getWorld().spawnParticle(
                    Particle.SMOKE, next.clone().add(0.0D, 1.0D, 0.0D),
                    3, 0.15D, 0.25D, 0.15D, 0.0D);
            shots.put(entity.getUniqueId(), new Shot(
                    entity, shot.owner(), movement, shot.damage(), shot.age() + 1L));
        }
    }

    private Player firstPlayer(Player owner, Location from, Vector movement) {
        BoundingBox segment = BoundingBox.of(
                from, from.clone().add(movement)).expand(1.0D);
        Player closest = null;
        double distance = Double.MAX_VALUE;
        for (Player target : from.getWorld().getNearbyPlayers(
                from.clone().add(movement.clone().multiply(0.5D)),
                movement.length() + 1.5D)) {
            if (!context.validEnemy(owner, target)
                    || !segment.overlaps(target.getBoundingBox())) {
                continue;
            }
            double candidate = target.getLocation().distanceSquared(from);
            if (candidate < distance) {
                distance = candidate;
                closest = target;
            }
        }
        return closest;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        new ArrayList<>(shots.values()).stream()
                .filter(shot -> shot.owner().equals(player))
                .forEach(shot -> remove(shot.entity().getUniqueId()));
    }

    public void clearMatch() {
        new ArrayList<>(shots.keySet()).forEach(this::remove);
    }

    private void remove(UUID entityId) {
        Shot shot = shots.remove(entityId);
        if (shot != null && shot.entity().isValid()) {
            shot.entity().remove();
        }
    }

    @Override
    public void close() {
        task.cancel();
        clearMatch();
    }

    private record Shot(
            WitherSkeleton entity,
            UUID owner,
            Vector velocity,
            double damage,
            long age
    ) {
    }
}
