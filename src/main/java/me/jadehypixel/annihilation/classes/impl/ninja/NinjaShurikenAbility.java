package me.jadehypixel.annihilation.classes.impl.ninja;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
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
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class NinjaShurikenAbility implements Listener {
    private static final String COOLDOWN_ID = "shuriken_volley";
    private static final int MAXIMUM_CARRIED_ITEMS = 4;

    private final ClassEnvironment environment;
    private final NinjaSettings settings;
    private final ClassItemId shurikenId;
    private final ClassItemDefinition returnedShuriken;
    private final NinjaProjectileLauncher projectileLauncher;
    private final Map<UUID, ShurikenShot> shots = new HashMap<>();
    private final Map<UUID, List<ScheduledTask>> returnTasks = new HashMap<>();

    NinjaShurikenAbility(
            ClassEnvironment environment,
            NinjaSettings settings,
            ClassItemId shurikenId,
            ClassItemDefinition returnedShuriken,
            NinjaProjectileLauncher projectileLauncher
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.shurikenId = Objects.requireNonNull(shurikenId, "shurikenId");
        this.returnedShuriken = Objects.requireNonNull(returnedShuriken, "returnedShuriken");
        this.projectileLauncher = Objects.requireNonNull(
                projectileLauncher, "projectileLauncher");
        if (returnedShuriken.amount() != 1 || !returnedShuriken.id().equals(shurikenId)) {
            throw new IllegalArgumentException("Returned shuriken must be a single matching item");
        }
    }

    void onUnequip(UUID playerId) {
        finishShotsByOwner(Objects.requireNonNull(playerId, "playerId"));
        cancelReturns(playerId);
    }

    void onRoundEnd() {
        for (UUID projectileId : new ArrayList<>(shots.keySet())) {
            finishShot(projectileId);
        }
        returnTasks.values().stream().flatMap(List::stream).forEach(ScheduledTask::cancel);
        returnTasks.clear();
    }

    int trackedProjectileCount() {
        return shots.size();
    }

    int pendingReturnCount(UUID playerId) {
        List<ScheduledTask> tasks = returnTasks.get(playerId);
        return tasks == null ? 0 : (int) tasks.stream().filter(task -> !task.isCancelled()).count();
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        NinjaShurikenMode mode = mode(event.getAction());
        if (mode == null
                || event.useItemInHand() == Event.Result.DENY
                || event.getHand() != EquipmentSlot.HAND
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.NINJA)
                || !environment.itemTagger().is(event.getItem(), shurikenId)) {
            return;
        }

        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        event.setCancelled(true);
        Player caster = event.getPlayer();
        ItemStack carried = caster.getInventory().getItemInMainHand();
        if (!NinjaRules.canThrow(carried.getAmount())) {
            caster.sendActionBar(Component.text(
                    "The final Shuriken is reserved until another returns.",
                    NamedTextColor.RED));
            return;
        }

        CooldownKey cooldown = cooldown(caster.getUniqueId());
        if (!environment.cooldowns().tryStart(cooldown, settings.shurikenCooldown())) {
            environment.cooldownDisplay().show(
                    caster, "Shuriken", environment.cooldowns().remaining(cooldown));
            return;
        }

        consumeOne(caster, carried);
        launchVolley(caster, mode);
        scheduleReturn(caster.getUniqueId());
        caster.getWorld().playSound(
                caster.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 0.8F,
                mode == NinjaShurikenMode.PHYSICAL ? 1.35F : 1.75F);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onNativeDamage(EntityDamageByEntityEvent event) {
        if (shots.containsKey(event.getDamager().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        UUID projectileId = event.getEntity().getUniqueId();
        ShurikenShot shot = shots.get(projectileId);
        if (shot == null) {
            return;
        }

        Player caster = Bukkit.getPlayer(shot.ownerId);
        if (caster != null
                && caster.isOnline()
                && event.getHitEntity() instanceof Player target
                && environment.teams().areEnemies(
                caster.getUniqueId(), target.getUniqueId())) {
            hit(caster, target, event.getEntity().getVelocity(), shot.mode);
        }
        finishShot(projectileId);
    }

    private void launchVolley(Player caster, NinjaShurikenMode mode) {
        Vector direction = caster.getEyeLocation().getDirection().normalize();
        for (int index = 0; index < settings.shurikenProjectilesPerVolley(); index++) {
            double angle = NinjaRules.spreadAngleDegrees(
                    index,
                    settings.shurikenProjectilesPerVolley(),
                    settings.shurikenSpreadDegrees());
            Vector velocity = direction.clone()
                    .rotateAroundY(Math.toRadians(angle))
                    .multiply(settings.shurikenVelocity());
            Snowball projectile = projectileLauncher.launch(caster, velocity);
            projectile.setItem(new ItemStack(Material.PRISMARINE_CRYSTALS));
            ShurikenShot shot = new ShurikenShot(caster.getUniqueId(), mode);
            shots.put(projectile.getUniqueId(), shot);
            shot.expiryTask = environment.scheduler().runLater(
                    durationTicks(settings.shurikenProjectileLifetime()),
                    () -> finishShot(projectile.getUniqueId()));
        }
    }

    private void hit(
            Player caster,
            Player target,
            Vector projectileVelocity,
            NinjaShurikenMode mode
    ) {
        target.setNoDamageTicks(0);
        environment.combat().damage(caster, target, new ClassDamage(
                settings.shurikenDamage(), DamageKind.TRUE, false, false, true));
        target.setNoDamageTicks(0);
        if (!target.isDead()) {
            target.setVelocity(target.getVelocity().add(
                    NinjaRules.knockback(projectileVelocity, mode, settings)));
        }
        target.removePotionEffect(PotionEffectType.INVISIBILITY);
        if (mode == NinjaShurikenMode.MAGIC) {
            applyMagicEffect(target);
        }
        target.getWorld().spawnParticle(
                mode == NinjaShurikenMode.PHYSICAL ? Particle.CRIT : Particle.WITCH,
                target.getLocation().add(0.0D, 1.0D, 0.0D),
                5,
                0.2D,
                0.35D,
                0.2D,
                0.01D);
    }

    private void applyMagicEffect(Player target) {
        PotionEffectType type;
        Duration duration;
        if (environment.random().roll(0.5D)) {
            type = PotionEffectType.SLOWNESS;
            duration = settings.magicSlownessDuration();
        } else {
            type = PotionEffectType.POISON;
            duration = settings.magicPoisonDuration();
        }
        PotionEffect stacked = NinjaRules.stackedEffect(
                target.getPotionEffect(type), type, 0, durationTicks(duration));
        target.addPotionEffect(stacked);
    }

    private void scheduleReturn(UUID playerId) {
        final ScheduledTask[] holder = new ScheduledTask[1];
        ScheduledTask task = environment.scheduler().runLater(
                durationTicks(settings.shurikenReturnDelay()),
                () -> {
                    removeReturnTask(playerId, holder[0]);
                    returnOne(playerId);
                });
        holder[0] = task;
        returnTasks.computeIfAbsent(playerId, ignored -> new ArrayList<>()).add(task);
    }

    private void returnOne(UUID playerId) {
        Player player = Bukkit.getPlayer(playerId);
        if (player == null
                || !player.isOnline()
                || !environment.activeClassGuard().isActive(player, OfficialClassIds.NINJA)
                || carriedCount(player) >= MAXIMUM_CARRIED_ITEMS) {
            return;
        }
        for (ItemStack item : player.getInventory().getContents()) {
            if (environment.itemTagger().is(item, shurikenId)
                    && item.getAmount() < item.getMaxStackSize()) {
                item.setAmount(item.getAmount() + 1);
                player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.5F, 1.6F);
                return;
            }
        }
        ItemStack returned = environment.itemFactory().create(returnedShuriken);
        if (player.getInventory().addItem(returned).isEmpty()) {
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.5F, 1.6F);
        }
    }

    private int carriedCount(Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (environment.itemTagger().is(item, shurikenId)) {
                count = Math.addExact(count, item.getAmount());
            }
        }
        return count;
    }

    private void finishShot(UUID projectileId) {
        ShurikenShot shot = shots.remove(projectileId);
        if (shot == null) {
            return;
        }
        cancel(shot.expiryTask);
        Entity projectile = Bukkit.getEntity(projectileId);
        if (projectile != null && projectile.isValid()) {
            projectile.remove();
        }
    }

    private void finishShotsByOwner(UUID ownerId) {
        shots.entrySet().stream()
                .filter(entry -> entry.getValue().ownerId.equals(ownerId))
                .map(Map.Entry::getKey)
                .toList()
                .forEach(this::finishShot);
    }

    private void cancelReturns(UUID playerId) {
        List<ScheduledTask> tasks = returnTasks.remove(playerId);
        if (tasks != null) {
            tasks.forEach(ScheduledTask::cancel);
        }
    }

    private void removeReturnTask(UUID playerId, ScheduledTask task) {
        List<ScheduledTask> tasks = returnTasks.get(playerId);
        if (tasks == null) {
            return;
        }
        tasks.remove(task);
        if (tasks.isEmpty()) {
            returnTasks.remove(playerId);
        }
    }

    private static void consumeOne(Player player, ItemStack current) {
        ItemStack replacement = current.clone();
        replacement.setAmount(current.getAmount() - 1);
        player.getInventory().setItemInMainHand(replacement);
    }

    private static NinjaShurikenMode mode(Action action) {
        return switch (action) {
            case RIGHT_CLICK_AIR, RIGHT_CLICK_BLOCK -> NinjaShurikenMode.PHYSICAL;
            case LEFT_CLICK_AIR, LEFT_CLICK_BLOCK -> NinjaShurikenMode.MAGIC;
            default -> null;
        };
    }

    private static CooldownKey cooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.NINJA,
                COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static int durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        return Math.toIntExact(Math.max(0L, Math.addExact(nanos, 49_999_999L) / 50_000_000L));
    }

    private static void cancel(ScheduledTask task) {
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private static final class ShurikenShot {
        private final UUID ownerId;
        private final NinjaShurikenMode mode;
        private ScheduledTask expiryTask;

        private ShurikenShot(UUID ownerId, NinjaShurikenMode mode) {
            this.ownerId = ownerId;
            this.mode = mode;
        }
    }
}
