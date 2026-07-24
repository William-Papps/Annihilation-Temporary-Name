package me.jadehypixel.annihilation.classes.impl.spy;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.Objects;

final class SpyBackstabAbility implements Listener {
    private final ClassEnvironment environment;
    private final SpySettings settings;

    SpyBackstabAbility(ClassEnvironment environment, SpySettings settings) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMeleeDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)
                || !(event.getEntity() instanceof Player target)
                || !SpyRules.isDirectMelee(event.getCause())
                || !environment.activeClassGuard().isActive(attacker, OfficialClassIds.SPY)
                || !environment.teams().areEnemies(
                attacker.getUniqueId(), target.getUniqueId())
                || !SpyRules.isBehind(
                attacker.getLocation(),
                target.getLocation(),
                settings.backstabMaximumRearAngleDegrees())) {
            return;
        }
        event.setDamage(event.getDamage() + settings.backstabBonusDamage());
    }
}
