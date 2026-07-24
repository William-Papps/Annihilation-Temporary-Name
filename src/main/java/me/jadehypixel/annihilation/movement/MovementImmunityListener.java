package me.jadehypixel.annihilation.movement;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Objects;

/**
 * Applies the shared movement-immunity state to Paper's native knockback event.
 */
public final class MovementImmunityListener implements Listener {
    private final MovementStatusService statuses;

    public MovementImmunityListener(MovementStatusService statuses) {
        this.statuses = Objects.requireNonNull(statuses, "statuses");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onKnockback(EntityKnockbackEvent event) {
        if (event.getEntity() instanceof Player player
                && statuses.isMovementImmune(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }
}
