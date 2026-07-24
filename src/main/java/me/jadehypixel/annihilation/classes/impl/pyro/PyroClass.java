package me.jadehypixel.annihilation.classes.impl.pyro;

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
import me.jadehypixel.annihilation.classes.item.PotionItemData;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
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

public final class PyroClass implements AnnihilationClass {
    public static final ClassItemId FIRESTORM =
            ClassItemId.of(OfficialClassIds.PYRO, "firestorm");

    private static final String FIRESTORM_COOLDOWN_ID = "firestorm";
    private static final long PROJECTILE_TRACKING_TICKS = 1_200L;

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.PYRO,
            "Pyro",
            "minecraft:fire_charge",
            "Command fire while remaining immune to its damage.",
            List.of(
                    "Ignore fire, lava, burning, and fireball damage.",
                    "Melee hits can ignite enemies and every Bow fires burning arrows.",
                    "Firestorm burns enemies while extinguishing and protecting allies."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Pyro"),
                    ClassSource.of(
                            "Official December 2013 update",
                            "https://shotbow.net/forum/threads/annihilation-december-update-part2.131317/page-9"),
                    ClassSource.of(
                            "Official 1.6.3 patch notes",
                            "https://shotbow.net/forum/threads/annihilation-patch-notes-1-6-3.282310/"))
    );
    private final ClassLoadout loadout = createLoadout();
    private final Map<UUID, UUID> pyroProjectiles = new HashMap<>();
    private final Map<UUID, ScheduledTask> projectileCleanupTasks = new HashMap<>();
    private ClassEnvironment environment;
    private PyroSettings settings;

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
        return List.of(new PyroListener());
    }

    @Override
    public void onEquip(ClassPlayerContext context) {
        Player player = Bukkit.getPlayer(context.playerId());
        if (player != null) {
            environment.fires().extinguish(player);
        }
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        // Fired arrows intentionally retain their class behavior after class/life changes.
    }

    @Override
    public void onRoundEnd() {
        projectileCleanupTasks.values().forEach(ScheduledTask::cancel);
        projectileCleanupTasks.clear();
        pyroProjectiles.clear();
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.PYRO);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Pyro is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = PyroSettings.from(checked.configs().forClass(OfficialClassIds.PYRO));
        }
    }

    private void activateFirestorm(Player caster) {
        CooldownKey key = cooldownKey(caster.getUniqueId());
        if (!environment.cooldowns().tryStart(key, settings.firestormCooldown())) {
            environment.cooldownDisplay().show(
                    caster, "Firestorm", environment.cooldowns().remaining(key));
            return;
        }

        int enemies = 0;
        int allies = 0;
        for (Player nearby : caster.getWorld().getNearbyPlayers(
                caster.getLocation(), settings.firestormRadius())) {
            if (nearby.getUniqueId().equals(caster.getUniqueId())) {
                continue;
            }
            if (environment.teams().areEnemies(
                    caster.getUniqueId(), nearby.getUniqueId())) {
                if (nearby.getFireTicks() > 0) {
                    environment.combat().damage(caster, nearby, new ClassDamage(
                            settings.firestormBurningBonusDamage(),
                            DamageKind.FIRE,
                            false,
                            false,
                            true));
                    enemies++;
                } else if (ignite(caster, nearby, settings.firestormEnemyBurnDuration())) {
                    enemies++;
                }
            } else if (environment.teams().areAllies(
                    caster.getUniqueId(), nearby.getUniqueId())) {
                environment.fires().extinguish(nearby);
                applyFireResistance(nearby);
                allies++;
            }
        }

        caster.getWorld().spawnParticle(
                Particle.FLAME,
                caster.getLocation().add(0.0D, 1.0D, 0.0D),
                60,
                settings.firestormRadius() * 0.45D,
                0.8D,
                settings.firestormRadius() * 0.45D,
                0.04D);
        caster.playSound(caster.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.0F, 0.8F);
        caster.sendActionBar(Component.text(
                "Firestorm: " + enemies + " enemies, " + allies + " allies",
                NamedTextColor.GOLD));
    }

    private boolean ignite(Projectile source, Player target, Duration duration) {
        return !duration.isZero() && environment.fires().ignite(source, target, duration);
    }

    private boolean ignite(Player source, Player target, Duration duration) {
        return !duration.isZero() && environment.fires().ignite(source, target, duration);
    }

    private void applyFireResistance(Player player) {
        if (settings.firestormAllyResistanceDuration().isZero()) {
            return;
        }
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.FIRE_RESISTANCE,
                durationTicks(settings.firestormAllyResistanceDuration()),
                0,
                false,
                true,
                true));
    }

    private void trackProjectile(Player owner, AbstractArrow arrow) {
        UUID projectileId = arrow.getUniqueId();
        pyroProjectiles.put(projectileId, owner.getUniqueId());
        ScheduledTask previous = projectileCleanupTasks.put(
                projectileId,
                environment.scheduler().runLater(
                        PROJECTILE_TRACKING_TICKS,
                        () -> removeProjectile(projectileId)));
        if (previous != null && !previous.isCancelled()) {
            previous.cancel();
        }
    }

    private void removeProjectileLater(UUID projectileId) {
        ScheduledTask previous = projectileCleanupTasks.put(
                projectileId,
                environment.scheduler().runLater(1L, () -> removeProjectile(projectileId)));
        if (previous != null && !previous.isCancelled()) {
            previous.cancel();
        }
    }

    private void removeProjectile(UUID projectileId) {
        pyroProjectiles.remove(projectileId);
        ScheduledTask task = projectileCleanupTasks.remove(projectileId);
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private static CooldownKey cooldownKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.PYRO,
                FIRESTORM_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static int durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        return Math.toIntExact(Math.max(1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L));
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.PYRO);
        ClassItemDefinition sword = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.PYRO, "sword"),
                "minecraft:stone_sword",
                1,
                "Stone Sword",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition firestorm = ClassItemDefinition.simple(
                FIRESTORM,
                "minecraft:fire_charge",
                1,
                "Firestorm",
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition healingPotion = new ClassItemDefinition(
                ClassItemId.of(OfficialClassIds.PYRO, "healing_potion"),
                "minecraft:potion",
                1,
                "Potion of Healing",
                List.of(),
                Map.of(),
                false,
                Optional.of(new PotionItemData("minecraft:healing")),
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.PYRO,
                List.of(
                        new LoadoutEntry(sword, new InventoryPosition(0)),
                        new LoadoutEntry(firestorm, new InventoryPosition(4)),
                        new LoadoutEntry(healingPotion, new InventoryPosition(5)))));
    }

    private final class PyroListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || (event.getAction() != Action.RIGHT_CLICK_AIR
                    && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.PYRO)
                    || !environment.itemTagger().is(event.getItem(), FIRESTORM)) {
                return;
            }
            event.setUseItemInHand(Event.Result.DENY);
            activateFirestorm(event.getPlayer());
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onDamage(EntityDamageEvent event) {
            if (!(event.getEntity() instanceof Player player)
                    || !environment.activeClassGuard().isActive(player, OfficialClassIds.PYRO)
                    || !PyroDamageRules.isFireDamage(
                    event.getCause(), event.getDamageSource().getDamageType().getKey().toString())) {
                return;
            }
            event.setCancelled(true);
            environment.fires().extinguish(player);
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onCombust(EntityCombustEvent event) {
            if (event.getEntity() instanceof Player player
                    && environment.activeClassGuard().isActive(player, OfficialClassIds.PYRO)) {
                event.setCancelled(true);
                environment.fires().extinguish(player);
            }
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onCombustByEntity(EntityCombustByEntityEvent event) {
            UUID ownerId = pyroProjectiles.get(event.getCombuster().getUniqueId());
            if (ownerId != null
                    && event.getEntity() instanceof Player target
                    && !environment.teams().areEnemies(ownerId, target.getUniqueId())) {
                event.setCancelled(true);
            }
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onMeleeDamage(EntityDamageByEntityEvent event) {
            if (!(event.getDamager() instanceof Player attacker)
                    || !(event.getEntity() instanceof Player target)
                    || !PyroDamageRules.isDirectMelee(event.getCause())
                    || event.getFinalDamage() <= 0.0D
                    || !environment.activeClassGuard().isActive(attacker, OfficialClassIds.PYRO)
                    || !environment.teams().areEnemies(
                    attacker.getUniqueId(), target.getUniqueId())
                    || !environment.random().roll(settings.meleeIgniteChance())) {
                return;
            }
            ignite(attacker, target, settings.meleeBurnDuration());
        }

        @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
        public void onShootBow(EntityShootBowEvent event) {
            if (!(event.getEntity() instanceof Player player)
                    || event.getBow() == null
                    || event.getBow().getType() != Material.BOW
                    || !(event.getProjectile() instanceof AbstractArrow arrow)
                    || !environment.activeClassGuard().isActive(player, OfficialClassIds.PYRO)) {
                return;
            }
            arrow.setFireTicks(Math.max(arrow.getFireTicks(), (int) PROJECTILE_TRACKING_TICKS));
            trackProjectile(player, arrow);
        }

        @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
        public void onProjectileHit(ProjectileHitEvent event) {
            UUID projectileId = event.getEntity().getUniqueId();
            UUID ownerId = pyroProjectiles.get(projectileId);
            if (ownerId == null) {
                return;
            }
            if (event.getHitEntity() instanceof Player target
                    && environment.teams().areEnemies(ownerId, target.getUniqueId())) {
                ignite(event.getEntity(), target, settings.arrowBurnDuration());
            }
            removeProjectileLater(projectileId);
        }
    }
}
