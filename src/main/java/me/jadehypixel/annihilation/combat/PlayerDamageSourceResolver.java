package me.jadehypixel.annihilation.combat;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.projectiles.ProjectileSource;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Resolves the responsible player behind direct, projectile, and owned-fire damage. */
public final class PlayerDamageSourceResolver {
    private PlayerDamageSourceResolver() {
    }

    public static Optional<UUID> resolve(
            EntityDamageEvent event,
            FireEffectService fires
    ) {
        EntityDamageEvent checked = Objects.requireNonNull(event, "event");
        FireEffectService checkedFires = Objects.requireNonNull(fires, "fires");
        if (checked.getCause() == EntityDamageEvent.DamageCause.FIRE_TICK) {
            return checkedFires.ownerOf(checked.getEntity().getUniqueId());
        }

        UUID causing = playerId(checked.getDamageSource().getCausingEntity());
        if (causing != null) {
            return Optional.of(causing);
        }
        if (checked instanceof EntityDamageByEntityEvent byEntity) {
            return Optional.ofNullable(playerId(byEntity.getDamager()));
        }
        return Optional.empty();
    }

    public static Optional<UUID> resolve(Entity source) {
        return Optional.ofNullable(playerId(Objects.requireNonNull(source, "source")));
    }

    private static UUID playerId(Entity source) {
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
}
