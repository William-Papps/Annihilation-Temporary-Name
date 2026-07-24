package me.jadehypixel.annihilation.classes.impl.spider;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.bukkit.EntityEffect;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Objects;

/** Fatal-fall rescue added to Spider in Ambitious Europium 3.1.0. */
final class SpiderLandingGraceAbility implements Listener {
    private final ClassEnvironment environment;
    private final SpiderSettings settings;

    SpiderLandingGraceAbility(ClassEnvironment environment, SpiderSettings settings) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFatalFall(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL
                || !(event.getEntity() instanceof Player player)
                || !environment.activeClassGuard().isActive(player, OfficialClassIds.SPIDER)
                || !SpiderLandingGraceRules.isFatal(
                player.getHealth(), player.getAbsorptionAmount(), event.getFinalDamage())) {
            return;
        }

        AttributeInstance maximumHealth = player.getAttribute(Attribute.MAX_HEALTH);
        if (maximumHealth == null) {
            return;
        }
        event.setCancelled(true);
        player.setAbsorptionAmount(0.0D);
        player.setHealth(SpiderLandingGraceRules.survivingHealth(
                settings.landingHealth(), maximumHealth.getValue()));
        player.setFallDistance(0.0F);
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.ABSORPTION,
                settings.absorptionTicks(),
                settings.landingEffectAmplifier(),
                false,
                true,
                true));
        player.setAbsorptionAmount(Math.max(
                player.getAbsorptionAmount(), settings.landingEffectLevel() * 4.0D));
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.REGENERATION,
                settings.regenerationTicks(),
                settings.landingEffectAmplifier(),
                false,
                true,
                true));
        player.playEffect(EntityEffect.PROTECTED_FROM_DEATH);
    }
}
