package me.jadehypixel.annihilation.classes.impl.robinhood;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.combat.PlayerDamageSourceResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

final class RobinHoodSteedAbility implements Listener {
    private static final String DEATH_COOLDOWN_ID = "steed_death";
    private static final String REMOUNT_COOLDOWN_ID = "steed_remount";

    private final ClassEnvironment environment;
    private final RobinHoodSettings settings;
    private final ClassItemId steedItemId;
    private final Predicate<PotionEffectType> negativeEffect;
    private final Map<UUID, SteedState> states = new HashMap<>();
    private final Map<UUID, UUID> ownersByHorse = new HashMap<>();

    RobinHoodSteedAbility(
            ClassEnvironment environment,
            RobinHoodSettings settings,
            ClassItemId steedItemId,
            Predicate<PotionEffectType> negativeEffect
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.steedItemId = Objects.requireNonNull(steedItemId, "steedItemId");
        this.negativeEffect = Objects.requireNonNull(negativeEffect, "negativeEffect");
    }

    void onUnequip(UUID ownerId) {
        despawn(Objects.requireNonNull(ownerId, "ownerId"));
    }

    void onRoundEnd() {
        for (UUID ownerId : new ArrayList<>(states.keySet())) {
            despawn(ownerId);
        }
        states.clear();
        ownersByHorse.clear();
    }

    Optional<Horse> activeSteed(UUID ownerId) {
        SteedState state = states.get(Objects.requireNonNull(ownerId, "ownerId"));
        return Optional.ofNullable(state == null ? null : activeHorse(state));
    }

    double retainedHealth(UUID ownerId) {
        SteedState state = states.get(Objects.requireNonNull(ownerId, "ownerId"));
        return state == null ? settings.steedMaximumHealth() : state.retainedHealth;
    }

