package me.jadehypixel.annihilation.classes.impl.bard;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Preserves the visible Weakness III effect while correcting modern vanilla's attack penalty to
 * Shotbow's published -1.5 attack damage. The transient modifier exists only while this class owns
 * the effect; milk, replacement effects, death, logout, and round cleanup reconcile it.
 */
final class BardWeaknessCompensation implements Listener {
    static final int INTIMIDATE_AMPLIFIER = 2;

    private final ClassEnvironment environment;
    private final NamespacedKey modifierKey;
    private final double compensationAmount;
    private final Set<UUID> ownedWeakness = new HashSet<>();
    private final Set<UUID> removeEffectOnJoin = new HashSet<>();

    BardWeaknessCompensation(ClassEnvironment environment, BardSettings settings) {
        this.environment = Objects.requireNonNull(environment, "environment");
        BardSettings checkedSettings = Objects.requireNonNull(settings, "settings");
        modifierKey = new NamespacedKey(
                environment.plugin(), "bard_intimidate_compensation");
        double nativeAmount = nativeWeaknessAmount();
        compensationAmount = compensationAmount(
                nativeAmount, checkedSettings.intimidateAttackDamagePenalty());
        environment.scheduler().runRepeating(
                checkedSettings.effectPeriodTicks(),
                checkedSettings.effectPeriodTicks(),
                this::reconcileOnlinePlayers);
    }

    void track(Player player) {
        Player checked = Objects.requireNonNull(player, "player");
        ownedWeakness.add(checked.getUniqueId());
        install(checked);
    }

    void clearRound() {
        for (UUID playerId : Set.copyOf(ownedWeakness)) {
            Player player = environment.plugin().getServer().getPlayer(playerId);
            if (player == null) {
                removeEffectOnJoin.add(playerId);
                continue;
            }
            removeModifier(player);
            PotionEffect effect = player.getPotionEffect(PotionEffectType.WEAKNESS);
            if (isOwnedShape(effect)) {
                player.removePotionEffect(PotionEffectType.WEAKNESS);
            }
        }
        ownedWeakness.clear();
    }

    boolean isTracking(UUID playerId) {
        return ownedWeakness.contains(Objects.requireNonNull(playerId, "playerId"));
    }

    double compensationAmount() {
        return compensationAmount;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPotionEffectChange(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || event.getModifiedType() != PotionEffectType.WEAKNESS
                || !ownedWeakness.contains(player.getUniqueId())) {
            return;
        }
        // The Bard add event fires before track(), so every later mutation ends our ownership.
        ownedWeakness.remove(player.getUniqueId());
        removeModifier(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        ownedWeakness.remove(event.getPlayer().getUniqueId());
        removeModifier(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (ownedWeakness.contains(event.getPlayer().getUniqueId())) {
            removeModifier(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        if (removeEffectOnJoin.remove(playerId)) {
            player.removePotionEffect(PotionEffectType.WEAKNESS);
            removeModifier(player);
            return;
        }
        if (!ownedWeakness.contains(playerId)) {
            return;
        }
        if (isOwnedShape(player.getPotionEffect(PotionEffectType.WEAKNESS))) {
            install(player);
        } else {
            ownedWeakness.remove(playerId);
        }
    }

    private void reconcileOnlinePlayers() {
        for (UUID playerId : Set.copyOf(ownedWeakness)) {
            Player player = environment.plugin().getServer().getPlayer(playerId);
            if (player == null) {
                continue;
            }
            if (!isOwnedShape(player.getPotionEffect(PotionEffectType.WEAKNESS))) {
                ownedWeakness.remove(playerId);
                removeModifier(player);
            }
        }
    }

    private void install(Player player) {
        AttributeInstance attackDamage = player.getAttribute(Attribute.ATTACK_DAMAGE);
        if (attackDamage == null) {
            return;
        }
        attackDamage.removeModifier(modifierKey);
        if (compensationAmount != 0.0D) {
            attackDamage.addTransientModifier(new AttributeModifier(
                    modifierKey,
                    compensationAmount,
                    AttributeModifier.Operation.ADD_NUMBER));
        }
    }

    private void removeModifier(Player player) {
        AttributeInstance attackDamage = player.getAttribute(Attribute.ATTACK_DAMAGE);
        if (attackDamage != null) {
            attackDamage.removeModifier(modifierKey);
        }
    }

    private static boolean isOwnedShape(PotionEffect effect) {
        return effect != null && effect.getAmplifier() == INTIMIDATE_AMPLIFIER;
    }

    static double compensationAmount(double nativeAmount, double shotbowPenalty) {
        if (!Double.isFinite(nativeAmount) || !Double.isFinite(shotbowPenalty)
                || shotbowPenalty < 0.0D) {
            throw new IllegalArgumentException(
                    "Weakness amounts must be finite and the Shotbow penalty non-negative");
        }
        // Native amount is negative. The desired final modifier is -shotbowPenalty.
        return -shotbowPenalty - nativeAmount;
    }

    private static double nativeWeaknessAmount() {
        try {
            return PotionEffectType.WEAKNESS.getAttributeModifierAmount(
                    Attribute.ATTACK_DAMAGE, INTIMIDATE_AMPLIFIER);
        } catch (IllegalArgumentException incompleteTestRegistry) {
            // Vanilla Weakness subtracts four attack damage per effect level. Mock registries do
            // not currently publish that attribute entry, so retain the same deterministic value.
            return -4.0D * (INTIMIDATE_AMPLIFIER + 1);
        }
    }
}
