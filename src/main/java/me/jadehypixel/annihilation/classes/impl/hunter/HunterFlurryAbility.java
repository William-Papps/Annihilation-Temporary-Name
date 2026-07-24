package me.jadehypixel.annihilation.classes.impl.hunter;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.visibility.PrivateGlowingSession;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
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
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Owns the current target-per-enemy, native axis-moving Shulker-missile Flurry. */
final class HunterFlurryAbility implements Listener {
    private static final String COOLDOWN_ID = "flurry";

    private final ClassEnvironment environment;
    private final HunterSettings settings;
    private final ClassItemId flurryId;
    private final HunterMissileLauncher launcher;
    private final HunterTeamDoorBreaker teamDoorBreaker;
    private final PrivateGlowingSession.Presenter glowingPresenter;
    private final Map<UUID, Missile> missiles = new HashMap<>();
    private final Map<GlowKey, GlowLease> glows = new HashMap<>();

    HunterFlurryAbility(
            ClassEnvironment environment,
            HunterSettings settings,
            ClassItemId flurryId,
            HunterMissileLauncher launcher,
            HunterTeamDoorBreaker teamDoorBreaker,
            PrivateGlowingSession.Presenter glowingPresenter
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.flurryId = Objects.requireNonNull(flurryId, "flurryId");
        this.launcher = Objects.requireNonNull(launcher, "launcher");
        this.teamDoorBreaker = Objects.requireNonNull(teamDoorBreaker, "teamDoorBreaker");
        this.glowingPresenter = Objects.requireNonNull(glowingPresenter, "glowingPresenter");
        environment.scheduler().runRepeating(1L, 1L, this::auditMissiles);
    }

    void onUnequip(UUID hunterId) {
        UUID checked = Objects.requireNonNull(hunterId, "hunterId");
        missiles.entrySet().stream()
                .filter(entry -> entry.getValue().hunterId.equals(checked))
                .map(Map.Entry::getKey)
                .toList()
                .forEach(this::finishMissile);
        glows.keySet().stream()
                .filter(key -> key.hunterId.equals(checked))
                .toList()
                .forEach(this::closeGlow);
    }

    void onRoundEnd() {
        new ArrayList<>(missiles.keySet()).forEach(this::finishMissile);
        new ArrayList<>(glows.keySet()).forEach(this::closeGlow);
    }

    int missileCount() {
        return missiles.size();
    }

    int glowCount() {
        return glows.size();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if ((action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK)
                || event.getHand() != EquipmentSlot.HAND
                || event.useItemInHand() == Event.Result.DENY
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.HUNTER)
                || !environment.itemTagger().is(event.getItem(), flurryId)) {
            return;
        }

