package me.jadehypixel.annihilation.classes.impl.berserker;

import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.ClassSource;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemPolicy;
import me.jadehypixel.annihilation.classes.item.ClassLoadout;
import me.jadehypixel.annihilation.classes.item.CommonLoadoutFactory;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.LoadoutEntry;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.combat.FinalDamageScaler;
import me.jadehypixel.annihilation.combat.ArmorPointProvider;
import me.jadehypixel.annihilation.movement.MovementImmunityService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class BerserkerClass implements AnnihilationClass {
    public static final ClassItemId UNBREAKABLE_WILL =
            ClassItemId.of(OfficialClassIds.BERSERKER, "unbreakable_will");

    private static final String WILL_COOLDOWN_ID = "unbreakable_will";
    private static final Set<PotionEffectType> BLOCKED_EFFECTS = Set.of(
            PotionEffectType.SLOWNESS,
            PotionEffectType.LEVITATION,
            PotionEffectType.SLOW_FALLING,
            PotionEffectType.BLINDNESS,
            PotionEffectType.NAUSEA);

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.BERSERKER,
            "Berserker",
            "minecraft:chainmail_chestplate",
            "Build maximum health through aggression and refuse to be moved.",
            List.of(
                    "Enemy kills build maximum health from 10 to 20 hearts.",
                    "Deal more final damage to enemies with more armor points.",
                    "Unbreakable Will grants Speed I and movement immunity for 20 seconds."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Berserker"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/")));
    private final ClassLoadout loadout = createLoadout();
    private final ArmorPointProvider armorValues;
    private final Map<UUID, Integer> storedMaximumHealth = new HashMap<>();
    private final Map<UUID, WillSession> willSessions = new HashMap<>();
    private ClassEnvironment environment;
    private BerserkerSettings settings;
    private NamespacedKey maximumHealthModifierKey;

    public BerserkerClass() {
        this(ArmorPointProvider.paper());
    }

    BerserkerClass(ArmorPointProvider armorValues) {
        this.armorValues = Objects.requireNonNull(armorValues, "armorValues");
    }

    @Override
    public ClassMetadata metadata() {
        return metadata;
    }

    @Override
    public ClassLoadout loadout() {
        return loadout;
    }

    @Override
    public Collection<? extends Listener> listeners(ClassEnvironment environment) {
        initialize(environment);
        return List.of(new BerserkerListener());
    }

    @Override
    public void onEquip(ClassPlayerContext context) {
        storedMaximumHealth.putIfAbsent(context.playerId(), settings.baselineHealth());
        Player player = Bukkit.getPlayer(context.playerId());
        if (player != null) {
            applyStoredMaximum(player);
        }
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        finishWill(context.playerId(), false);
        Player player = Bukkit.getPlayer(context.playerId());
        if (player != null) {
            removeMaximumHealthModifier(player);
        }
    }

    @Override
    public void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(willSessions.keySet())) {
            finishWill(playerId, false);
        }
        for (UUID playerId : storedMaximumHealth.keySet()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
                removeMaximumHealthModifier(player);
            }
        }
        storedMaximumHealth.clear();
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.BERSERKER);
        }
    }

    int storedMaximumHealth(UUID playerId) {
        return storedMaximumHealth.getOrDefault(playerId, settings.baselineHealth());
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Berserker is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = BerserkerSettings.from(
                    checked.configs().forClass(OfficialClassIds.BERSERKER));
            maximumHealthModifierKey = new NamespacedKey(
                    checked.plugin(), "berserker_maximum_health");
        }
    }

    private void activateWill(Player player) {
        UUID playerId = player.getUniqueId();
        if (willSessions.containsKey(playerId)) {
            player.sendActionBar(Component.text(
                    "Unbreakable Will is already active.", NamedTextColor.RED));
            return;
        }
        CooldownKey cooldown = cooldownKey(playerId);
        if (!environment.cooldowns().tryStart(cooldown, settings.willCooldown())) {
            environment.cooldownDisplay().show(
                    player, "Unbreakable Will", environment.cooldowns().remaining(cooldown));
            return;
        }

        PotionEffect previousSpeed = player.getPotionEffect(PotionEffectType.SPEED);
        boolean speedApplied = player.addPotionEffect(new PotionEffect(
                PotionEffectType.SPEED,
                durationTicks(settings.willDuration()),
                0,
                false,
                true,
                true));
        BLOCKED_EFFECTS.forEach(player::removePotionEffect);
        MovementImmunityService.Registration immunity =
                environment.movementImmunities().grant(playerId);
        WillSession session = new WillSession(previousSpeed, speedApplied, immunity);
        willSessions.put(playerId, session);
        session.task = environment.scheduler().runLater(
                durationTicks(settings.willDuration()),
                () -> finishWill(playerId, true));
        player.sendActionBar(Component.text("Unbreakable Will activated.", NamedTextColor.RED));
    }

    private void finishWill(UUID playerId, boolean naturalEnd) {
        WillSession session = willSessions.remove(playerId);
        if (session == null) {
            return;
        }
        session.immunity.close();
        if (!naturalEnd && session.task != null && !session.task.isCancelled()) {
            session.task.cancel();
        }
        if (naturalEnd || !session.speedApplied) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) {
            return;
        }
        PotionEffect current = player.getPotionEffect(PotionEffectType.SPEED);
        if (current != null && current.getAmplifier() == 0) {
            player.removePotionEffect(PotionEffectType.SPEED);
            if (session.previousSpeed != null) {
                player.addPotionEffect(session.previousSpeed);
            }
        }
    }

    private void amplifyDamage(EntityDamageByEntityEvent event, Player victim) {
        Player attacker = attackingPlayer(event.getDamager());
        if (attacker == null
                || !environment.activeClassGuard().isActive(attacker, OfficialClassIds.BERSERKER)
                || !environment.teams().areEnemies(
                attacker.getUniqueId(), victim.getUniqueId())) {
            return;
        }
        double multiplier = BerserkerRules.armorDamageMultiplier(
                armorValues.armorPoints(attacker), armorValues.armorPoints(victim), settings);
        FinalDamageScaler.multiply(event, multiplier);
    }

    private void processDeath(Player victim) {
        Player killer = victim.getKiller();
        if (killer != null
                && environment.activeClassGuard().isActive(killer, OfficialClassIds.BERSERKER)
                && environment.teams().areEnemies(killer.getUniqueId(), victim.getUniqueId())
                && !environment.freshSpawns().isFresh(
                victim.getUniqueId(), settings.freshSpawnProtection())) {
            CooldownKey victimCooldown = heartGainCooldown(
                    killer.getUniqueId(), victim.getUniqueId());
            if (environment.cooldowns().isReady(victimCooldown)
                    && awardMaximumHealth(killer, isDirectMeleeKill(victim, killer))) {
                // Repeated kills do not extend this timer: it starts only when health is awarded.
                environment.cooldowns().start(victimCooldown, settings.victimHeartCooldown());
            }
        }

        UUID victimId = victim.getUniqueId();
        Integer current = storedMaximumHealth.get(victimId);
        if (current == null) {
            return;
        }
        int reduced = BerserkerRules.afterDeath(current, settings);
        storedMaximumHealth.put(victimId, reduced);
        if (reduced != current) {
            victim.sendMessage(Component.text(
                    "Berserker maximum health fell to " + formatHearts(reduced) + " hearts.",
                    NamedTextColor.RED));
        }
    }

    private boolean awardMaximumHealth(Player killer, boolean meleeKill) {
        UUID killerId = killer.getUniqueId();
        int current = storedMaximumHealth.getOrDefault(killerId, settings.baselineHealth());
        int increased = BerserkerRules.afterKill(current, meleeKill, settings);
        if (increased == current) {
            return false;
        }
        storedMaximumHealth.put(killerId, increased);
        applyStoredMaximum(killer);
        killer.sendActionBar(Component.text(
                "Maximum health increased to " + formatHearts(increased) + " hearts.",
                NamedTextColor.DARK_RED));
        return true;
    }

    private void applyStoredMaximum(Player player) {
        AttributeInstance maximumHealth = player.getAttribute(Attribute.MAX_HEALTH);
        if (maximumHealth == null) {
            return;
        }
        removeOwnedModifier(maximumHealth);
        int stored = storedMaximumHealth.getOrDefault(
                player.getUniqueId(), settings.baselineHealth());
        double bonus = stored - settings.baselineHealth();
        if (bonus > 0.0D) {
            maximumHealth.addTransientModifier(new AttributeModifier(
                    maximumHealthModifierKey,
                    bonus,
                    AttributeModifier.Operation.ADD_NUMBER));
        }
    }

    private void removeMaximumHealthModifier(Player player) {
        AttributeInstance maximumHealth = player.getAttribute(Attribute.MAX_HEALTH);
        if (maximumHealth == null) {
            return;
        }
        removeOwnedModifier(maximumHealth);
        if (!player.isDead() && player.getHealth() > maximumHealth.getValue()) {
            player.setHealth(maximumHealth.getValue());
        }
    }

    private void removeOwnedModifier(AttributeInstance maximumHealth) {
        maximumHealth.getModifiers().stream()
                .filter(modifier -> maximumHealthModifierKey.equals(modifier.getKey()))
                .toList()
                .forEach(maximumHealth::removeModifier);
    }

    private static Player attackingPlayer(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile
                && projectile.getShooter() instanceof Player player) {
            return player;
        }
        return null;
    }

    private static boolean isDirectMeleeKill(Player victim, Player killer) {
        if (!(victim.getLastDamageCause() instanceof EntityDamageByEntityEvent damage)
                || damage.getDamager() != killer) {
            return false;
        }
        return damage.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || damage.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK;
    }

    private static CooldownKey cooldownKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.BERSERKER,
                WILL_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static CooldownKey heartGainCooldown(UUID killerId, UUID victimId) {
        return new CooldownKey(
                OfficialClassIds.BERSERKER,
                "heart_gain",
                CooldownScope.TARGET,
                killerId + ":" + victimId);
    }

    private static int durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        return Math.toIntExact(Math.max(1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L));
    }

    private static String formatHearts(int health) {
        return health % 2 == 0
                ? Integer.toString(health / 2)
                : (health / 2) + ".5";
    }

    private static ClassLoadout createLoadout() {
        ClassItemDefinition stoneSword = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.BERSERKER, "sword"),
                "minecraft:stone_sword",
                1,
                "Stone Sword",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition will = ClassItemDefinition.simple(
                UNBREAKABLE_WILL,
                "minecraft:netherite_ingot",
                1,
                "Unbreakable Will",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(
                CommonLoadoutFactory.create(OfficialClassIds.BERSERKER),
                new ClassLoadout(OfficialClassIds.BERSERKER, List.of(
                        new LoadoutEntry(stoneSword, new InventoryPosition(0)),
                        new LoadoutEntry(will, new InventoryPosition(3)))));
    }

    private final class BerserkerListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || (event.getAction() != Action.RIGHT_CLICK_AIR
                    && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.BERSERKER)
                    || !environment.itemTagger().is(event.getItem(), UNBREAKABLE_WILL)) {
                return;
            }
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            activateWill(event.getPlayer());
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onPlayerDamage(EntityDamageByEntityEvent event) {
            if (event.getEntity() instanceof Player victim) {
                amplifyDamage(event, victim);
            }
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onPotionEffect(EntityPotionEffectEvent event) {
            PotionEffect added = event.getNewEffect();
            if (event.getEntity() instanceof Player player
                    && added != null
                    && BLOCKED_EFFECTS.contains(added.getType())
                    && willSessions.containsKey(player.getUniqueId())) {
                event.setCancelled(true);
            }
        }

        @EventHandler(priority = EventPriority.MONITOR)
        public void onPlayerDeath(PlayerDeathEvent event) {
            processDeath(event.getPlayer());
        }
    }

    private static final class WillSession {
        private final PotionEffect previousSpeed;
        private final boolean speedApplied;
        private final MovementImmunityService.Registration immunity;
        private ScheduledTask task;

        private WillSession(
                PotionEffect previousSpeed,
                boolean speedApplied,
                MovementImmunityService.Registration immunity
        ) {
            this.previousSpeed = previousSpeed;
            this.speedApplied = speedApplied;
            this.immunity = immunity;
        }
    }

}
