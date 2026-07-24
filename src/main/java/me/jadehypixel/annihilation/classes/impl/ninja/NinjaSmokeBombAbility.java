package me.jadehypixel.annihilation.classes.impl.ninja;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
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

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class NinjaSmokeBombAbility implements Listener {
    private static final String COOLDOWN_ID = "smoke_bomb";
    private static final long FIELD_TICK_PERIOD = 5L;

    private final ClassEnvironment environment;
    private final NinjaSettings settings;
    private final ClassItemId smokeBombId;
    private final NinjaProjectileLauncher projectileLauncher;
    private final Map<UUID, ThrownBomb> thrownBombs = new HashMap<>();
    private final List<SmokeField> fields = new ArrayList<>();

    NinjaSmokeBombAbility(
            ClassEnvironment environment,
            NinjaSettings settings,
            ClassItemId smokeBombId,
            NinjaProjectileLauncher projectileLauncher
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.smokeBombId = Objects.requireNonNull(smokeBombId, "smokeBombId");
        this.projectileLauncher = Objects.requireNonNull(
                projectileLauncher, "projectileLauncher");
        environment.scheduler().runRepeating(1L, 1L, this::tickThrownBombs);
    }

    void onRoundEnd() {
        for (UUID projectileId : new ArrayList<>(thrownBombs.keySet())) {
            removeThrownBomb(projectileId, true);
        }
        for (SmokeField field : List.copyOf(fields)) {
            closeField(field);
        }
        fields.clear();
    }

    int thrownBombCount() {
        return thrownBombs.size();
    }

    int activeFieldCount() {
        return fields.size();
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        if (event.useItemInHand() == Event.Result.DENY
                || event.getHand() != EquipmentSlot.HAND
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.NINJA)
                || !environment.itemTagger().is(event.getItem(), smokeBombId)) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR
                && action != Action.RIGHT_CLICK_BLOCK
                && action != Action.LEFT_CLICK_AIR
                && action != Action.LEFT_CLICK_BLOCK) {
            return;
        }

        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        event.setCancelled(true);
        Player caster = event.getPlayer();
        CooldownKey cooldown = cooldown(caster.getUniqueId());
        if (!environment.cooldowns().tryStart(cooldown, settings.smokeCooldown())) {
            environment.cooldownDisplay().show(
                    caster, "Smoke Bomb", environment.cooldowns().remaining(cooldown));
            return;
        }

        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            activateField(caster.getUniqueId(), caster.getLocation());
        } else {
            throwBomb(caster);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onNativeDamage(EntityDamageByEntityEvent event) {
        if (thrownBombs.containsKey(event.getDamager().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        ThrownBomb bomb = thrownBombs.get(event.getEntity().getUniqueId());
        if (bomb == null) {
            return;
        }
        bomb.lastLocation = event.getEntity().getLocation().clone();
        bomb.landed = true;
        event.getEntity().remove();
    }

    private void throwBomb(Player caster) {
        Snowball projectile = projectileLauncher.launch(
                caster, caster.getEyeLocation().getDirection().multiply(1.5D));
        projectile.setItem(new ItemStack(Material.FIREWORK_STAR));
        ThrownBomb bomb = new ThrownBomb(
                caster.getUniqueId(), projectile.getLocation().clone());
        thrownBombs.put(projectile.getUniqueId(), bomb);
        bomb.fuseTask = environment.scheduler().runLater(
                durationTicks(settings.smokeFuse()),
                () -> detonate(projectile.getUniqueId()));
        caster.getWorld().playSound(
                caster.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 1.0F, 0.75F);
    }

    private void tickThrownBombs() {
        for (Map.Entry<UUID, ThrownBomb> entry : new ArrayList<>(thrownBombs.entrySet())) {
            ThrownBomb bomb = entry.getValue();
            if (!bomb.landed) {
                Entity projectile = Bukkit.getEntity(entry.getKey());
                if (projectile != null && projectile.isValid()) {
                    bomb.lastLocation = projectile.getLocation().clone();
                } else {
                    bomb.landed = true;
                }
            }
            World world = bomb.lastLocation.getWorld();
            if (world != null) {
                world.spawnParticle(
                        Particle.SMOKE,
                        bomb.lastLocation,
                        2,
                        0.08D,
                        0.08D,
                        0.08D,
                        0.005D);
            }
        }
    }

    private void detonate(UUID projectileId) {
        ThrownBomb bomb = thrownBombs.get(projectileId);
        if (bomb == null) {
            return;
        }
        Location center = bomb.lastLocation.clone();
        UUID ownerId = bomb.ownerId;
        removeThrownBomb(projectileId, false);
        activateField(ownerId, center);
    }

    private void activateField(UUID ownerId, Location center) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        SmokeField field = new SmokeField(ownerId, center.clone());
        fields.add(field);
        field.task = environment.scheduler().runRepeating(
                0L, FIELD_TICK_PERIOD, () -> tickField(field));
        world.playSound(center, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.8F, 0.45F);
    }

    private void tickField(SmokeField field) {
        if (!fields.contains(field)) {
            return;
        }
        World world = field.center.getWorld();
        if (world == null) {
            closeField(field);
            return;
        }
        double radiusSquared = settings.smokeRadius() * settings.smokeRadius();
        for (Player nearby : world.getNearbyPlayers(field.center, settings.smokeRadius())) {
            if (nearby.isDead()
                    || nearby.getLocation().distanceSquared(field.center) > radiusSquared) {
                continue;
            }
            if (nearby.getUniqueId().equals(field.ownerId)
                    || environment.teams().areAllies(
                    field.ownerId, nearby.getUniqueId())) {
                applyMinimumEffect(
                        nearby,
                        PotionEffectType.SPEED,
                        settings.smokeSpeedLevel() - 1,
                        durationTicks(settings.smokeSpeedLinger()));
            } else if (environment.teams().areEnemies(
                    field.ownerId, nearby.getUniqueId())) {
                int ticks = durationTicks(settings.smokeEnemyEffectDuration());
                applyMinimumEffect(
                        nearby,
                        PotionEffectType.BLINDNESS,
                        settings.smokeEnemyEffectLevel() - 1,
                        ticks);
                applyMinimumEffect(
                        nearby,
                        PotionEffectType.SLOWNESS,
                        settings.smokeEnemyEffectLevel() - 1,
                        ticks);
            }
        }

        world.spawnParticle(
                Particle.LARGE_SMOKE,
                field.center.clone().add(0.0D, 0.8D, 0.0D),
                35,
                settings.smokeRadius() * 0.45D,
                1.0D,
                settings.smokeRadius() * 0.45D,
                0.015D);
        field.elapsedTicks = Math.addExact(field.elapsedTicks, FIELD_TICK_PERIOD);
        if (field.elapsedTicks >= durationTicks(settings.smokeFieldDuration())) {
            closeField(field);
        }
    }

    private static void applyMinimumEffect(
            Player player,
            PotionEffectType type,
            int amplifier,
            int durationTicks
    ) {
        if (durationTicks <= 0) {
            return;
        }
        PotionEffect current = player.getPotionEffect(type);
        if (current != null
                && (current.getAmplifier() > amplifier
                || current.getAmplifier() == amplifier
                && (current.isInfinite() || current.getDuration() >= durationTicks))) {
            return;
        }
        player.addPotionEffect(new PotionEffect(
                type, durationTicks, amplifier, false, true, true));
    }

    private void removeThrownBomb(UUID projectileId, boolean cancelFuse) {
        ThrownBomb bomb = thrownBombs.remove(projectileId);
        if (bomb == null) {
            return;
        }
        if (cancelFuse) {
            cancel(bomb.fuseTask);
        }
        Entity entity = Bukkit.getEntity(projectileId);
        if (entity != null && entity.isValid()) {
            entity.remove();
        }
    }

    private void closeField(SmokeField field) {
        fields.remove(field);
        cancel(field.task);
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

    private static final class ThrownBomb {
        private final UUID ownerId;
        private Location lastLocation;
        private boolean landed;
        private ScheduledTask fuseTask;

        private ThrownBomb(UUID ownerId, Location lastLocation) {
            this.ownerId = ownerId;
            this.lastLocation = lastLocation;
        }
    }

    private static final class SmokeField {
        private final UUID ownerId;
        private final Location center;
        private long elapsedTicks;
        private ScheduledTask task;

        private SmokeField(UUID ownerId, Location center) {
            this.ownerId = ownerId;
            this.center = center;
        }
    }
}
