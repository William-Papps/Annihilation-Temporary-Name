package me.jadehypixel.annihilation.boss.item;

import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.concurrent.ThreadLocalRandom;

/** Stable-ID melee damage normalization and chance-based weapon procs. */
public final class MeleeProcService implements Listener {
    private static final double SHARP_X_GOLDEN_HOE_DAMAGE = 6.5D;
    private static final double SHARP_III_DIAMOND_SWORD_DAMAGE = 9.0D;
    private final SpecialItemContext context;

    public MeleeProcService(SpecialItemContext context) {
        this.context = context;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMelee(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)
                || !(event.getEntity() instanceof Player victim)
                || !event.getDamageSource().getDamageType().equals(DamageType.PLAYER_ATTACK)
                || !context.validEnemy(attacker, victim)) {
            return;
        }
        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        SpecialItemId id = context.tagger().identify(weapon).orElse(null);
        if (id == null) {
            return;
        }
        switch (id) {
            case SWORD_OF_VENOM -> venom(victim);
            case DOOMCARVER -> doom(victim);
            case GLUTTONS_EDGE -> glutton(attacker, victim);
            case REAPERS_SCYTHE -> event.setDamage(event.getDamage()
                    * SHARP_III_DIAMOND_SWORD_DAMAGE / SHARP_X_GOLDEN_HOE_DAMAGE);
            default -> {
            }
        }
    }

    private void venom(Player victim) {
        BossItemSettings settings = context.settings().get();
        if (ThreadLocalRandom.current().nextDouble() < settings.venomChance()) {
            victim.addPotionEffect(new PotionEffect(
                    PotionEffectType.POISON,
                    Math.toIntExact(settings.venomDuration().toMillis() / 50L),
                    1, false, true, true));
        }
    }

    private static void doom(Player victim) {
        if (ThreadLocalRandom.current().nextDouble() >= 0.10D) {
            return;
        }
        victim.addPotionEffect(effect(PotionEffectType.WITHER, 100, 0));
        victim.addPotionEffect(effect(PotionEffectType.SLOWNESS, 100, 0));
        victim.addPotionEffect(effect(PotionEffectType.BLINDNESS, 100, 0));
    }

    private static void glutton(Player attacker, Player victim) {
        if (victim.getFoodLevel() <= 0
                || ThreadLocalRandom.current().nextDouble() >= 0.15D) {
            return;
        }
        int stolen = Math.min(2, victim.getFoodLevel());
        victim.setFoodLevel(victim.getFoodLevel() - stolen);
        attacker.setFoodLevel(Math.min(20, attacker.getFoodLevel() + stolen));
        attacker.setSaturation(Math.min(
                attacker.getFoodLevel(), attacker.getSaturation() + 2.0F));
    }

    private static PotionEffect effect(
            PotionEffectType type,
            int duration,
            int amplifier
    ) {
        return new PotionEffect(type, duration, amplifier, false, true, true);
    }
}