        event.setCancelled(true);
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        Player hunter = event.getPlayer();
        CooldownKey cooldown = cooldown(hunter.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    hunter, "Flurry", environment.cooldowns().remaining(cooldown));
            return;
        }

        List<Player> targets = targets(hunter);
        if (targets.isEmpty()) {
            hunter.sendActionBar(Component.text(
                    "Flurry found no enemies within 10 blocks.", NamedTextColor.RED));
            return;
        }
        environment.cooldowns().start(cooldown, settings.flurryCooldown());
        targets.forEach(target -> launch(hunter, target));
        hunter.getWorld().playSound(
                hunter.getLocation(), Sound.ENTITY_SHULKER_SHOOT, 1.0F, 1.2F);
        hunter.sendActionBar(Component.text(
                "Flurry launched " + targets.size()
                        + (targets.size() == 1 ? " missile." : " missiles."),
                NamedTextColor.LIGHT_PURPLE));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onNativeMissileDamage(EntityDamageByEntityEvent event) {
        Missile missile = missiles.get(event.getDamager().getUniqueId());
        if (missile == null) {
            return;
        }
        event.setCancelled(true);
        Projectile projectile = missile.projectile;
        Vector velocity = projectile.getVelocity();
        Player hunter = Bukkit.getPlayer(missile.hunterId);
        Player target = event.getEntity() instanceof Player player ? player : null;
        detachMissile(projectile.getUniqueId());
        if (hunter == null
                || !hunter.isOnline()
                || target == null
                || !environment.teams().areEnemies(
                hunter.getUniqueId(), target.getUniqueId())) {
            projectile.remove();
            return;
        }

        try {
            environment.combat().damage(hunter, projectile, target, new ClassDamage(
                    settings.flurryDamage(), DamageKind.PROJECTILE, false, false, true));
            Vector direction = velocity;
            if (direction.clone().setY(0.0D).lengthSquared() == 0.0D) {
                direction = target.getLocation().toVector()
                        .subtract(hunter.getLocation().toVector());
            }
            target.setVelocity(target.getVelocity().add(HunterRules.knockback(
                    direction,
                    settings.flurryHorizontalKnockback(),
                    settings.flurryVerticalKnockback())));
            environment.cooldowns().reduce(
                    cooldown(hunter.getUniqueId()), settings.flurryCooldownReductionPerHit());
            showGlow(hunter, target);
            target.getWorld().spawnParticle(
                    Particle.END_ROD,
                    target.getLocation().add(0.0D, 1.0D, 0.0D),
                    12,
                    0.3D,
                    0.45D,
                    0.3D,
                    0.03D);
            target.getWorld().playSound(
                    target.getLocation(), Sound.ENTITY_SHULKER_BULLET_HIT, 0.9F, 1.0F);
        } finally {
            projectile.remove();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMissilePunched(EntityDamageEvent event) {
        UUID entityId = event.getEntity().getUniqueId();
        if (!missiles.containsKey(entityId)) {
            return;
        }
        event.setCancelled(true);
        finishMissile(entityId);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onProjectileHit(ProjectileHitEvent event) {
        UUID projectileId = event.getEntity().getUniqueId();
        if (!missiles.containsKey(projectileId)) {
            return;
        }
        if (event.getHitEntity() != null) {
            environment.scheduler().runLater(1L, () -> finishMissile(projectileId));
        } else {
            finishMissile(projectileId);
        }
    }

    private List<Player> targets(Player hunter) {
        double radius = settings.flurryRadius();
        Location origin = hunter.getLocation();
        return hunter.getWorld().getNearbyPlayers(origin, radius).stream()
                .filter(target -> !target.isDead() && target.isOnline())
                .filter(target -> environment.teams().areEnemies(
                hunter.getUniqueId(), target.getUniqueId()))
                .filter(target -> HunterRules.withinRadius(
                target.getLocation().distanceSquared(origin), radius))
                .sorted(Comparator.comparing(Player::getUniqueId))
                .toList();
    }

    private void launch(Player hunter, Player target) {
        Projectile projectile = launcher.launch(hunter, target);
        projectile.setGlowing(true);
        Missile missile = new Missile(
                hunter.getUniqueId(), target.getUniqueId(), projectile);
        missiles.put(projectile.getUniqueId(), missile);
        missile.expiryTask = environment.scheduler().runLater(
                durationTicks(settings.flurryLifetime()),
                () -> finishMissile(projectile.getUniqueId()));
    }

    private void auditMissiles() {
        for (Map.Entry<UUID, Missile> entry : List.copyOf(missiles.entrySet())) {
            Missile missile = entry.getValue();
            Player hunter = Bukkit.getPlayer(missile.hunterId);
            Player target = Bukkit.getPlayer(missile.targetId);
            if (!missile.projectile.isValid()
                    || hunter == null
                    || !hunter.isOnline()
                    || target == null
                    || !target.isOnline()
                    || target.isDead()) {
                finishMissile(entry.getKey());
                continue;
            }
            Vector direction = missile.projectile.getVelocity();
            if (direction.lengthSquared() == 0.0D) {
                direction = target.getLocation().toVector()
                        .subtract(missile.projectile.getLocation().toVector());
            }
            if (direction.lengthSquared() == 0.0D) {
                continue;
            }
            Block ahead = missile.projectile.getLocation().add(
                    direction.normalize().multiply(0.8D)).getBlock();
            if (teamDoorBreaker.tryBreakEnemyDoor(hunter, ahead)) {
                ahead.getWorld().playSound(
                        ahead.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.0F, 0.9F);
            }
        }
    }

    private void showGlow(Player hunter, Player target) {
        GlowKey key = new GlowKey(hunter.getUniqueId(), target.getUniqueId());
        closeGlow(key);
        int ticks = durationTicks(settings.flurryGlowDuration());
        PrivateGlowingSession session = new PrivateGlowingSession(
                hunter, List.of(target), ticks, glowingPresenter);
        GlowLease lease = new GlowLease(session);
        glows.put(key, lease);
        lease.expiryTask = environment.scheduler().runLater(ticks, () -> closeGlow(key));
    }

    private void finishMissile(UUID projectileId) {
        Missile missile = detachMissile(projectileId);
        if (missile == null) {
            return;
        }
        missile.projectile.remove();
    }

    private Missile detachMissile(UUID projectileId) {
        Missile missile = missiles.remove(projectileId);
        if (missile == null) {
            return null;
        }
        if (missile.expiryTask != null) {
            missile.expiryTask.cancel();
        }
        return missile;
    }

    private void closeGlow(GlowKey key) {
        GlowLease lease = glows.remove(key);
        if (lease == null) {
            return;
        }
        if (lease.expiryTask != null) {
            lease.expiryTask.cancel();
        }
        lease.session.close();
    }

    private static CooldownKey cooldown(UUID hunterId) {
        return new CooldownKey(
                OfficialClassIds.HUNTER,
                COOLDOWN_ID,
                CooldownScope.PLAYER,
                hunterId.toString());
    }

    private static int durationTicks(Duration duration) {
        return Math.toIntExact(duration.toMillis() / 50L);
    }

    private static final class Missile {
        private final UUID hunterId;
        private final UUID targetId;
        private final Projectile projectile;
        private ScheduledTask expiryTask;

        private Missile(UUID hunterId, UUID targetId, Projectile projectile) {
            this.hunterId = Objects.requireNonNull(hunterId, "hunterId");
            this.targetId = Objects.requireNonNull(targetId, "targetId");
            this.projectile = Objects.requireNonNull(projectile, "projectile");
        }
    }

    private record GlowKey(UUID hunterId, UUID targetId) {
        private GlowKey {
            hunterId = Objects.requireNonNull(hunterId, "hunterId");
            targetId = Objects.requireNonNull(targetId, "targetId");
        }
    }

    private static final class GlowLease {
        private final PrivateGlowingSession session;
        private ScheduledTask expiryTask;

        private GlowLease(PrivateGlowingSession session) {
            this.session = Objects.requireNonNull(session, "session");
        }
    }
}
