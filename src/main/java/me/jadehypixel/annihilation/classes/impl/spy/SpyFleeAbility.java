package me.jadehypixel.annihilation.classes.impl.spy;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

final class SpyFleeAbility implements Listener {
    private static final String COOLDOWN_ID = "flee";

    private final ClassEnvironment environment;
    private final SpySettings settings;
    private final ClassItemId itemId;
    private final SpyVanishAbility concealment;
    private final SpyCloneSpawner cloneSpawner;
    private final Map<UUID, CloneSession> clones = new HashMap<>();

    SpyFleeAbility(
            ClassEnvironment environment,
            SpySettings settings,
            ClassItemId itemId,
            SpyVanishAbility concealment,
            SpyCloneSpawner cloneSpawner
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.itemId = Objects.requireNonNull(itemId, "itemId");
        this.concealment = Objects.requireNonNull(concealment, "concealment");
        this.cloneSpawner = Objects.requireNonNull(cloneSpawner, "cloneSpawner");
    }

    int cloneCount() {
        return clones.size();
    }

    void clearOwner(UUID ownerId) {
        CloneSession session = clones.remove(ownerId);
        if (session != null) {
            close(session);
        }
    }

    void onRoundEnd() {
        new ArrayList<>(clones.keySet()).forEach(this::clearOwner);
    }

    private void activate(Player spy) {
        CooldownKey cooldown = cooldownKey(spy.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    spy, "Flee", environment.cooldowns().remaining(cooldown));
            return;
        }
        TeamId team = environment.teams().teamOf(spy.getUniqueId()).orElse(null);
        if (team == null) {
            spy.sendActionBar(Component.text("You are not on a team.", NamedTextColor.RED));
            return;
        }
        if (SpyRules.isNearEnemyNexus(
                spy.getLocation(), team, nexusSnapshots(), settings.fleeEnemyNexusRadius())) {
            spy.sendActionBar(Component.text(
                    "Flee cannot be used near an enemy Nexus.", NamedTextColor.RED));
            return;
        }

        clearOwner(spy.getUniqueId());
        SpyCloneSpawner.CloneHandle clone = cloneSpawner.spawn(spy);
        concealment.startFlee(spy);
        CloneSession session = new CloneSession(spy.getUniqueId(), clone);
        clones.put(spy.getUniqueId(), session);
        session.pulseTask = environment.scheduler().runRepeating(
                1L, settings.clonePulseTicks(), () -> tickClone(spy.getUniqueId()));
        session.expiryTask = environment.scheduler().runLater(
                settings.fleeDurationTicks(), () -> clearOwner(spy.getUniqueId()));
        environment.cooldowns().start(cooldown, settings.fleeCooldown());
        spy.sendActionBar(Component.text("Flee!", NamedTextColor.GRAY));
    }

    private List<NexusSnapshot> nexusSnapshots() {
        return Arrays.stream(TeamId.values())
                .map(environment.nexuses()::snapshot)
                .flatMap(Optional::stream)
                .toList();
    }

    private void tickClone(UUID ownerId) {
        CloneSession session = clones.get(ownerId);
        if (session == null || !session.clone.isValid()) {
            clearOwner(ownerId);
            return;
        }
        nearestEnemy(session).ifPresent(target -> {
            if (SpyRules.withinRadius(
                    session.clone.location(), target.getLocation(), settings.clonePunchRange())) {
                session.clone.punch(target);
                return;
            }
            session.clone.moveToward(
                    target, settings.cloneMovementPerTick() * settings.clonePulseTicks());
        });
    }

    private Optional<Player> nearestEnemy(CloneSession session) {
        return Bukkit.getOnlinePlayers().stream()
                .filter(Player.class::isInstance)
                .map(Player.class::cast)
                .filter(target -> target.isOnline()
                        && !target.isDead()
                        && target.getGameMode() != GameMode.SPECTATOR
                        && environment.teams().areEnemies(session.ownerId, target.getUniqueId())
                        && SpyRules.withinRadius(
                        session.clone.location(), target.getLocation(), settings.cloneTargetRange())
                        && hasClearPath(session.clone.location(), target))
                .min(Comparator.comparingDouble(target ->
                        session.clone.location().distanceSquared(target.getLocation())));
    }

    private static boolean hasClearPath(Location origin, Player target) {
        if (origin.getWorld() == null
                || !origin.getWorld().equals(target.getWorld())) {
            return false;
        }
        org.bukkit.util.Vector direction = target.getEyeLocation().toVector()
                .subtract(origin.toVector());
        double distance = direction.length();
        return distance <= 1.0E-6D
                || origin.getWorld().rayTraceBlocks(
                origin,
                direction.normalize(),
                distance,
                FluidCollisionMode.NEVER,
                false) == null;
    }

    private static void close(CloneSession session) {
        cancel(session.pulseTask);
        cancel(session.expiryTask);
        session.clone.remove();
    }

    private static void cancel(ScheduledTask task) {
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private static CooldownKey cooldownKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.SPY,
                COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        if (event.useItemInHand() == Event.Result.DENY
                || event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.SPY)
                || !environment.itemTagger().is(event.getItem(), itemId)) {
            return;
        }
        event.setUseItemInHand(Event.Result.DENY);
        activate(event.getPlayer());
    }

    private static final class CloneSession {
        private final UUID ownerId;
        private final SpyCloneSpawner.CloneHandle clone;
        private ScheduledTask pulseTask;
        private ScheduledTask expiryTask;

        private CloneSession(UUID ownerId, SpyCloneSpawner.CloneHandle clone) {
            this.ownerId = ownerId;
            this.clone = clone;
        }
    }
}
