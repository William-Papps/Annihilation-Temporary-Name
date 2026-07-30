package me.jadehypixel.annihilation.classes.impl.neptune;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityAirChangeEvent;

import java.util.Objects;
import java.util.UUID;

final class NeptuneAquaticAbility implements Listener {
    private final ClassEnvironment environment;
    NeptuneAquaticAbility(ClassEnvironment environment) {
        this.environment = Objects.requireNonNull(environment, "environment");
    }

    void onEquip(UUID playerId) {
        Player player = environment.plugin().getServer().getPlayer(
                Objects.requireNonNull(playerId, "playerId"));
        if (player != null) {
            player.setRemainingAir(player.getMaximumAir());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAirChange(EntityAirChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || event.getAmount() >= player.getMaximumAir()
                || !isNeptune(player)) {
            return;
        }
        event.setAmount(player.getMaximumAir());
    }

    private boolean isNeptune(Player player) {
        return environment.activeClassGuard().isActive(player, OfficialClassIds.NEPTUNE);
    }
}
