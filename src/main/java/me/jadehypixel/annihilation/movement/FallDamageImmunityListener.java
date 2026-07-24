package me.jadehypixel.annihilation.movement;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.Objects;

/**
 * Applies shared temporary fall protection without suppressing other damage.
 */
public final class FallDamageImmunityListener implements Listener {
    private final FallDamageImmunityService immunities;

    public FallDamageImmunityListener(FallDamageImmunityService immunities) {
        this.immunities = Objects.requireNonNull(immunities, "immunities");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFallDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL
                || !(event.getEntity() instanceof Player player)
                || !immunities.isImmune(player.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        player.setFallDistance(0.0F);
    }
}
