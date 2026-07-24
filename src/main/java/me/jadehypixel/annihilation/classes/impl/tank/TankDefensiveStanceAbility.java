package me.jadehypixel.annihilation.classes.impl.tank;

import io.papermc.paper.event.player.PlayerStopUsingItemEvent;
import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.combat.FinalDamageScaler;
import me.jadehypixel.annihilation.combat.PlayerDamageSourceResolver;
import me.jadehypixel.annihilation.movement.MovementLockService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

final class TankDefensiveStanceAbility implements Listener {
    private static final int EXHAUSTION_EFFECT_TICKS = 20 * 60;
    private static final int EXHAUSTION_SLOWNESS_AMPLIFIER = 255;
    private static final int EXHAUSTION_JUMP_AMPLIFIER = 128;

    private final ClassEnvironment environment;
    private final TankSettings settings;
    private final ClassItemId defensiveShieldId;
    private final Predicate<Player> blockingProbe;
    private final Map<UUID, TankState> states = new HashMap<>();
    private final ScheduledTask ticker;
    private int presentationTick;

    TankDefensiveStanceAbility(
            ClassEnvironment environment,
            TankSettings settings,
            ClassItemId defensiveShieldId,
            Predicate<Player> blockingProbe
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.defensiveShieldId = Objects.requireNonNull(
                defensiveShieldId, "defensiveShieldId");
        this.blockingProbe = Objects.requireNonNull(blockingProbe, "blockingProbe");
        ticker = environment.scheduler().runRepeating(1L, 1L, this::tick);
    }

    void onEquip(UUID playerId) {
        states.put(Objects.requireNonNull(playerId, "playerId"),
                new TankState(settings.maximumStamina()));
    }

    void onUnequip(UUID playerId) {
        removeState(Objects.requireNonNull(playerId, "playerId"));
    }

