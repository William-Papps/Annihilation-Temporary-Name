package me.jadehypixel.annihilation.classes.impl.scout;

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
import me.jadehypixel.annihilation.classes.unlock.RankOrPurchase;
import me.jadehypixel.annihilation.combat.FinalDamageScaler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class ScoutClass implements AnnihilationClass {
    public static final ClassItemId GRAPPLE =
            ClassItemId.of(OfficialClassIds.SCOUT, "grapple");
    private static final String GRAPPLE_COOLDOWN_ID = "grapple";
    private static final String COMBAT_TAG_ID = "grapple_combat_tag";
    private static final int SPEED_REFRESH_TICKS = 20;
    private static final double CONTACT_SAMPLE_RADIUS_SQUARED = 0.25D;

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.SCOUT,
            "Scout",
            "minecraft:fishing_rod",
            "Cross the battlefield with permanent speed and a terrain Grapple.",
            List.of(
                    "Gain permanent Speed I and spawn with a Golden Sword.",
                    "Hook terrain, then reel in to launch toward it.",
                    "Holding the Grapple halves fall damage; enemy hits disable it for 5 seconds."),
            new RankOrPurchase(50_000, 15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Scout"),
                    ClassSource.of(
                            "Official 1.6.3 class description",
                            "https://shotbow.net/forum/threads/annihilation-patch-notes-1-6-3.282310/"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official 1.12 base grapple refactor",
                            "https://shotbow.net/forum/threads/1-12-1-16-support-annihilation-base-update.404965/"),
                    ClassSource.of(
                            "Official 5.0.0 ladder fix",
                            "https://shotbow.net/forum/threads/annihilation-base-1-21-10-update-5-0-0.432382/"))
    );
    private final ClassLoadout loadout = createLoadout();
    private final Map<UUID, GrappleSession> grapples = new HashMap<>();
    private final Map<UUID, SpeedSession> speedSessions = new HashMap<>();
    private final ScoutCollisionShapeProvider collisionShapes;
    private ClassEnvironment environment;
    private ScoutSettings settings;

    public ScoutClass() {
        this(ScoutCollisionShapeProvider.paper());
    }

    ScoutClass(ScoutCollisionShapeProvider collisionShapes) {
        this.collisionShapes = Objects.requireNonNull(collisionShapes, "collisionShapes");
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
        return List.of(new ScoutListener());
    }

    @Override
    public void onEquip(ClassPlayerContext context) {
        Player player = Bukkit.getPlayer(context.playerId());
        if (player != null) {
            startPassiveSpeed(player);
        }
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        clearGrapple(context.playerId(), true);
        finishPassiveSpeed(context.playerId());
    }

    @Override
    public void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(grapples.keySet())) {
            clearGrapple(playerId, true);
        }
        for (UUID playerId : new ArrayList<>(speedSessions.keySet())) {
            finishPassiveSpeed(playerId);
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.SCOUT);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Scout is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = ScoutSettings.from(checked.configs().forClass(OfficialClassIds.SCOUT));
        }
    }

    private void startPassiveSpeed(Player player) {
        finishPassiveSpeed(player.getUniqueId());
        if (settings.passiveSpeedLevel() == 0) {
            return;
        }
        SpeedSession session = new SpeedSession(player.getPotionEffect(PotionEffectType.SPEED));
        speedSessions.put(player.getUniqueId(), session);
        refreshPassiveSpeed(player, session);
        session.task = environment.scheduler().runRepeating(
                SPEED_REFRESH_TICKS,
                SPEED_REFRESH_TICKS,
                () -> tickPassiveSpeed(player.getUniqueId()));
    }

    private void tickPassiveSpeed(UUID playerId) {
        SpeedSession session = speedSessions.get(playerId);
        Player player = Bukkit.getPlayer(playerId);
        if (session == null
                || player == null
                || !player.isOnline()
                || !environment.activeClassGuard().isActive(player, OfficialClassIds.SCOUT)) {
            finishPassiveSpeed(playerId);
            return;
        }
        session.elapsedTicks = Math.addExact(session.elapsedTicks, SPEED_REFRESH_TICKS);
        refreshPassiveSpeed(player, session);
    }

    private void refreshPassiveSpeed(Player player, SpeedSession session) {
        int amplifier = settings.passiveSpeedLevel() - 1;
        PotionEffect current = player.getPotionEffect(PotionEffectType.SPEED);
        if (current != null && current.getAmplifier() >= amplifier) {
            return;
        }
        session.applied |= player.addPotionEffect(new PotionEffect(
                PotionEffectType.SPEED,
                PotionEffect.INFINITE_DURATION,
                amplifier,
                true,
                false,
                false));
    }

    private void finishPassiveSpeed(UUID playerId) {
        SpeedSession session = speedSessions.remove(playerId);
        if (session == null) {
            return;
        }
        if (session.task != null && !session.task.isCancelled()) {
            session.task.cancel();
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !session.applied) {
            return;
        }

        PotionEffect current = player.getPotionEffect(PotionEffectType.SPEED);
        EffectStrip stripped = stripPassiveSpeed(
                current,
                settings.passiveSpeedLevel() - 1);
        if (stripped.removed()) {
            player.removePotionEffect(PotionEffectType.SPEED);
            if (stripped.effect() != null) {
                player.addPotionEffect(stripped.effect());
            } else {
                restorePreviousSpeed(player, session);
            }
        }
    }

    private static EffectStrip stripPassiveSpeed(PotionEffect effect, int amplifier) {
        if (effect == null) {
            return new EffectStrip(null, false);
        }
        if (effect.isInfinite() && effect.getAmplifier() == amplifier) {
            return new EffectStrip(effect.getHiddenPotionEffect(), true);
        }
        EffectStrip hidden = stripPassiveSpeed(effect.getHiddenPotionEffect(), amplifier);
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

    private static void restorePreviousSpeed(Player player, SpeedSession session) {
        PotionEffect previous = session.previous;
        if (previous == null) {
            return;
        }
        int remaining = previous.isInfinite()
                ? PotionEffect.INFINITE_DURATION
                : previous.getDuration() - session.elapsedTicks;
        if (remaining <= 0 && remaining != PotionEffect.INFINITE_DURATION) {
            return;
        }
        player.addPotionEffect(previous.withDuration(remaining));
    }

    private void handleFish(PlayerFishEvent event) {
        Player player = event.getPlayer();
        if (!environment.activeClassGuard().isActive(player, OfficialClassIds.SCOUT)) {
            return;
        }

        ItemStack held = event.getHand() == EquipmentSlot.OFF_HAND
                ? player.getInventory().getItemInOffHand()
                : player.getInventory().getItemInMainHand();
        if (!environment.itemTagger().is(held, GRAPPLE)) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND) {
            event.setCancelled(true);
            event.getHook().remove();
            player.sendActionBar(Component.text(
                    "The Grapple cannot be used from your off-hand.", NamedTextColor.RED));
            return;
        }

        if (event.getState() == PlayerFishEvent.State.FISHING) {
            // Casting is always allowed. Combat/status restrictions and the short
            // cooldown are checked only when the player reels for a boost.
            clearGrapple(player.getUniqueId(), true);
            GrappleSession session = new GrappleSession(event.getHook());
            grapples.put(player.getUniqueId(), session);
            session.contactTask = environment.scheduler().runRepeating(
                    1L, 1L, () -> sampleSolidContact(player.getUniqueId()));
            return;
        }

        GrappleSession session = grapples.get(player.getUniqueId());
        if (session == null || !session.hook.getUniqueId().equals(event.getHook().getUniqueId())) {
            return;
        }
        if (showUseBlock(player)) {
            event.setCancelled(true);
            clearGrapple(player.getUniqueId(), true);
            return;
        }

        switch (event.getState()) {
            // IN_GROUND is the reel result for a bobber stuck in terrain, not a
            // notification followed by a second REEL_IN event. Pull immediately
            // while Paper still exposes the landed hook location.
            case IN_GROUND -> {
                event.setCancelled(true);
                session.attachment = nearbyAllowedContact(event.getHook().getLocation())
                        .orElse(null);
                if (session.attachment == null) {
                    rejectUnanchoredGrapple(player);
                    return;
                }
                pullToAttachment(player, session);
            }
            case REEL_IN -> {
                event.setCancelled(true);
                if (session.attachment == null) {
                    nearbyAllowedContact(event.getHook().getLocation()).ifPresent(
                            attachment -> session.attachment = attachment);
                }
                if (session.attachment == null) {
                    rejectUnanchoredGrapple(player);
                    return;
                }
                pullToAttachment(player, session);
            }
            case CAUGHT_ENTITY -> {
                event.setCancelled(true);
                event.getHook().setHookedEntity(null);
                session.attachment = null;
                keepHookMoving(player, event.getHook());
            }
            case FAILED_ATTEMPT, CAUGHT_FISH -> clearGrapple(player.getUniqueId(), false);
            default -> {
            }
        }
    }

    private void sampleSolidContact(UUID playerId) {
        GrappleSession session = grapples.get(playerId);
        Player player = Bukkit.getPlayer(playerId);
        if (session == null
                || player == null
                || !player.isOnline()
                || !session.hook.isValid()
                || session.hook.getWorld() != player.getWorld()
                || !environment.activeClassGuard().isActive(player, OfficialClassIds.SCOUT)) {
            clearGrapple(playerId, false);
            return;
        }
        nearbyAllowedContact(session.hook.getLocation()).ifPresent(
                attachment -> session.attachment = attachment);
    }

    private Optional<Location> nearbyAllowedContact(Location hookLocation) {
        if (hookLocation.getWorld() == null) {
            return Optional.empty();
        }
        Block origin = hookLocation.getBlock();
        double nearestDistanceSquared = Double.POSITIVE_INFINITY;
        boolean nearestAllowed = false;
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    Block candidate = origin.getRelative(x, y, z);
                    Collection<BoundingBox> boxes =
                            collisionShapes.collisionBoxes(candidate);
                    if (boxes.isEmpty()) {
                        continue;
                    }
                    boolean allowed = ScoutGrappleSurfaceRules.allowsContact(
                            hookLocation.getX(),
                            hookLocation.getY(),
                            hookLocation.getZ(),
                            boxes);
                    for (BoundingBox box : boxes) {
                        double distanceSquared = ScoutGrappleSurfaceRules.distanceSquared(
                                hookLocation.getX(),
                                hookLocation.getY(),
                                hookLocation.getZ(),
                                box);
                        if (distanceSquared + 1.0E-7D < nearestDistanceSquared) {
                            nearestDistanceSquared = distanceSquared;
                            nearestAllowed = allowed;
                        } else if (Math.abs(distanceSquared - nearestDistanceSquared)
                                <= 1.0E-7D) {
                            nearestAllowed |= allowed;
                        }
                    }
                }
            }
        }
        return nearestAllowed && nearestDistanceSquared <= CONTACT_SAMPLE_RADIUS_SQUARED
                ? Optional.of(hookLocation.clone())
                : Optional.empty();
    }

    private void rejectUnanchoredGrapple(Player player) {
        clearGrapple(player.getUniqueId(), true);
        player.sendActionBar(Component.text(
                "Grapple must connect to a solid block.", NamedTextColor.RED));
    }

    private boolean showUseBlock(Player player) {
        CooldownKey combatKey = combatTagKey(player.getUniqueId());
        Optional<ScoutRules.GrappleBlockReason> reason = ScoutRules.grappleBlockReason(
                player.getFireTicks() > 0,
                player.hasPotionEffect(PotionEffectType.SLOWNESS),
                environment.movementStatuses().isImmobilized(player.getUniqueId()),
                isInDeepWater(player),
                !environment.cooldowns().isReady(combatKey));
        if (reason.isPresent()) {
            if (reason.get() == ScoutRules.GrappleBlockReason.COMBAT_TAGGED) {
                environment.cooldownDisplay().show(
                        player, "Grapple combat tag", environment.cooldowns().remaining(combatKey));
            } else {
                player.sendActionBar(Component.text(reason.get().message(), NamedTextColor.RED));
            }
            return true;
        }

        return false;
    }

    private void pullToAttachment(Player player, GrappleSession session) {
        Location hookLocation = session.attachment;
        clearGrapple(player.getUniqueId(), true);
        CooldownKey grappleKey = grappleCooldownKey(player.getUniqueId());
        if (!environment.cooldowns().isReady(grappleKey)) {
            return;
        }
        if (hookLocation == null
                || hookLocation.getWorld() == null
                || hookLocation.getWorld() != player.getWorld()
                || !environment.regions().isInsidePlayableMap(
                player.getLocation())
                || !environment.regions().isInsidePlayableMap(
                hookLocation)) {
            player.sendActionBar(Component.text("Grapple must hook a block.", NamedTextColor.RED));
            return;
        }

        Vector velocity = ScoutGrapplePhysics.launchVelocity(
                player.getLocation().toVector(),
                hookLocation.toVector(),
                player.getVelocity(),
                settings.physics());

        environment.cooldowns().start(
                grappleKey, settings.grappleCooldown());
        damageGrapple(player);
        player.setFallDistance(0.0F);
        player.setVelocity(velocity);
        player.playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 0.9F, 0.8F);
    }

    private void damageGrapple(Player player) {
        if (!environment.random().roll(settings.durabilityLossChance())) {
            return;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!environment.itemTagger().is(item, GRAPPLE)) {
            return;
        }
        ItemMeta rawMeta = item.getItemMeta();
        if (!(rawMeta instanceof Damageable damageable)) {
            return;
        }
        int maximum = damageable.hasMaxDamage()
                ? damageable.getMaxDamage()
                : item.getType().getMaxDurability();
        int damage = Math.addExact(damageable.getDamage(), 1);
        if (maximum > 0 && damage >= maximum) {
            player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0F, 1.0F);
            return;
        }
        damageable.setDamage(damage);
        item.setItemMeta(damageable);
    }

    private void tagFromEnemyHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)
                || event.getFinalDamage() <= 0.0D
                || !environment.activeClassGuard().isActive(victim, OfficialClassIds.SCOUT)) {
            return;
        }
        Player attacker = attackingPlayer(event);
        if (attacker == null
                || !environment.teams().areEnemies(
                attacker.getUniqueId(), victim.getUniqueId())) {
            return;
        }
        environment.cooldowns().start(
                combatTagKey(victim.getUniqueId()), settings.combatTagDuration());
    }

    private static Player attackingPlayer(EntityDamageByEntityEvent event) {
        Entity causing = event.getDamageSource().getCausingEntity();
        if (causing instanceof Player player) {
            return player;
        }
        Entity damager = event.getDamager();
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile
                && projectile.getShooter() instanceof Player player) {
            return player;
        }
        return null;
    }

    private static boolean isInDeepWater(Player player) {
        return player.isInWater()
                && player.getEyeLocation().getBlock().getType() == Material.WATER;
    }

    private static void keepHookMoving(Player player, FishHook hook) {
        Vector velocity = hook.getVelocity();
        if (velocity.lengthSquared() < 0.04D) {
            velocity = player.getLocation().getDirection().multiply(1.25D);
        } else {
            velocity = velocity.normalize().multiply(Math.max(1.25D, hook.getVelocity().length()));
        }
        hook.setVelocity(velocity);
    }

    private void clearGrapple(UUID playerId, boolean removeHook) {
        GrappleSession session = grapples.remove(playerId);
        if (session == null) {
            return;
        }
        if (session.contactTask != null && !session.contactTask.isCancelled()) {
            session.contactTask.cancel();
        }
        if (removeHook && session.hook.isValid()) {
            session.hook.remove();
        }
    }

    private static CooldownKey grappleCooldownKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.SCOUT,
                GRAPPLE_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static CooldownKey combatTagKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.SCOUT,
                COMBAT_TAG_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.SCOUT);
        ClassItemDefinition sword = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.SCOUT, "sword"),
                "minecraft:golden_sword",
                1,
                "Golden Sword",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition grapple = ClassItemDefinition.simple(
                GRAPPLE,
                "minecraft:fishing_rod",
                1,
                "Grapple",
                ClassItemPolicy.utilitySoulbound());
        return ClassLoadout.overlay(
                ClassLoadout.overlay(common, new ClassLoadout(
                        OfficialClassIds.SCOUT,
                        List.of(new LoadoutEntry(sword, new InventoryPosition(0))))),
                new ClassLoadout(
                        OfficialClassIds.SCOUT,
                        List.of(new LoadoutEntry(grapple, new InventoryPosition(4)))));
    }

    private final class ScoutListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerFish(PlayerFishEvent event) {
            handleFish(event);
        }

        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
        public void onFishHookDamage(EntityDamageByEntityEvent event) {
            if (!(event.getDamager() instanceof FishHook hook)
                    || !(hook.getShooter() instanceof Player player)) {
                return;
            }
            GrappleSession session = grapples.get(player.getUniqueId());
            if (session != null && session.hook.getUniqueId().equals(hook.getUniqueId())) {
                event.setCancelled(true);
            }
        }

        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
        public void onFishHookHit(ProjectileHitEvent event) {
            if (!(event.getEntity() instanceof FishHook hook)
                    || event.getHitEntity() == null
                    || !(hook.getShooter() instanceof Player player)) {
                return;
            }
            GrappleSession session = grapples.get(player.getUniqueId());
            if (session == null
                    || !session.hook.getUniqueId().equals(hook.getUniqueId())) {
                return;
            }
            Vector continuedVelocity = hook.getVelocity().clone();
            event.setCancelled(true);
            hook.setHookedEntity(null);
            session.attachment = null;
            keepHookMoving(player, hook);
            environment.scheduler().runLater(1L, () -> {
                if (!hook.isValid()
                        || grapples.get(player.getUniqueId()) != session) {
                    return;
                }
                hook.setHookedEntity(null);
                if (continuedVelocity.lengthSquared() >= 0.04D) {
                    hook.setVelocity(continuedVelocity);
                } else {
                    keepHookMoving(player, hook);
                }
            });
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onEnemyDamage(EntityDamageByEntityEvent event) {
            tagFromEnemyHit(event);
        }

        @EventHandler(priority = EventPriority.MONITOR)
        public void onDeath(PlayerDeathEvent event) {
            UUID playerId = event.getEntity().getUniqueId();
            environment.cooldowns().reset(combatTagKey(playerId));
            clearGrapple(playerId, true);
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onFallDamage(EntityDamageEvent event) {
            if (event.getCause() == EntityDamageEvent.DamageCause.FALL
                    && event.getEntity() instanceof Player player
                    && environment.activeClassGuard().isActive(player, OfficialClassIds.SCOUT)
                    && environment.itemTagger().is(
                    player.getInventory().getItemInMainHand(), GRAPPLE)) {
                FinalDamageScaler.multiply(event, settings.fallDamageMultiplier());
            }
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onGrappleDamage(PlayerItemDamageEvent event) {
            if (environment.itemTagger().is(event.getItem(), GRAPPLE)) {
                event.setCancelled(true);
            }
        }
    }

    private static final class GrappleSession {
        private final FishHook hook;
        private Location attachment;
        private ScheduledTask contactTask;

        private GrappleSession(FishHook hook) {
            this.hook = Objects.requireNonNull(hook, "hook");
        }
    }

    private static final class SpeedSession {
        private final PotionEffect previous;
        private int elapsedTicks;
        private boolean applied;
        private ScheduledTask task;

        private SpeedSession(PotionEffect previous) {
            this.previous = previous;
        }
    }

    private record EffectStrip(PotionEffect effect, boolean removed) {
    }
}
