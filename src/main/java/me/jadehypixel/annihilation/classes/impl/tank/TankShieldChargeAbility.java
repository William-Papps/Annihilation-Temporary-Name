package me.jadehypixel.annihilation.classes.impl.tank;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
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
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

final class TankShieldChargeAbility implements Listener {
    private static final String COOLDOWN_ID = "shield_charge";

    private final ClassEnvironment environment;
    private final TankSettings settings;
    private final ClassItemId chargeItemId;
    private final Map<UUID, ChargeSession> sessions = new HashMap<>();
    private final ScheduledTask ticker;

    TankShieldChargeAbility(
            ClassEnvironment environment,
            TankSettings settings,
            ClassItemId chargeItemId
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.chargeItemId = Objects.requireNonNull(chargeItemId, "chargeItemId");
        ticker = environment.scheduler().runRepeating(1L, 1L, this::tick);
    }

    void onUnequip(UUID playerId) {
        finish(Objects.requireNonNull(playerId, "playerId"), true);
    }

    void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(sessions.keySet())) {
            finish(playerId, true);
        }
        sessions.clear();
    }

    boolean isCharging(UUID playerId) {
        return sessions.containsKey(Objects.requireNonNull(playerId, "playerId"));
    }

    Duration cooldownRemaining(UUID playerId) {
        return environment.cooldowns().remaining(cooldown(playerId));
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.TANK)
                || !environment.itemTagger().is(event.getItem(), chargeItemId)) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        activate(event.getPlayer());
    }

    private void activate(Player player) {
        if (environment.movementStatuses().isImmobilized(player.getUniqueId())) {
            player.sendActionBar(Component.text(
                    "You cannot Shield Charge while immobilized.", NamedTextColor.RED));
            return;
        }
        CooldownKey cooldown = cooldown(player.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    player, "Shield Charge", environment.cooldowns().remaining(cooldown));
            return;
        }

        Vector direction = horizontalDirection(player);
        if (direction.lengthSquared() <= 0.000_001D) {
            player.sendActionBar(Component.text(
                    "Look forward to Shield Charge.", NamedTextColor.RED));
            return;
        }
        direction.normalize();
        environment.cooldowns().start(cooldown, settings.shieldChargeCooldown());
        ChargeSession previous = sessions.put(
                player.getUniqueId(),
                new ChargeSession(player.getLocation(), direction));
        if (previous != null) {
            stopHorizontalVelocity(player);
        }
        Vector velocity = direction.clone().multiply(settings.shieldChargeVelocity());
        velocity.setY(Math.max(player.getVelocity().getY(), 0.1D));
        player.setVelocity(velocity);
        player.getWorld().playSound(
                player.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.0F, 0.7F);
        player.sendActionBar(Component.text("Shield Charge!", NamedTextColor.AQUA));
        hitNearbyEnemies(player, sessions.get(player.getUniqueId()));
    }

    private void tick() {
        for (Map.Entry<UUID, ChargeSession> entry
                : new ArrayList<>(sessions.entrySet())) {
            UUID playerId = entry.getKey();
            ChargeSession session = entry.getValue();
            Player player = Bukkit.getPlayer(playerId);
            if (player == null
                    || !player.isOnline()
                    || player.isDead()
                    || !environment.activeClassGuard().isActive(
                    player, OfficialClassIds.TANK)
                    || !player.getWorld().equals(session.origin.getWorld())) {
                finish(playerId, true);
                continue;
            }
            session.elapsedTicks++;
            hitNearbyEnemies(player, session);
            if (session.elapsedTicks >= settings.shieldChargeMaximumTicks()
                    || player.getLocation().distanceSquared(session.origin)
                    >= settings.shieldChargeDistance() * settings.shieldChargeDistance()) {
                finish(playerId, true);
            }
        }
    }

    private void hitNearbyEnemies(Player tank, ChargeSession session) {
        double radius = settings.shieldChargeHitRadius();
        double radiusSquared = radius * radius;
        for (Entity nearby : tank.getNearbyEntities(radius, radius, radius)) {
            if (!(nearby instanceof Player target)
                    || target.isDead()
                    || session.hitPlayers.contains(target.getUniqueId())
                    || tank.getLocation().distanceSquared(target.getLocation()) > radiusSquared
                    || !environment.teams().areEnemies(
                    tank.getUniqueId(), target.getUniqueId())) {
                continue;
            }
            session.hitPlayers.add(target.getUniqueId());
            environment.combat().damage(tank, target, new ClassDamage(
                    settings.shieldChargeDamage(),
                    DamageKind.PHYSICAL,
                    false,
                    false,
                    true));
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.NAUSEA,
                    settings.shieldChargeConfusionTicks(),
                    settings.shieldChargeConfusionAmplifier(),
                    false,
                    true,
                    true));
            if (!environment.movementStatuses().isMovementImmune(target.getUniqueId())) {
                Vector knockback = session.direction.clone()
                        .multiply(settings.shieldChargeKnockback())
                        .setY(settings.shieldChargeVerticalKnockback());
                target.setVelocity(knockback);
            }
        }
    }

    private void finish(UUID playerId, boolean stopVelocity) {
        if (sessions.remove(playerId) == null || !stopVelocity) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            stopHorizontalVelocity(player);
        }
    }

    private static void stopHorizontalVelocity(Player player) {
        Vector velocity = player.getVelocity();
        player.setVelocity(new Vector(0.0D, velocity.getY(), 0.0D));
    }

    private static Vector horizontalDirection(Player player) {
        Vector direction = player.getLocation().getDirection();
        direction.setY(0.0D);
        return direction;
    }

    private static CooldownKey cooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.TANK,
                COOLDOWN_ID,
                CooldownScope.PLAYER,
                Objects.requireNonNull(playerId, "playerId").toString());
    }

    private static final class ChargeSession {
        private final Location origin;
        private final Vector direction;
        private final Set<UUID> hitPlayers = new HashSet<>();
        private int elapsedTicks;

        private ChargeSession(Location origin, Vector direction) {
            this.origin = origin.clone();
            this.direction = direction.clone();
        }
    }
}
