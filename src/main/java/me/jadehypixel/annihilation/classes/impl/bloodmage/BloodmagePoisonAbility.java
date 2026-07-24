package me.jadehypixel.annihilation.classes.impl.bloodmage;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Objects;

final class BloodmagePoisonAbility implements Listener {
    private final ClassEnvironment environment;
    private final BloodmageSettings settings;

    BloodmagePoisonAbility(ClassEnvironment environment, BloodmageSettings settings) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMeleeDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)
                || !(event.getEntity() instanceof Player target)
                || event.getFinalDamage() <= 0.0D
                || !BloodmageRules.isDirectMelee(event.getCause())
                || !environment.activeClassGuard().isActive(
                attacker, OfficialClassIds.BLOODMAGE)
                || !environment.teams().areEnemies(
                attacker.getUniqueId(), target.getUniqueId())
                || !environment.random().roll(settings.poisonChance())) {
            return;
        }
        target.addPotionEffect(new PotionEffect(
                PotionEffectType.POISON,
                durationTicks(settings.poisonDuration()),
                0,
                false,
                true,
                true));
    }

    private static int durationTicks(java.time.Duration duration) {
        return Math.toIntExact(Math.max(1L, (duration.toMillis() + 49L) / 50L));
    }
}
