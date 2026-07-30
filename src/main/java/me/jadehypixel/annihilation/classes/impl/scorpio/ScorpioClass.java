package me.jadehypixel.annihilation.classes.impl.scorpio;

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
import me.jadehypixel.annihilation.classes.lifecycle.ResourceLifetime;
import me.jadehypixel.annihilation.classes.lifecycle.RuntimeResource;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.movement.TimedFallDamageImmunityTracker;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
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

public final class ScorpioClass implements AnnihilationClass {
    public static final ClassItemId HOOK =
            ClassItemId.of(OfficialClassIds.SCORPIO, "hook");

    private static final String HOOK_COOLDOWN_ID = "hook";

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.SCORPIO,
            "Scorpio",
            "minecraft:nether_star",
            "Hook enemies to your edge or launch toward an ally.",
            List.of(
                    "Left-click throws an ally hook; right-click throws an enemy hook.",
                    "Enemies land in front of you and are protected from fall damage.",
                    "Every fourth consecutive enemy hook applies Weakness."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Scorpio"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Obvious Osmium 2.16.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-obvious-osmium-2-16-0.415696/")));
    private final ClassLoadout loadout = createLoadout();
    private final ScorpioLandingValidator landingValidator;
    private final ScorpioHookLauncher hookLauncher;
    private final Map<UUID, HookShot> hookShots = new HashMap<>();
    private final Map<UUID, Integer> enemyHookProgress = new HashMap<>();
    private ClassEnvironment environment;
    private ScorpioSettings settings;
    private TimedFallDamageImmunityTracker fallProtections;

    public ScorpioClass() {
        this(ScorpioLandingValidator.paper(), ScorpioHookLauncher.paper());
    }

    ScorpioClass(ScorpioLandingValidator landingValidator) {
        this(landingValidator, ScorpioHookLauncher.paper());
    }

    ScorpioClass(
            ScorpioLandingValidator landingValidator,
            ScorpioHookLauncher hookLauncher
    ) {
        this.landingValidator = Objects.requireNonNull(landingValidator, "landingValidator");
        this.hookLauncher = Objects.requireNonNull(hookLauncher, "hookLauncher");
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
        return List.of(new ScorpioListener());
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        enemyHookProgress.remove(context.playerId());
    }

    @Override
    public void onRoundEnd() {
        for (UUID projectileId : new ArrayList<>(hookShots.keySet())) {
            finishShot(projectileId, false);
        }
        enemyHookProgress.clear();
        if (fallProtections != null) {
            fallProtections.clear();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.SCORPIO);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Scorpio is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = ScorpioSettings.from(
                    checked.configs().forClass(OfficialClassIds.SCORPIO));
            fallProtections = new TimedFallDamageImmunityTracker(
                    checked.fallDamageImmunities(), checked.scheduler());
        }
    }

    private void throwHook(Player caster, HookMode mode) {
        CooldownKey cooldown = hookCooldown(caster.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    caster, "Hook", environment.cooldowns().remaining(cooldown));
            return;
        }
        if (environment.movementStatuses().isImmobilized(caster.getUniqueId())
                || environment.movementStatuses().isMovementImmune(caster.getUniqueId())) {
            caster.sendActionBar(Component.text(
                    "You cannot throw a hook right now.", NamedTextColor.RED));
            return;
        }

        Snowball projectile = hookLauncher.launch(caster);
        projectile.setVelocity(projectile.getVelocity()
                .multiply(settings.projectileSpeedMultiplier()));
        projectile.setItem(new ItemStack(Material.NETHER_STAR));
        HookShot shot = new HookShot(
                projectile.getUniqueId(),
                caster.getUniqueId(),
                mode,
                caster.getLocation().clone());
        hookShots.put(projectile.getUniqueId(), shot);
        shot.runtimeResource = environment.players().runtime(caster.getUniqueId()).track(
                ResourceLifetime.ACTIVE_CLASS,
                () -> finishShot(projectile.getUniqueId(), false));
        shot.expiryTask = environment.scheduler().runLater(
                durationTicks(settings.hookLifetime()),
                () -> finishShot(projectile.getUniqueId(), false));
        shot.trailTask = environment.scheduler().runRepeating(
                1L,
                1L,
                () -> showTrail(projectile.getUniqueId()));
        environment.cooldowns().start(cooldown, settings.hookCooldown());
        caster.getWorld().playSound(
                caster.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 1.0F, 1.0F);
    }

    private void showTrail(UUID projectileId) {
        HookShot shot = hookShots.get(projectileId);
        if (shot == null) {
            return;
        }
        if (shot.pendingTeleport) {
            return;
        }
        Entity entity = Bukkit.getEntity(projectileId);
        Player caster = Bukkit.getPlayer(shot.casterId);
        if (entity == null || !entity.isValid() || caster == null || !caster.isOnline()) {
            finishShot(projectileId, false);
            return;
        }
        caster.spawnParticle(
                Particle.CRIT,
                entity.getLocation(),
                1,
                0.0D,
                0.0D,
                0.0D,
                0.0D);
    }

    private boolean pullEnemy(
            Player caster,
            Player target,
            Location launchLocation
    ) {
        if (!isEligible(caster, target)
                || !environment.teams().areEnemies(
                caster.getUniqueId(), target.getUniqueId())) {
            return false;
        }
        if (!environment.regions().isInsidePlayableMap(caster.getLocation())) {
            caster.sendActionBar(Component.text(
                    "You cannot pull an enemy from outside the map border.",
                    NamedTextColor.RED));
            return false;
        }
        if (environment.movementStatuses().isMovementImmune(target.getUniqueId())) {
            caster.sendActionBar(Component.text(
                    "That enemy is immune to movement abilities.", NamedTextColor.RED));
            return false;
        }
        Optional<org.bukkit.Location> destination = landingValidator.destination(
                launchLocation, settings.enemyLandingDistance());
        if (destination.isEmpty()) {
            caster.sendActionBar(Component.text(
                    "There is not enough room in front of you.", NamedTextColor.RED));
            return false;
        }
        if (!environment.regions().isInsidePlayableMap(destination.orElseThrow())
                || environment.regions().isProtectedFor(
                target.getUniqueId(), destination.orElseThrow())) {
            caster.sendActionBar(Component.text(
                    "The hook destination is protected.", NamedTextColor.RED));
            return false;
        }
        if (!target.teleport(
                destination.orElseThrow(), PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            caster.sendActionBar(Component.text(
                    "The hook teleport was interrupted.", NamedTextColor.RED));
            return false;
        }

        fallProtections.grant(
                target.getUniqueId(), durationTicks(settings.enemyFallImmunity()));
        ScorpioRules.EnemyHookProgress progress = ScorpioRules.successfulEnemyHook(
                enemyHookProgress.getOrDefault(caster.getUniqueId(), 0),
                settings.successfulHooksBeforeWeakness());
        enemyHookProgress.put(caster.getUniqueId(), progress.completedSuccesses());
        if (progress.appliesWeakness() && !settings.weaknessDuration().isZero()) {
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.WEAKNESS,
                    durationTicks(settings.weaknessDuration()),
                    settings.weaknessLevel() - 1,
                    false,
                    true,
                    true));
        }
        caster.sendActionBar(Component.text(
                "Hooked " + target.getName() + ".", NamedTextColor.GREEN));
        target.sendActionBar(Component.text(
                "You were hooked by " + caster.getName() + ".", NamedTextColor.RED));
        return true;
    }

    private void delayEnemyPull(UUID projectileId, HookShot shot, Player target) {
        shot.pendingTeleport = true;
        cancel(shot.expiryTask);
        cancel(shot.trailTask);
        Entity projectile = Bukkit.getEntity(projectileId);
        if (projectile != null) {
            projectile.remove();
        }
        shot.delayedTeleportTask = environment.scheduler().runLater(
                durationTicks(settings.enemyTeleportDelay()), () -> {
                    if (hookShots.get(projectileId) != shot) {
                        return;
                    }
                    Player caster = Bukkit.getPlayer(shot.casterId);
                    boolean success = caster != null
                            && environment.activeClassGuard().isActive(
                            caster, OfficialClassIds.SCORPIO)
                            && pullEnemy(caster, target, shot.launchLocation);
                    finishShot(projectileId, success);
                });
    }

    private boolean launchToAlly(Player caster, Player target) {
        if (!isEligible(caster, target)
                || !environment.teams().areAllies(
                caster.getUniqueId(), target.getUniqueId())
                || environment.movementStatuses().isImmobilized(caster.getUniqueId())
                || environment.movementStatuses().isMovementImmune(caster.getUniqueId())) {
            return false;
        }
        Vector velocity = ScorpioRules.horizontalLaunch(
                caster.getLocation().toVector(),
                target.getLocation().toVector(),
                settings.allyLaunchSpeed());
        caster.setVelocity(velocity);
        fallProtections.grant(
                caster.getUniqueId(), durationTicks(settings.allyFallImmunity()));
        caster.sendActionBar(Component.text(
                "Launched toward " + target.getName() + ".", NamedTextColor.GREEN));
        return true;
    }

    private boolean isEligible(Player caster, Player target) {
        return !caster.equals(target)
                && caster.isValid()
                && !caster.isDead()
                && target.isValid()
                && !target.isDead()
                && target.getGameMode() != GameMode.SPECTATOR
                && caster.getWorld().equals(target.getWorld());
    }

    private boolean matches(HookShot shot, Player target) {
        return shot.mode == HookMode.ENEMY
                ? environment.teams().areEnemies(shot.casterId, target.getUniqueId())
                : environment.teams().areAllies(shot.casterId, target.getUniqueId());
    }

    private void finishShot(UUID projectileId, boolean successfulEnemyHook) {
        HookShot shot = hookShots.remove(projectileId);
        if (shot == null) {
            return;
        }
        if (shot.mode == HookMode.ENEMY && !successfulEnemyHook) {
            enemyHookProgress.remove(shot.casterId);
        }
        cancel(shot.expiryTask);
        cancel(shot.trailTask);
        cancel(shot.delayedTeleportTask);
        Entity projectile = Bukkit.getEntity(projectileId);
        if (projectile != null && projectile.isValid()) {
            projectile.remove();
        }
        if (shot.runtimeResource != null && !shot.runtimeResource.isClosed()) {
            shot.runtimeResource.close();
        }
    }

    private void finishShotsByCaster(UUID casterId) {
        hookShots.values().stream()
                .filter(shot -> shot.casterId.equals(casterId))
                .map(shot -> shot.projectileId)
                .toList()
                .forEach(projectileId -> finishShot(projectileId, false));
    }

    private static void cancel(ScheduledTask task) {
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private static int durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        if (nanos == 0L) {
            return 0;
        }
        return Math.toIntExact(Math.max(
                1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L));
    }

    private static CooldownKey hookCooldown(UUID casterId) {
        return new CooldownKey(
                OfficialClassIds.SCORPIO,
                HOOK_COOLDOWN_ID,
                CooldownScope.PLAYER,
                casterId.toString());
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.SCORPIO);
        ClassItemDefinition sword = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.SCORPIO, "sword"),
                "minecraft:stone_sword",
                1,
                "Stone Sword",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition hook = ClassItemDefinition.simple(
                HOOK,
                "minecraft:nether_star",
                1,
                "Hook",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.SCORPIO,
                List.of(
                        new LoadoutEntry(sword, new InventoryPosition(0)),
                        new LoadoutEntry(hook, new InventoryPosition(4)))));
    }

    private final class ScorpioListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.SCORPIO)
                    || !environment.itemTagger().is(event.getItem(), HOOK)) {
                return;
            }
            HookMode mode;
            Action action = event.getAction();
            if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
                mode = HookMode.ENEMY;
                event.setUseInteractedBlock(Event.Result.DENY);
            } else if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
                mode = HookMode.ALLY;
            } else {
                return;
            }
            event.setUseItemInHand(Event.Result.DENY);
            event.setCancelled(true);
            throwHook(event.getPlayer(), mode);
        }

        @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
        public void onProjectileHit(ProjectileHitEvent event) {
            UUID projectileId = event.getEntity().getUniqueId();
            HookShot shot = hookShots.get(projectileId);
            if (shot == null) {
                return;
            }
            if (event.getHitEntity() != null
                    && (!(event.getHitEntity() instanceof Player player)
                    || !matches(shot, player))) {
                event.setCancelled(true);
                return;
            }
            Player caster = Bukkit.getPlayer(shot.casterId);
            boolean success = false;
            if (caster != null
                    && environment.activeClassGuard().isActive(
                    caster, OfficialClassIds.SCORPIO)
                    && event.getHitEntity() instanceof Player target
                    && matches(shot, target)) {
                if (shot.mode == HookMode.ENEMY) {
                    delayEnemyPull(projectileId, shot, target);
                    return;
                }
                success = launchToAlly(caster, target);
            }
            finishShot(projectileId, shot.mode == HookMode.ENEMY && success);
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onProjectileDamage(EntityDamageByEntityEvent event) {
            if (hookShots.containsKey(event.getDamager().getUniqueId())) {
                event.setCancelled(true);
            }
        }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onPlayerDeath(PlayerDeathEvent event) {
            UUID playerId = event.getPlayer().getUniqueId();
            finishShotsByCaster(playerId);
            enemyHookProgress.remove(playerId);
            fallProtections.revoke(playerId);
        }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onPlayerQuit(PlayerQuitEvent event) {
            UUID playerId = event.getPlayer().getUniqueId();
            finishShotsByCaster(playerId);
            enemyHookProgress.remove(playerId);
            fallProtections.revoke(playerId);
        }
    }

    private enum HookMode {
        ALLY,
        ENEMY
    }

    private static final class HookShot {
        private final UUID projectileId;
        private final UUID casterId;
        private final HookMode mode;
        private final Location launchLocation;
        private RuntimeResource runtimeResource;
        private ScheduledTask expiryTask;
        private ScheduledTask trailTask;
        private ScheduledTask delayedTeleportTask;
        private boolean pendingTeleport;

        private HookShot(
                UUID projectileId,
                UUID casterId,
                HookMode mode,
                Location launchLocation
        ) {
            this.projectileId = projectileId;
            this.casterId = casterId;
            this.mode = mode;
            this.launchLocation = launchLocation.clone();
        }
    }
}
