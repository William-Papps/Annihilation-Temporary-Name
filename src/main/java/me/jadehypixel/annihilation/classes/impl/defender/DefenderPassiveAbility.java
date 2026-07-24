package me.jadehypixel.annihilation.classes.impl.defender;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Owns Defender's Nexus-local Regeneration and maximum-health modifier. */
final class DefenderPassiveAbility implements Listener {
    private final ClassEnvironment environment;
    private final DefenderSettings settings;
    private final NamespacedKey maximumHealthKey;
    private final Map<UUID, Double> appliedHealthBonuses = new HashMap<>();
    private final Set<UUID> ownedRegeneration = new HashSet<>();
    private final Set<UUID> mutatingRegeneration = new HashSet<>();

    DefenderPassiveAbility(ClassEnvironment environment, DefenderSettings settings) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        maximumHealthKey = new NamespacedKey(
                environment.plugin(), "defender_nexus_health");
        environment.scheduler().runRepeating(
                1L, settings.passivePeriodTicks(), this::synchronizeOnlineDefenders);
    }

    void synchronize(Player player) {
        Player checked = Objects.requireNonNull(player, "player");
        if (!environment.activeClassGuard().isActive(checked, OfficialClassIds.DEFENDER)) {
            clear(checked);
            return;
        }
        Optional<NexusSnapshot> snapshot = environment.teams().teamOf(checked.getUniqueId())
                .flatMap(environment.nexuses()::snapshot)
                .filter(nexus -> nexus.currentHealth() > 0);
        if (snapshot.isEmpty()
                || !DefenderRules.isWithinNexusRadius(
                        checked.getLocation(), snapshot.orElseThrow(), settings.nexusRadius())) {
            clear(checked);
            return;
        }

        applyMaximumHealth(checked, DefenderRules.maximumHealthBonus(
                snapshot.orElseThrow(), settings.missingHealthRatio()));
        applyRegeneration(checked);
    }

    void clear(Player player) {
        Player checked = Objects.requireNonNull(player, "player");
        removeMaximumHealth(checked);
        removeOwnedRegeneration(checked);
    }

    void clearRound() {
        for (UUID playerId : Set.copyOf(appliedHealthBonuses.keySet())) {
            Player player = environment.plugin().getServer().getPlayer(playerId);
            if (player != null) {
                removeMaximumHealth(player);
            }
        }
        for (UUID playerId : Set.copyOf(ownedRegeneration)) {
            Player player = environment.plugin().getServer().getPlayer(playerId);
            if (player != null) {
                removeOwnedRegeneration(player);
            }
        }
        appliedHealthBonuses.clear();
        ownedRegeneration.clear();
        mutatingRegeneration.clear();
    }

    double appliedBonus(UUID playerId) {
        return appliedHealthBonuses.getOrDefault(
                Objects.requireNonNull(playerId, "playerId"), 0.0D);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPotionEffectChange(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || event.getModifiedType() != PotionEffectType.REGENERATION
                || mutatingRegeneration.contains(player.getUniqueId())) {
            return;
        }
        ownedRegeneration.remove(player.getUniqueId());
    }

    private void synchronizeOnlineDefenders() {
        for (Player player : environment.plugin().getServer().getOnlinePlayers()) {
            if (environment.activeClassGuard().isActive(player, OfficialClassIds.DEFENDER)) {
                synchronize(player);
            } else if (appliedHealthBonuses.containsKey(player.getUniqueId())
                    || ownedRegeneration.contains(player.getUniqueId())) {
                clear(player);
            }
        }
    }

    private void applyMaximumHealth(Player player, double bonus) {
        AttributeInstance maximumHealth = player.getAttribute(Attribute.MAX_HEALTH);
        if (maximumHealth == null) {
            appliedHealthBonuses.remove(player.getUniqueId());
            return;
        }
        double current = appliedHealthBonuses.getOrDefault(player.getUniqueId(), 0.0D);
        if (Double.compare(current, bonus) == 0
                && maximumHealth.getModifier(maximumHealthKey) != null) {
            return;
        }

        maximumHealth.removeModifier(maximumHealthKey);
        if (bonus > 0.0D) {
            maximumHealth.addTransientModifier(new AttributeModifier(
                    maximumHealthKey,
                    bonus,
                    AttributeModifier.Operation.ADD_NUMBER));
            appliedHealthBonuses.put(player.getUniqueId(), bonus);
        } else {
            appliedHealthBonuses.remove(player.getUniqueId());
        }
        clampHealth(player, maximumHealth);
    }

    private void removeMaximumHealth(Player player) {
        AttributeInstance maximumHealth = player.getAttribute(Attribute.MAX_HEALTH);
        if (maximumHealth != null) {
            maximumHealth.removeModifier(maximumHealthKey);
            clampHealth(player, maximumHealth);
        }
        appliedHealthBonuses.remove(player.getUniqueId());
    }

    private void applyRegeneration(Player player) {
        UUID playerId = player.getUniqueId();
        PotionEffect current = player.getPotionEffect(PotionEffectType.REGENERATION);
        if (!ownedRegeneration.contains(playerId)) {
            if (current != null) {
                return;
            }
            mutateRegeneration(playerId, () -> {
                if (player.addPotionEffect(regenerationEffect())) {
                    ownedRegeneration.add(playerId);
                }
            });
            return;
        }

        if (current == null || current.getAmplifier() != 0) {
            ownedRegeneration.remove(playerId);
            return;
        }
        if (current.getDuration() <= settings.passivePeriodTicks() * 2) {
            mutateRegeneration(playerId, () -> player.addPotionEffect(regenerationEffect()));
        }
    }

    private void removeOwnedRegeneration(Player player) {
        UUID playerId = player.getUniqueId();
        if (!ownedRegeneration.remove(playerId)) {
            return;
        }
        PotionEffect current = player.getPotionEffect(PotionEffectType.REGENERATION);
        if (current != null && current.getAmplifier() == 0) {
            mutateRegeneration(playerId,
                    () -> player.removePotionEffect(PotionEffectType.REGENERATION));
        }
    }

    private PotionEffect regenerationEffect() {
        return new PotionEffect(
                PotionEffectType.REGENERATION,
                settings.regenerationDurationTicks(),
                0,
                false,
                true,
                true);
    }

    private void mutateRegeneration(UUID playerId, Runnable mutation) {
        mutatingRegeneration.add(playerId);
        try {
            mutation.run();
        } finally {
            mutatingRegeneration.remove(playerId);
        }
    }

    private static void clampHealth(Player player, AttributeInstance maximumHealth) {
        if (player.getHealth() > maximumHealth.getValue()) {
            player.setHealth(maximumHealth.getValue());
        }
    }
}