    Duration deathCooldownRemaining(UUID ownerId) {
        return environment.cooldowns().remaining(deathCooldown(ownerId));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSteedItem(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.ROBIN_HOOD)
                || !environment.itemTagger().is(event.getItem(), steedItemId)) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        event.setCancelled(true);
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);

        Player owner = event.getPlayer();
        SteedState state = states.computeIfAbsent(
                owner.getUniqueId(), ignored -> new SteedState(settings.steedMaximumHealth()));
        if (activeHorse(state) != null) {
            if (!state.dismissReady) {
                owner.sendActionBar(Component.text(
                        "Your steed cannot be dismissed yet.", NamedTextColor.RED));
                return;
            }
            despawn(owner.getUniqueId());
            owner.sendActionBar(Component.text("Steed dismissed.", NamedTextColor.YELLOW));
            return;
        }

        CooldownKey cooldown = deathCooldown(owner.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    owner, "Steed", environment.cooldowns().remaining(cooldown));
            return;
        }
        summon(owner, state);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSteedDamage(EntityDamageEvent event) {
        UUID ownerId = ownersByHorse.get(event.getEntity().getUniqueId());
        if (ownerId == null) {
            return;
        }
        UUID attackerId = attackingPlayerId(event);
        if (attackerId == null || !environment.teams().areEnemies(ownerId, attackerId)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void rememberDamagedHealth(EntityDamageEvent event) {
        UUID horseId = event.getEntity().getUniqueId();
        UUID ownerId = ownersByHorse.get(horseId);
        if (ownerId == null) {
            return;
        }
        if (event.getEntity() instanceof Horse horse
                && horse.getPassengers().stream()
                .anyMatch(passenger -> passenger.getUniqueId().equals(ownerId))) {
            horse.eject();
            environment.cooldowns().start(
                    remountCooldown(ownerId), settings.remountDelay());
            Player owner = Bukkit.getPlayer(ownerId);
            if (owner != null) {
                owner.sendActionBar(Component.text(
                        "Your steed was hit. Remount temporarily disabled.",
                        NamedTextColor.RED));
            }
        }
        environment.scheduler().runLater(1L, () -> rememberHealth(ownerId, horseId));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSteedCombust(EntityCombustEvent event) {
        UUID ownerId = ownersByHorse.get(event.getEntity().getUniqueId());
        if (ownerId == null) {
            return;
        }
        UUID attackerId = event instanceof EntityCombustByEntityEvent byEntity
                ? PlayerDamageSourceResolver.resolve(byEntity.getCombuster()).orElse(null)
                : null;
        if (attackerId == null
                || !environment.teams().areEnemies(ownerId, attackerId)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSteedMount(VehicleEnterEvent event) {
        UUID ownerId = ownersByHorse.get(event.getVehicle().getUniqueId());
        if (ownerId == null) {
            return;
        }
        if (!ownerId.equals(event.getEntered().getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        CooldownKey remount = remountCooldown(ownerId);
        if (!environment.cooldowns().isReady(remount)) {
            event.setCancelled(true);
            if (event.getEntered() instanceof Player player) {
                environment.cooldownDisplay().show(
                        player, "Steed remount", environment.cooldowns().remaining(remount));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSteedPotion(EntityPotionEffectEvent event) {
        if (!ownersByHorse.containsKey(event.getEntity().getUniqueId())
                || event.getNewEffect() == null
                || !negativeEffect.test(event.getNewEffect().getType())) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSteedDeath(EntityDeathEvent event) {
        UUID horseId = event.getEntity().getUniqueId();
        UUID ownerId = ownersByHorse.remove(horseId);
        if (ownerId == null) {
            return;
        }
        SteedState state = states.computeIfAbsent(
                ownerId, ignored -> new SteedState(settings.steedMaximumHealth()));
        if (horseId.equals(state.activeHorseId)) {
            clearActiveState(state);
        }
        state.retainedHealth = settings.steedMaximumHealth();
        event.getDrops().clear();
        environment.cooldowns().start(
                deathCooldown(ownerId), settings.steedDeathCooldown());
    }

    private void summon(Player owner, SteedState state) {
        Horse horse = owner.getWorld().spawn(owner.getLocation(), Horse.class, spawned -> {
            setAttribute(spawned, Attribute.MAX_HEALTH, settings.steedMaximumHealth());
            setAttribute(spawned, Attribute.MOVEMENT_SPEED, settings.steedMovementSpeed());
            setAttributeIfPresent(spawned, Attribute.ARMOR, 0.0D);
            spawned.setJumpStrength(settings.steedJumpStrength());
            spawned.setAdult();
            spawned.setAgeLock(true);
            spawned.setAI(true);
            spawned.setAware(true);
            spawned.setDomestication(spawned.getMaxDomestication());
            spawned.setTamed(true);
            spawned.setOwner(owner);
            spawned.setPersistent(true);
            spawned.getInventory().setArmor(null);
            spawned.getInventory().setSaddle(new ItemStack(Material.SADDLE));
        });
        horse.setHealth(RobinHoodRules.retainedHealth(
                state.retainedHealth, settings.steedMaximumHealth()));
        state.activeHorseId = horse.getUniqueId();
        state.dismissReady = settings.minimumSteedTicks() == 0;
        ownersByHorse.put(horse.getUniqueId(), owner.getUniqueId());
        if (!state.dismissReady) {
            UUID horseId = horse.getUniqueId();
            state.dismissReadyTask = environment.scheduler().runLater(
                    settings.minimumSteedTicks(),
                    () -> makeDismissible(owner.getUniqueId(), horseId));
        }
        owner.sendActionBar(Component.text("Steed summoned.", NamedTextColor.GREEN));
    }

    private void makeDismissible(UUID ownerId, UUID expectedHorseId) {
        SteedState state = states.get(ownerId);
        if (state != null && expectedHorseId.equals(state.activeHorseId)) {
            state.dismissReady = true;
            state.dismissReadyTask = null;
        }
    }

    private void rememberHealth(UUID ownerId, UUID expectedHorseId) {
        SteedState state = states.get(ownerId);
        if (state == null || !expectedHorseId.equals(state.activeHorseId)) {
            return;
        }
        Horse horse = activeHorse(state);
        if (horse != null && !horse.isDead() && horse.getHealth() > 0.0D) {
            state.retainedHealth = RobinHoodRules.retainedHealth(
                    horse.getHealth(), settings.steedMaximumHealth());
        }
    }

    private void despawn(UUID ownerId) {
        SteedState state = states.get(ownerId);
        if (state == null) {
            return;
        }
        Horse horse = activeHorse(state);
        if (horse == null) {
            return;
        }
        if (!horse.isDead() && horse.getHealth() > 0.0D) {
            state.retainedHealth = RobinHoodRules.retainedHealth(
                    horse.getHealth(), settings.steedMaximumHealth());
        }
        ownersByHorse.remove(horse.getUniqueId());
        clearActiveState(state);
        horse.remove();
    }

    private Horse activeHorse(SteedState state) {
        if (state.activeHorseId == null) {
            return null;
        }
        Entity entity = Bukkit.getEntity(state.activeHorseId);
        if (entity instanceof Horse horse && horse.isValid() && !horse.isDead()) {
            return horse;
        }
        ownersByHorse.remove(state.activeHorseId);
        clearActiveState(state);
        return null;
    }

    private void clearActiveState(SteedState state) {
        state.activeHorseId = null;
        state.dismissReady = false;
        if (state.dismissReadyTask != null && !state.dismissReadyTask.isCancelled()) {
            state.dismissReadyTask.cancel();
        }
        state.dismissReadyTask = null;
    }

    private UUID attackingPlayerId(EntityDamageEvent event) {
        return PlayerDamageSourceResolver.resolve(event, environment.fires()).orElse(null);
    }

    private static void setAttribute(Horse horse, Attribute attribute, double value) {
        AttributeInstance instance = horse.getAttribute(attribute);
        if (instance == null) {
            throw new IllegalStateException("Horse is missing attribute " + attribute);
        }
        instance.setBaseValue(value);
    }

    private static void setAttributeIfPresent(
            Horse horse,
            Attribute attribute,
            double value
    ) {
        AttributeInstance instance = horse.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    private static CooldownKey deathCooldown(UUID ownerId) {
        return new CooldownKey(
                OfficialClassIds.ROBIN_HOOD,
                DEATH_COOLDOWN_ID,
                CooldownScope.PLAYER,
                ownerId.toString());
    }

    private static CooldownKey remountCooldown(UUID ownerId) {
        return new CooldownKey(
                OfficialClassIds.ROBIN_HOOD,
                REMOUNT_COOLDOWN_ID,
                CooldownScope.PLAYER,
                ownerId.toString());
    }

    private static final class SteedState {
        private double retainedHealth;
        private UUID activeHorseId;
        private boolean dismissReady;
        private ScheduledTask dismissReadyTask;

        private SteedState(double retainedHealth) {
            this.retainedHealth = retainedHealth;
        }
    }
}
