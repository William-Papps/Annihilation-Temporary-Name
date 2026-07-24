package me.jadehypixel.annihilation.classes.impl.immobilizer;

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
import me.jadehypixel.annihilation.combat.ArmorPointProvider;
import me.jadehypixel.annihilation.movement.MovementLockService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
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
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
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
import java.util.Optional;
import java.util.UUID;

public final class ImmobilizerClass implements AnnihilationClass {
    public static final ClassItemId IMMOBILIZER =
            ClassItemId.of(OfficialClassIds.IMMOBILIZER, "immobilizer");

    private static final String ABILITY_COOLDOWN_ID = "immobilizer";
    private static final String VICTIM_IMMUNITY_ID = "victim_immunity";
    private static final int HOLD_SLOWNESS_AMPLIFIER = 10;
    private static final int HOLD_JUMP_AMPLIFIER = 128;
    private static final int MINING_FATIGUE_AMPLIFIER = 1;
    private static final int ABSORPTION_AMPLIFIER = 1;
    private static final int AREA_SLOWNESS_AMPLIFIER = 2;

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.IMMOBILIZER,
            "Immobilizer",
            "minecraft:slime_ball",
            "Stop an armored enemy for your team or slow a nearby group.",
            List.of(
                    "Right-click to hold one enemy and yourself for 2-5 seconds based on armor.",
                    "The target gains Mining Fatigue II and Absorption II, then 15 seconds of immunity.",
                    "Left-click to apply Slowness III to enemies within 5 blocks for 5 seconds."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Immobilizer"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Gentle Iridium 2.12.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-gentle-iridium-2-12-0.410923/")));
    private final ClassLoadout loadout = createLoadout();
    private final ArmorPointProvider armorPoints;
    private final ImmobilizerTargetResolver targetResolver;
    private final Map<UUID, HoldSession> sessionsByCaster = new HashMap<>();
    private final Map<UUID, UUID> casterByTarget = new HashMap<>();
    private final Map<UUID, ImmunityIndicator> immunityIndicators = new HashMap<>();
    private ClassEnvironment environment;
    private ImmobilizerSettings settings;

    public ImmobilizerClass() {
        this(ArmorPointProvider.paper(), ImmobilizerTargetResolver.forwardCone());
    }

    ImmobilizerClass(
            ArmorPointProvider armorPoints,
            ImmobilizerTargetResolver targetResolver
    ) {
        this.armorPoints = Objects.requireNonNull(armorPoints, "armorPoints");
        this.targetResolver = Objects.requireNonNull(targetResolver, "targetResolver");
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
        return List.of(new ImmobilizerListener());
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        finishParticipation(context.playerId(), true, true);
    }

    @Override
    public void onRoundEnd() {
        for (UUID casterId : new ArrayList<>(sessionsByCaster.keySet())) {
            finishHold(casterId, false, true);
        }
        for (UUID targetId : new ArrayList<>(immunityIndicators.keySet())) {
            finishIndicator(targetId);
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.IMMOBILIZER);
        }
    }

    boolean isHolding(UUID playerId) {
        return sessionsByCaster.containsKey(playerId) || casterByTarget.containsKey(playerId);
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException(
                    "Immobilizer is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = ImmobilizerSettings.from(
                    checked.configs().forClass(OfficialClassIds.IMMOBILIZER));
        }
    }

    private void activateHold(Player caster) {
        CooldownKey abilityCooldown = abilityCooldown(caster.getUniqueId());
        if (!environment.cooldowns().isReady(abilityCooldown)) {
            environment.cooldownDisplay().show(
                    caster, "Immobilizer", environment.cooldowns().remaining(abilityCooldown));
            return;
        }

        Optional<Player> selected = targetResolver.findTarget(
                caster,
                settings.targetRange(),
                settings.targetConeDegrees(),
                target -> environment.teams().areEnemies(
                        caster.getUniqueId(), target.getUniqueId()));
        if (selected.isEmpty()) {
            caster.sendActionBar(Component.text("No enemy in range.", NamedTextColor.RED));
            return;
        }
        Player target = selected.orElseThrow();
        if (isNakedInvisible(target)) {
            caster.sendActionBar(Component.text(
                    "That invisible enemy cannot be immobilized.", NamedTextColor.RED));
            return;
        }
        if (environment.movementStatuses().isMovementImmune(target.getUniqueId())) {
            caster.sendActionBar(Component.text(
                    "That enemy is immune to movement abilities.", NamedTextColor.RED));
            return;
        }
        if (environment.movementStatuses().isImmobilized(target.getUniqueId())) {
            caster.sendActionBar(Component.text(
                    "That enemy is already immobilized.", NamedTextColor.RED));
            return;
        }
        CooldownKey victimImmunity = victimImmunity(target.getUniqueId());
        if (!environment.cooldowns().isReady(victimImmunity)) {
            caster.sendActionBar(Component.text(
                    "That enemy is temporarily immune to Immobilizer.", NamedTextColor.RED));
            return;
        }

        environment.cooldowns().start(abilityCooldown, settings.abilityCooldown());
        int holdTicks = ImmobilizerRules.holdTicks(
                armorPoints.armorPoints(target), settings);
        MovementLockService.Registration casterLock =
                environment.movementLocks().lock(caster.getUniqueId());
        MovementLockService.Registration targetLock =
                environment.movementLocks().lock(target.getUniqueId());
        List<EffectLease> effects = List.of(
                applyEffect(caster, PotionEffectType.SLOWNESS, holdTicks, HOLD_SLOWNESS_AMPLIFIER),
                applyEffect(caster, PotionEffectType.JUMP_BOOST, holdTicks, HOLD_JUMP_AMPLIFIER),
                applyEffect(target, PotionEffectType.SLOWNESS, holdTicks, HOLD_SLOWNESS_AMPLIFIER),
                applyEffect(target, PotionEffectType.JUMP_BOOST, holdTicks, HOLD_JUMP_AMPLIFIER),
                applyEffect(target, PotionEffectType.MINING_FATIGUE,
                        holdTicks, MINING_FATIGUE_AMPLIFIER),
                applyEffect(target, PotionEffectType.ABSORPTION,
                        holdTicks, ABSORPTION_AMPLIFIER));
        HoldSession session = new HoldSession(
                caster.getUniqueId(), target.getUniqueId(), casterLock, targetLock, effects);
        sessionsByCaster.put(caster.getUniqueId(), session);
        casterByTarget.put(target.getUniqueId(), caster.getUniqueId());
        session.endTask = environment.scheduler().runLater(
                holdTicks, () -> finishHold(caster.getUniqueId(), true, false));

        caster.getWorld().playSound(
                caster.getLocation(), Sound.ENTITY_SLIME_SQUISH, 0.8F, 0.8F);
        caster.sendActionBar(Component.text(
                "Enemy immobilized for " + formatSeconds(holdTicks) + " seconds.",
                NamedTextColor.GREEN));
        target.sendActionBar(Component.text(
                "You have been immobilized!", NamedTextColor.RED));
    }

    private void activateAreaSlow(Player caster) {
        CooldownKey cooldown = abilityCooldown(caster.getUniqueId());
        if (!environment.cooldowns().tryStart(cooldown, settings.abilityCooldown())) {
            environment.cooldownDisplay().show(
                    caster, "Immobilizer", environment.cooldowns().remaining(cooldown));
            return;
        }

        int durationTicks = durationTicks(settings.areaSlownessDuration());
        double radiusSquared = settings.areaRadius() * settings.areaRadius();
        int affected = 0;
        for (Entity nearby : caster.getNearbyEntities(
                settings.areaRadius(), settings.areaRadius(), settings.areaRadius())) {
            if (!(nearby instanceof Player target)
                    || caster.getLocation().distanceSquared(target.getLocation()) > radiusSquared
                    || !environment.teams().areEnemies(
                    caster.getUniqueId(), target.getUniqueId())
                    || environment.movementStatuses().isMovementImmune(target.getUniqueId())) {
                continue;
            }
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.SLOWNESS,
                    durationTicks,
                    AREA_SLOWNESS_AMPLIFIER,
                    false,
                    true,
                    true));
            affected++;
        }
        caster.sendActionBar(Component.text(
                affected == 0 ? "The slowing pulse missed." : "Slowed " + affected + " enemies.",
                affected == 0 ? NamedTextColor.RED : NamedTextColor.GREEN));
    }

    private void finishParticipation(UUID playerId, boolean startImmunity, boolean restoreEffects) {
        if (sessionsByCaster.containsKey(playerId)) {
            finishHold(playerId, startImmunity, restoreEffects);
            return;
        }
        UUID casterId = casterByTarget.get(playerId);
        if (casterId != null) {
            finishHold(casterId, startImmunity, restoreEffects);
        }
    }

    private void finishHold(UUID casterId, boolean startImmunity, boolean restoreEffects) {
        HoldSession session = sessionsByCaster.remove(casterId);
        if (session == null) {
            return;
        }
        casterByTarget.remove(session.targetId, casterId);
        cancel(session.endTask);
        session.casterLock.close();
        session.targetLock.close();
        session.effects.forEach(effect -> effect.close(restoreEffects));
        if (startImmunity) {
            startVictimImmunity(session.targetId);
        }
    }

    private void startVictimImmunity(UUID targetId) {
        finishIndicator(targetId);
        environment.cooldowns().start(victimImmunity(targetId), settings.victimImmunity());
        ImmunityIndicator indicator = new ImmunityIndicator();
        immunityIndicators.put(targetId, indicator);
        indicator.particleTask = environment.scheduler().runRepeating(
                0L,
                settings.immunityParticlePeriodTicks(),
                () -> showImmunityParticles(targetId));
        indicator.endTask = environment.scheduler().runLater(
                durationTicks(settings.victimImmunity()),
                () -> finishIndicator(targetId));
        Player target = Bukkit.getPlayer(targetId);
        if (target != null) {
            target.sendActionBar(Component.text(
                    "Immobilizer immunity: 15 seconds.", NamedTextColor.GREEN));
        }
    }

    private void showImmunityParticles(UUID targetId) {
        Player target = Bukkit.getPlayer(targetId);
        if (target != null && !target.isDead()) {
            target.getWorld().spawnParticle(
                    Particle.ITEM_SLIME,
                    target.getLocation().add(0.0D, 1.0D, 0.0D),
                    3,
                    0.3D,
                    0.5D,
                    0.3D,
                    0.0D);
        }
    }

    private void finishIndicator(UUID targetId) {
        ImmunityIndicator indicator = immunityIndicators.remove(targetId);
        if (indicator == null) {
            return;
        }
        cancel(indicator.particleTask);
        cancel(indicator.endTask);
    }

    private EffectLease applyEffect(
            Player player,
            PotionEffectType type,
            int durationTicks,
            int amplifier
    ) {
        PotionEffect previous = player.getPotionEffect(type);
        boolean applied = player.addPotionEffect(new PotionEffect(
                type, durationTicks, amplifier, false, true, true));
        return new EffectLease(player.getUniqueId(), type, amplifier, previous, applied);
    }

    private boolean isNakedInvisible(Player target) {
        return target.hasPotionEffect(PotionEffectType.INVISIBILITY)
                && armorPoints.armorPoints(target) <= 0.0D;
    }

    private static Player attackingPlayer(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    private static void cancel(ScheduledTask task) {
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private static int durationTicks(Duration duration) {
        return Math.toIntExact(duration.toMillis() / 50L);
    }

    private static String formatSeconds(int ticks) {
        double seconds = ticks / 20.0D;
        return seconds == Math.rint(seconds)
                ? Integer.toString((int) seconds)
                : String.format(java.util.Locale.ROOT, "%.2f", seconds);
    }

    private static CooldownKey abilityCooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.IMMOBILIZER,
                ABILITY_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static CooldownKey victimImmunity(UUID targetId) {
        return new CooldownKey(
                OfficialClassIds.IMMOBILIZER,
                VICTIM_IMMUNITY_ID,
                CooldownScope.TARGET,
                targetId.toString());
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.IMMOBILIZER);
        ClassItemDefinition item = ClassItemDefinition.simple(
                IMMOBILIZER,
                "minecraft:slime_ball",
                1,
                "Immobilizer",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.IMMOBILIZER,
                List.of(new LoadoutEntry(item, new InventoryPosition(4)))));
    }

    private final class ImmobilizerListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.IMMOBILIZER)
                    || !environment.itemTagger().is(event.getItem(), IMMOBILIZER)) {
                return;
            }
            Action action = event.getAction();
            if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
                event.setUseInteractedBlock(Event.Result.DENY);
                event.setUseItemInHand(Event.Result.DENY);
                activateHold(event.getPlayer());
            } else if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
                event.setUseItemInHand(Event.Result.DENY);
                activateAreaSlow(event.getPlayer());
            }
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onAttack(EntityDamageByEntityEvent event) {
            Player attacker = attackingPlayer(event.getDamager());
            if (attacker != null
                    && environment.movementLocks().isLocked(attacker.getUniqueId())) {
                event.setCancelled(true);
            }
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onShoot(EntityShootBowEvent event) {
            if (event.getEntity() instanceof Player player
                    && environment.movementLocks().isLocked(player.getUniqueId())) {
                event.setCancelled(true);
            }
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onFallDamage(EntityDamageEvent event) {
            if (event.getCause() == EntityDamageEvent.DamageCause.FALL
                    && event.getEntity() instanceof Player player
                    && environment.movementLocks().isLocked(player.getUniqueId())) {
                event.setCancelled(true);
                player.setFallDistance(0.0F);
            }
        }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onPlayerDeath(PlayerDeathEvent event) {
            finishParticipation(event.getPlayer().getUniqueId(), true, true);
        }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onPlayerQuit(PlayerQuitEvent event) {
            finishParticipation(event.getPlayer().getUniqueId(), true, true);
        }
    }

    private final class EffectLease {
        private final UUID playerId;
        private final PotionEffectType type;
        private final int amplifier;
        private final PotionEffect previous;
        private final boolean applied;
        private boolean closed;

        private EffectLease(
                UUID playerId,
                PotionEffectType type,
                int amplifier,
                PotionEffect previous,
                boolean applied
        ) {
            this.playerId = playerId;
            this.type = type;
            this.amplifier = amplifier;
            this.previous = previous;
            this.applied = applied;
        }

        private void close(boolean restorePrevious) {
            if (closed || !applied) {
                closed = true;
                return;
            }
            closed = true;
            Player player = Bukkit.getPlayer(playerId);
            if (player == null) {
                return;
            }
            PotionEffect current = player.getPotionEffect(type);
            if (current != null && current.getAmplifier() == amplifier) {
                player.removePotionEffect(type);
                if (restorePrevious && previous != null) {
                    player.addPotionEffect(previous);
                }
            }
        }
    }

    private static final class HoldSession {
        private final UUID casterId;
        private final UUID targetId;
        private final MovementLockService.Registration casterLock;
        private final MovementLockService.Registration targetLock;
        private final List<EffectLease> effects;
        private ScheduledTask endTask;

        private HoldSession(
                UUID casterId,
                UUID targetId,
                MovementLockService.Registration casterLock,
                MovementLockService.Registration targetLock,
                List<EffectLease> effects
        ) {
            this.casterId = casterId;
            this.targetId = targetId;
            this.casterLock = casterLock;
            this.targetLock = targetLock;
            this.effects = effects;
        }
    }

    private static final class ImmunityIndicator {
        private ScheduledTask particleTask;
        private ScheduledTask endTask;
    }
}
