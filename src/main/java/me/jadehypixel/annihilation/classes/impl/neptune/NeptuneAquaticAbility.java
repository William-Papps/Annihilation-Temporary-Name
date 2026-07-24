package me.jadehypixel.annihilation.classes.impl.neptune;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityAirChangeEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Objects;
import java.util.UUID;

final class NeptuneAquaticAbility implements Listener {
    private final ClassEnvironment environment;
    private final NeptuneSettings settings;
    private final NeptuneEnvironmentProbe probe;

    NeptuneAquaticAbility(
            ClassEnvironment environment,
            NeptuneSettings settings,
            NeptuneEnvironmentProbe probe
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.probe = Objects.requireNonNull(probe, "probe");
        environment.scheduler().runRepeating(
                0L,
                settings.swimRefreshPeriodTicks(),
                this::refreshSwimmingBuffs);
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

    private void refreshSwimmingBuffs() {
        for (Player player : environment.plugin().getServer().getOnlinePlayers()) {
            if (!probe.inWater(player) || !isNeptune(player)) {
                continue;
            }
            player.addPotionEffect(new PotionEffect(
                    PotionEffectType.DOLPHINS_GRACE,
                    settings.swimEffectDurationTicks(),
                    settings.dolphinsGraceLevel() - 1,
                    true,
                    false,
                    false));
        }
    }

    private boolean isNeptune(Player player) {
        return environment.activeClassGuard().isActive(player, OfficialClassIds.NEPTUNE);
    }
}