    void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(states.keySet())) {
            removeState(playerId);
        }
        states.clear();
    }

    double stamina(UUID playerId) {
        TankState state = states.get(Objects.requireNonNull(playerId, "playerId"));
        return state == null ? settings.maximumStamina() : state.stamina;
    }

    boolean isDefending(UUID playerId) {
        TankState state = states.get(Objects.requireNonNull(playerId, "playerId"));
        return state != null && state.defending;
    }

    boolean isDevastatingEdgeReady(UUID playerId) {
        TankState state = states.get(Objects.requireNonNull(playerId, "playerId"));
        return state != null && state.edgeTicksRemaining > 0;
    }

    boolean isExhausted(UUID playerId) {
        TankState state = states.get(Objects.requireNonNull(playerId, "playerId"));
        return state != null && state.exhaustionLock != null;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || !isTank(event.getPlayer())
                || !isSword(event.getItem())
                || !hasDefensiveShield(event.getPlayer())) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        event.setUseInteractedBlock(Event.Result.DENY);
        beginDefending(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onStopUsingItem(PlayerStopUsingItemEvent event) {
        TankState state = states.get(event.getPlayer().getUniqueId());
        if (state != null && state.defending) {
            finishDefending(event.getPlayer(), state, true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        TankState state = states.get(victim.getUniqueId());
        if (state != null && state.defending) {
            defendTank(event, victim, state);
            return;
        }
        if (event instanceof EntityDamageByEntityEvent byEntity
                && byEntity.getDamager() instanceof Arrow
                && protectedByPhalanx(victim)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onArrowCombust(EntityCombustByEntityEvent event) {
        if (event.getCombuster() instanceof Arrow
                && event.getEntity() instanceof Player victim
                && protectedByPhalanx(victim)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMeleeDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)
                || !(event.getEntity() instanceof Player victim)
                || (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK
                && event.getCause() != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK)
                || event.getFinalDamage() <= 0.0D
                || !isTank(attacker)
                || !environment.teams().areEnemies(
                attacker.getUniqueId(), victim.getUniqueId())) {
            return;
        }
        TankState state = states.get(attacker.getUniqueId());
        if (state == null || state.edgeTicksRemaining <= 0) {
            return;
        }
        state.edgeTicksRemaining = 0;
        FinalDamageScaler.multiply(event, settings.devastatingEdgeMultiplier());
        attacker.sendActionBar(Component.text("Devastating Edge!", NamedTextColor.GOLD));
    }

    private void beginDefending(Player player) {
        TankState state = states.computeIfAbsent(
                player.getUniqueId(), ignored -> new TankState(settings.maximumStamina()));
        if (state.defending) {
            return;
        }
        if (state.stamina <= 0.0D || state.exhaustionLock != null) {
            player.sendActionBar(Component.text(
                    "Defensive Shield is exhausted.", NamedTextColor.RED));
            return;
        }
        state.defending = true;
        state.defendingTicks = 0;
        player.sendActionBar(staminaMessage(state.stamina, NamedTextColor.AQUA));
    }

    private void defendTank(EntityDamageEvent event, Player tank, TankState state) {
        if (TankRules.bypassesDefensiveStance(event.getCause())) {
            return;
        }
        double finalDamage = event.getFinalDamage();
        event.setCancelled(true);

        UUID attackerId = PlayerDamageSourceResolver.resolve(
                event, environment.fires()).orElse(null);
        if (attackerId == null
                || !environment.teams().areEnemies(tank.getUniqueId(), attackerId)) {
            return;
        }
        double drain = TankRules.staminaDrain(finalDamage, settings);
        state.stamina = Math.max(0.0D, state.stamina - drain);
        tank.sendActionBar(staminaMessage(
                state.stamina,
                state.stamina <= 0.0D ? NamedTextColor.RED : NamedTextColor.AQUA));
        if (state.stamina <= 0.0D) {
            finishDefending(tank, state, false);
            exhaust(tank, state);
        }
    }

    private void finishDefending(Player player, TankState state, boolean allowEdge) {
        if (!state.defending) {
            return;
        }
        state.defending = false;
        if (allowEdge && state.defendingTicks >= settings.devastatingEdgeChargeTicks()) {
            state.edgeTicksRemaining = settings.devastatingEdgeWindowTicks();
            player.sendActionBar(Component.text(
                    "Devastating Edge charged.", NamedTextColor.GOLD));
        }
        state.defendingTicks = 0;
    }

    private void exhaust(Player player, TankState state) {
        if (state.exhaustionLock != null) {
            return;
        }
        player.clearActiveItem();
        state.exhaustionLock = environment.movementLocks().lock(player.getUniqueId());
        state.slowness = new EffectLease(
                player,
                PotionEffectType.SLOWNESS,
                EXHAUSTION_SLOWNESS_AMPLIFIER);
        state.jump = new EffectLease(
                player,
                PotionEffectType.JUMP_BOOST,
                EXHAUSTION_JUMP_AMPLIFIER);
        player.sendActionBar(Component.text(
                "Stamina depleted - movement locked.", NamedTextColor.RED));
    }

    private void releaseExhaustion(Player player, TankState state) {
        if (state.exhaustionLock == null) {
            return;
        }
        state.exhaustionLock.close();
        state.exhaustionLock = null;
        state.slowness.close(player);
        state.slowness = null;
        state.jump.close(player);
        state.jump = null;
        player.sendActionBar(staminaMessage(state.stamina, NamedTextColor.GREEN));
    }

    private boolean protectedByPhalanx(Player victim) {
        for (Map.Entry<UUID, TankState> entry : states.entrySet()) {
            UUID tankId = entry.getKey();
            TankState state = entry.getValue();
            if (!state.defending
                    || tankId.equals(victim.getUniqueId())
                    || !environment.teams().areAllies(tankId, victim.getUniqueId())) {
                continue;
            }
            Player tank = Bukkit.getPlayer(tankId);
            if (tank != null
                    && tank.isOnline()
                    && !tank.isDead()
                    && tank.getWorld().equals(victim.getWorld())
                    && tank.getLocation().distanceSquared(victim.getLocation())
                    <= settings.phalanxRadius() * settings.phalanxRadius()) {
                return true;
            }
        }
        return false;
    }

    private void tick() {
        presentationTick++;
        for (Map.Entry<UUID, TankState> entry : new ArrayList<>(states.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            TankState state = entry.getValue();
            if (player == null || !player.isOnline() || !isTank(player)) {
                removeState(entry.getKey());
                continue;
            }
            if (state.defending) {
                if (!blockingProbe.test(player)
                        || !isSword(player.getInventory().getItemInMainHand())
                        || !hasDefensiveShield(player)) {
                    finishDefending(player, state, true);
                } else {
                    state.defendingTicks++;
                }
            } else if (state.stamina < settings.maximumStamina()) {
                state.stamina = TankRules.recoverStamina(state.stamina, settings);
                if (state.stamina >= Math.min(
                        settings.minimumStaminaDrain(), settings.maximumStamina())
                        && state.exhaustionLock != null) {
                    releaseExhaustion(player, state);
                }
            }
            if (state.edgeTicksRemaining > 0) {
                state.edgeTicksRemaining--;
                if (presentationTick % 5 == 0) {
                    player.getWorld().spawnParticle(
                            Particle.FLAME,
                            player.getEyeLocation().add(
                                    player.getLocation().getDirection().multiply(0.7D)),
                            2,
                            0.15D,
                            0.15D,
                            0.15D,
                            0.01D);
                }
            }
        }
    }

    private void removeState(UUID playerId) {
        TankState state = states.remove(playerId);
        if (state == null) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (state.exhaustionLock != null) {
            state.exhaustionLock.close();
        }
        if (player != null) {
            if (state.slowness != null) {
                state.slowness.close(player);
            }
            if (state.jump != null) {
                state.jump.close(player);
            }
        }
    }

    private boolean isTank(Player player) {
        return environment.activeClassGuard().isActive(player, OfficialClassIds.TANK);
    }

    private boolean hasDefensiveShield(Player player) {
        return environment.itemTagger().is(
                player.getInventory().getItemInOffHand(), defensiveShieldId);
    }

    private static boolean isSword(ItemStack item) {
        return item != null && item.getType().name().endsWith("_SWORD");
    }

    private Component staminaMessage(double stamina, NamedTextColor color) {
        return Component.text(
                "Stamina: " + format(stamina) + "/" + format(settings.maximumStamina()),
                color);
    }

    private static String format(double value) {
        double rounded = Math.ceil(value * 10.0D) / 10.0D;
        return rounded == Math.rint(rounded)
                ? Long.toString(Math.round(rounded))
                : Double.toString(rounded);
    }

    private static final class TankState {
        private double stamina;
        private boolean defending;
        private int defendingTicks;
        private int edgeTicksRemaining;
        private MovementLockService.Registration exhaustionLock;
        private EffectLease slowness;
        private EffectLease jump;

        private TankState(double stamina) {
            this.stamina = stamina;
        }
    }

    private static final class EffectLease {
        private final PotionEffectType type;
        private final int amplifier;
        private final PotionEffect previous;
        private final boolean applied;

        private EffectLease(Player player, PotionEffectType type, int amplifier) {
            this.type = type;
            this.amplifier = amplifier;
            previous = player.getPotionEffect(type);
            applied = player.addPotionEffect(new PotionEffect(
                    type,
                    EXHAUSTION_EFFECT_TICKS,
                    amplifier,
                    false,
                    false,
                    false));
        }

        private void close(Player player) {
            PotionEffect current = player.getPotionEffect(type);
            if (!applied || current == null || current.getAmplifier() != amplifier) {
                return;
            }
            player.removePotionEffect(type);
            if (previous != null) {
                player.addPotionEffect(previous);
            }
        }
    }
}
