package me.jadehypixel.annihilation.movement;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Objects;

/** Prevents voluntary jumps while retaining normal external knockback and velocity. */
public final class MovementLockListener implements Listener {
    private final MovementStatusService statuses;

    public MovementLockListener(MovementStatusService statuses) {
        this.statuses = Objects.requireNonNull(statuses, "statuses");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onJump(PlayerJumpEvent event) {
        if (statuses.isImmobilized(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }
}
