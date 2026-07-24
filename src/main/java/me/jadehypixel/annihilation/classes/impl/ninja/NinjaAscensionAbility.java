package me.jadehypixel.annihilation.classes.impl.ninja;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class NinjaAscensionAbility implements Listener {
    private static final String COOLDOWN_ID = "masterful_ascension";
    private static final long REFRESH_TICKS = 20L;

    private final ClassEnvironment environment;
    private final NinjaSettings settings;
    private final ClassItemId ascensionId;
    private final Map<UUID, AscensionSession> sessions = new HashMap<>();
    private final ScheduledTask ticker;

    NinjaAscensionAbility(
            ClassEnvironment environment,
            NinjaSettings settings,
            ClassItemId ascensionId
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.ascensionId = Objects.requireNonNull(ascensionId, "ascensionId");
        ticker = environment.scheduler().runRepeating(
                REFRESH_TICKS, REFRESH_TICKS, this::refreshAll);
    }

    void onUnequip(UUID playerId) {
        disable(Objects.requireNonNull(playerId, "playerId"), false);
    }

    void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(sessions.keySet())) {
            disable(playerId, false);
        }
        sessions.clear();
    }

    boolean isEnabled(UUID playerId) {
        return sessions.containsKey(playerId);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        if (event.useItemInHand() == Event.Result.DENY
                || event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.NINJA)
                || !environment.itemTagger().is(event.getItem(), ascensionId)) {
            return;
        }
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        event.setCancelled(true);
        toggle(event.getPlayer());
    }

    private void toggle(Player player) {
        CooldownKey key = cooldown(player.getUniqueId());
        if (!environment.cooldowns().isReady(key)) {
            environment.cooldownDisplay().show(
                    player, "Masterful Ascension", environment.cooldowns().remaining(key));
            return;
        }
        if (sessions.containsKey(player.getUniqueId())) {
            disable(player.getUniqueId(), true);
            player.sendActionBar(Component.text(
                    "Masterful Ascension disabled.", NamedTextColor.GRAY));
        } else {
            AscensionSession session = new AscensionSession(
                    player.getPotionEffect(PotionEffectType.JUMP_BOOST));
            sessions.put(player.getUniqueId(), session);
            refresh(player, session);
            environment.cooldowns().start(key, settings.ascensionToggleLock());
            player.sendActionBar(Component.text(
                    "Masterful Ascension enabled.", NamedTextColor.GREEN));
        }
    }

    private void refreshAll() {
        for (Map.Entry<UUID, AscensionSession> entry : new ArrayList<>(sessions.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null
                    || !player.isOnline()
                    || !environment.activeClassGuard().isActive(player, OfficialClassIds.NINJA)) {
                disable(entry.getKey(), false);
                continue;
            }
            entry.getValue().elapsedTicks = Math.addExact(
                    entry.getValue().elapsedTicks, Math.toIntExact(REFRESH_TICKS));
            refresh(player, entry.getValue());
        }
    }

    private void refresh(Player player, AscensionSession session) {
        int amplifier = settings.ascensionJumpLevel() - 1;
        PotionEffect current = player.getPotionEffect(PotionEffectType.JUMP_BOOST);
        if (current != null && current.getAmplifier() >= amplifier) {
            return;
        }
        session.applied |= player.addPotionEffect(new PotionEffect(
                PotionEffectType.JUMP_BOOST,
                PotionEffect.INFINITE_DURATION,
                amplifier,
                true,
                false,
                false));
    }

    private void disable(UUID playerId, boolean beginLock) {
        AscensionSession session = sessions.remove(playerId);
        if (session == null) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player != null && session.applied) {
            PotionEffect current = player.getPotionEffect(PotionEffectType.JUMP_BOOST);
            EffectStrip stripped = stripOwnedEffect(
                    current, settings.ascensionJumpLevel() - 1);
            if (stripped.removed()) {
                player.removePotionEffect(PotionEffectType.JUMP_BOOST);
                if (stripped.effect() != null) {
                    player.addPotionEffect(stripped.effect());
                } else {
                    restorePrevious(player, session);
                }
            }
        }
        if (beginLock) {
            environment.cooldowns().start(cooldown(playerId), settings.ascensionToggleLock());
        }
    }

    private static EffectStrip stripOwnedEffect(PotionEffect effect, int amplifier) {
        if (effect == null) {
            return new EffectStrip(null, false);
        }
        if (effect.isInfinite() && effect.getAmplifier() == amplifier) {
            return new EffectStrip(effect.getHiddenPotionEffect(), true);
        }
        EffectStrip hidden = stripOwnedEffect(effect.getHiddenPotionEffect(), amplifier);
        if (!hidden.removed()) {
            return new EffectStrip(effect, false);
        }
        return new EffectStrip(new PotionEffect(
                effect.getType(),
                effect.getDuration(),
                effect.getAmplifier(),
                effect.isAmbient(),
                effect.hasParticles(),
                effect.hasIcon(),
                hidden.effect()), true);
    }

    private static void restorePrevious(Player player, AscensionSession session) {
        PotionEffect previous = session.previous;
        if (previous == null) {
            return;
        }
        int remaining = previous.isInfinite()
                ? PotionEffect.INFINITE_DURATION
                : previous.getDuration() - session.elapsedTicks;
        if (remaining > 0 || remaining == PotionEffect.INFINITE_DURATION) {
            player.addPotionEffect(previous.withDuration(remaining));
        }
    }

    private static CooldownKey cooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.NINJA,
                COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static final class AscensionSession {
        private final PotionEffect previous;
        private int elapsedTicks;
        private boolean applied;

        private AscensionSession(PotionEffect previous) {
            this.previous = previous;
        }
    }

    private record EffectStrip(PotionEffect effect, boolean removed) {
    }
}
