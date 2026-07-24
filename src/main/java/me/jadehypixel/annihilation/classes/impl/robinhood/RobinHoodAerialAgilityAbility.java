package me.jadehypixel.annihilation.classes.impl.robinhood;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class RobinHoodAerialAgilityAbility implements Listener {
    private static final String COOLDOWN_ID = "aerial_agility";

    private final ClassEnvironment environment;
    private final RobinHoodSettings settings;
    private final ClassItemId abilityItemId;
    private final Map<UUID, AerialSession> sessions = new HashMap<>();

    RobinHoodAerialAgilityAbility(
            ClassEnvironment environment,
            RobinHoodSettings settings,
            ClassItemId abilityItemId
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.abilityItemId = Objects.requireNonNull(abilityItemId, "abilityItemId");
    }

    void onUnequip(UUID playerId, UnequipReason reason) {
        finish(playerId, reason == UnequipReason.CLASS_CHANGE);
    }

    void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(sessions.keySet())) {
            finish(playerId, false);
        }
    }

    boolean isActive(UUID playerId) {
        return sessions.containsKey(Objects.requireNonNull(playerId, "playerId"));
    }

    Duration cooldownRemaining(UUID playerId) {
        return environment.cooldowns().remaining(cooldown(playerId));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAbilityItem(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.ROBIN_HOOD)
                || !environment.itemTagger().is(event.getItem(), abilityItemId)) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        event.setCancelled(true);
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);

        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        if (sessions.containsKey(playerId)) {
            finish(playerId, true);
            player.sendActionBar(Component.text(
                    "Aerial Agility cancelled.", NamedTextColor.YELLOW));
            return;
        }

        CooldownKey cooldown = cooldown(playerId);
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    player, "Aerial Agility", environment.cooldowns().remaining(cooldown));
            return;
        }

        PotionEffect previous = player.getPotionEffect(PotionEffectType.SLOW_FALLING);
        PotionEffect applied = new PotionEffect(
                PotionEffectType.SLOW_FALLING,
                settings.aerialAgilityTicks(),
                0,
                false,
                true,
                true);
        player.addPotionEffect(applied);
        AerialSession session = new AerialSession(previous, Bukkit.getCurrentTick(), applied);
        sessions.put(playerId, session);
        session.expiryTask = environment.scheduler().runLater(
                settings.aerialAgilityTicks(),
                () -> finish(playerId, true));
        environment.cooldowns().start(cooldown, settings.aerialAgilityCooldown());
        player.sendActionBar(Component.text(
                "Aerial Agility active.", NamedTextColor.GREEN));
    }

    private void finish(UUID playerId, boolean restorePrevious) {
        AerialSession session = sessions.remove(playerId);
        if (session == null) {
            return;
        }
        if (session.expiryTask != null && !session.expiryTask.isCancelled()) {
            session.expiryTask.cancel();
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) {
            return;
        }
        PotionEffect current = player.getPotionEffect(PotionEffectType.SLOW_FALLING);
        if (!session.looksOwned(current)) {
            return;
        }
        player.removePotionEffect(PotionEffectType.SLOW_FALLING);
        if (!restorePrevious || session.previousEffect == null) {
            return;
        }
        int elapsedTicks = Math.max(0, Bukkit.getCurrentTick() - session.activationTick);
        int remainingTicks = session.previousEffect.getDuration() - elapsedTicks;
        if (remainingTicks > 0) {
            player.addPotionEffect(new PotionEffect(
                    session.previousEffect.getType(),
                    remainingTicks,
                    session.previousEffect.getAmplifier(),
                    session.previousEffect.isAmbient(),
                    session.previousEffect.hasParticles(),
                    session.previousEffect.hasIcon()));
        }
    }

    private static CooldownKey cooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.ROBIN_HOOD,
                COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static final class AerialSession {
        private final PotionEffect previousEffect;
        private final int activationTick;
        private final PotionEffect appliedEffect;
        private ScheduledTask expiryTask;

        private AerialSession(
                PotionEffect previousEffect,
                int activationTick,
                PotionEffect appliedEffect
        ) {
            this.previousEffect = previousEffect;
            this.activationTick = activationTick;
            this.appliedEffect = appliedEffect;
        }

        private boolean looksOwned(PotionEffect current) {
            return current != null
                    && current.getAmplifier() == appliedEffect.getAmplifier()
                    && current.getDuration() <= appliedEffect.getDuration()
                    && current.isAmbient() == appliedEffect.isAmbient()
                    && current.hasParticles() == appliedEffect.hasParticles()
                    && current.hasIcon() == appliedEffect.hasIcon();
        }
    }
}
