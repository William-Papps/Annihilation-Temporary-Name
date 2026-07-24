package me.jadehypixel.annihilation.classes.impl.engineer;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

/** Enemy-only five-block Martyrdom, with the official /kill suppression seam. */
final class EngineerMartyrdomAbility implements Listener {
    private final ClassEnvironment environment;
    private final EngineerSettings settings;
    private final Predicate<UUID> suppressedDeath;

    EngineerMartyrdomAbility(
            ClassEnvironment environment,
            EngineerSettings settings,
            Predicate<UUID> suppressedDeath
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.suppressedDeath = Objects.requireNonNull(suppressedDeath, "suppressedDeath");
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onDeath(PlayerDeathEvent event) {
        Player engineer = event.getPlayer();
        UUID engineerId = engineer.getUniqueId();
        if (!environment.activeClassGuard().isActive(engineer, OfficialClassIds.ENGINEER)
                || suppressedDeath.test(engineerId)) {
            return;
        }
        Location origin = engineer.getLocation();
        double radius = settings.martyrdomRadius();
        engineer.getWorld().getNearbyPlayers(origin, radius).stream()
                .filter(target -> !target.isDead() && target.isOnline())
                .filter(target -> environment.teams().areEnemies(
                        engineerId, target.getUniqueId()))
                .filter(target -> EngineerRules.withinRadius(
                        target.getLocation().distanceSquared(origin), radius))
                .sorted(Comparator.comparing(Player::getUniqueId))
                .forEach(target -> environment.combat().damage(
                        engineer,
                        target,
                        new ClassDamage(
                                settings.martyrdomDamage(),
                                DamageKind.TRUE,
                                false,
                                false,
                                true)));
        engineer.getWorld().spawnParticle(
                Particle.EXPLOSION_EMITTER,
                origin.clone().add(0.0D, 0.8D, 0.0D),
                1);
        engineer.getWorld().playSound(
                origin, Sound.ENTITY_GENERIC_EXPLODE, 0.9F, 1.25F);
    }
}
