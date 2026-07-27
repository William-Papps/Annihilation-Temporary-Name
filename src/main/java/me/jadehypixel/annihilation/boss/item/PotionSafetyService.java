package me.jadehypixel.annihilation.boss.item;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PotionSplashEvent;

/** Ensures the tagged harmful Boss Shop potion cannot bypass friendly fire. */
public final class PotionSafetyService implements Listener {
    private final SpecialItemContext context;

    public PotionSafetyService(SpecialItemContext context) {
        this.context = context;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSplash(PotionSplashEvent event) {
        if (!context.tagger().is(
                event.getPotion().getItem(), SpecialItemId.SPLASH_POTION_OF_POISON)
                || !(event.getPotion().getShooter() instanceof Player shooter)) {
            return;
        }
        event.getAffectedEntities().stream()
                .filter(Player.class::isInstance)
                .map(Player.class::cast)
                .filter(target -> target.equals(shooter)
                        || context.teams().areAllies(
                        shooter.getUniqueId(), target.getUniqueId()))
                .forEach(target -> event.setIntensity(target, 0.0D));
    }
}
