package me.jadehypixel.annihilation.classes.impl.mercenary;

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
import me.jadehypixel.annihilation.classes.item.EquipmentPosition;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.LoadoutEntry;
import me.jadehypixel.annihilation.classes.object.VanishProtection;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.classes.unlock.RankOrPurchase;
import me.jadehypixel.annihilation.combat.FinalDamageScaler;
import me.jadehypixel.annihilation.team.TeamId;
import me.jadehypixel.annihilation.targeting.PlayerTargetResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class MercenaryClass implements AnnihilationClass, VanishProtection {
    public static final ClassItemId MARK =
            ClassItemId.of(OfficialClassIds.MERCENARY, "mark");
    private static final String USER_COOLDOWN_ID = "mark";
    private static final String TARGET_LOCK_ID = "mark_target_lock";

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.MERCENARY,
            "Mercenary",
            "minecraft:skeleton_skull",
            "Mark an enemy for your team to focus down.",
            List.of(
                    "Mark a visible enemy in line of sight within 20 blocks.",
                    "The target glows and takes 1.3x final damage for 10 seconds.",
                    "After the Mark ends, that target cannot be marked for 10 seconds."),
            new RankOrPurchase(20_000, 15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/Mercenary"),
                    ClassSource.of(
                            "Official Optimistic Hydrogen 2.5.0 changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-optimistic-hydrogen-2-5-0.400321/"),
                    ClassSource.of(
                            "Official Gentle Iridium 2.12.0 changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-gentle-iridium-2-12-0.410923/"),
                    ClassSource.of(
                            "Community live-behavior reference (input and user cooldown)",
                            "https://w.atwiki.jp/anni-ja/pages/64.html"))
    );
    private final ClassLoadout loadout = createLoadout();
    private final PlayerTargetResolver targetResolver;
    private final MercenarySignal signal;
    private final Map<UUID, MarkSession> marks = new HashMap<>();
    private ClassEnvironment environment;
    private MercenarySettings settings;

    public MercenaryClass() {
        this(PlayerTargetResolver.lineOfSight(), MercenarySignal.creeperFirework());
    }

    MercenaryClass(PlayerTargetResolver targetResolver, MercenarySignal signal) {
        this.targetResolver = Objects.requireNonNull(targetResolver, "targetResolver");
        this.signal = Objects.requireNonNull(signal, "signal");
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
        return List.of(new MercenaryListener());
    }

    @Override
    public void onRoundEnd() {
        new ArrayList<>(marks.entrySet()).forEach(
                entry -> finishMark(entry.getKey(), entry.getValue(), false));
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.MERCENARY);
        }
    }

    @Override
    public boolean preventsVanish(UUID playerId) {
        return marks.containsKey(Objects.requireNonNull(playerId, "playerId"));
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Mercenary is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = MercenarySettings.from(
                    checked.configs().forClass(OfficialClassIds.MERCENARY));
        }
    }

    private void tryMark(Player mercenary) {
        CooldownKey userKey = userCooldownKey(mercenary.getUniqueId());
        if (!environment.cooldowns().isReady(userKey)) {
            environment.cooldownDisplay().show(
                    mercenary, "Mark", environment.cooldowns().remaining(userKey));
            return;
        }

        Optional<Player> found = targetResolver.findTarget(mercenary, settings.rangeBlocks());
        if (found.isEmpty() || !isEligibleTarget(mercenary, found.get())) {
            mercenary.sendActionBar(Component.text("No visible enemy in range.", NamedTextColor.YELLOW));
            return;
        }

        Player target = found.get();
        if (!hasClearCollisionPath(mercenary, target)) {
            mercenary.sendActionBar(Component.text(
                    "A solid block is obstructing your Mark.", NamedTextColor.YELLOW));
            return;
        }
        if (marks.containsKey(target.getUniqueId())) {
            mercenary.sendActionBar(Component.text("That enemy is already marked.", NamedTextColor.YELLOW));
            return;
        }
        CooldownKey targetKey = targetLockKey(target.getUniqueId());
        if (!environment.cooldowns().isReady(targetKey)) {
            environment.cooldownDisplay().show(
                    mercenary, "Target Mark immunity", environment.cooldowns().remaining(targetKey));
            return;
        }

        TeamId markingTeam = environment.teams().teamOf(mercenary.getUniqueId()).orElseThrow();
        environment.cooldowns().start(userKey, settings.userCooldown());
        environment.cooldowns().start(targetKey, settings.targetLockDuration());
        PotionEffect previousGlow = target.getPotionEffect(PotionEffectType.GLOWING);
        int markTicks = durationTicks(settings.markDuration());
        target.addPotionEffect(new PotionEffect(
                PotionEffectType.GLOWING,
                markTicks,
                0,
                false,
                false,
                true));
        signal.launch(target);

        MarkSession session = new MarkSession(markingTeam, previousGlow, markTicks);
        session.task = environment.scheduler().runLater(
                markTicks,
                () -> finishMark(target.getUniqueId(), session, true));
        marks.put(target.getUniqueId(), session);
        long markSeconds = displaySeconds(settings.markDuration());
        mercenary.sendActionBar(Component.text(
                target.getName() + " marked for " + markSeconds + " seconds.",
                NamedTextColor.RED));
        target.sendMessage(Component.text(
                "You have been marked for death for " + markSeconds + " seconds.",
                NamedTextColor.RED));
    }

    private boolean isEligibleTarget(Player mercenary, Player target) {
        return !target.equals(mercenary)
                && environment.teams().areEnemies(
                mercenary.getUniqueId(), target.getUniqueId())
                && !MercenaryRules.isFullyInvisible(
                target.isInvisible(),
                target.hasPotionEffect(PotionEffectType.INVISIBILITY),
                target.getInventory().getArmorContents());
    }

    private static boolean hasClearCollisionPath(Player caster, Player target) {
        org.bukkit.Location eye = caster.getEyeLocation();
        org.bukkit.util.Vector towardTarget = target.getEyeLocation().toVector()
                .subtract(eye.toVector());
        double targetDistance = towardTarget.length();
        if (targetDistance <= 1.0E-6D) {
            return true;
        }
        RayTraceResult collision = caster.getWorld().rayTraceBlocks(
                eye,
                towardTarget.normalize(),
                targetDistance,
                FluidCollisionMode.NEVER,
                false);
        return collision == null;
    }

    private void finishMark(UUID targetId, MarkSession session, boolean naturalEnd) {
        if (!marks.remove(targetId, session)) {
            return;
        }
        if (!naturalEnd && session.task != null && !session.task.isCancelled()) {
            session.task.cancel();
        }
        Player target = Bukkit.getPlayer(targetId);
        if (target != null) {
            target.removePotionEffect(PotionEffectType.GLOWING);
            restorePreviousGlow(target, session);
            if (naturalEnd && !settings.targetImmunity().isZero()) {
                target.sendMessage(Component.text(
                        "You are immune to Mark for "
                                + displaySeconds(settings.targetImmunity()) + " seconds.",
                        NamedTextColor.YELLOW));
            }
        }
    }

    private void clearTarget(Player target, boolean clearImmunity) {
        UUID targetId = target.getUniqueId();
        MarkSession session = marks.get(targetId);
        if (session != null) {
            finishMark(targetId, session, false);
        }
        if (clearImmunity) {
            environment.cooldowns().reset(targetLockKey(targetId));
        }
    }

    private void amplifyMarkedDamage(EntityDamageByEntityEvent event, Player target) {
        MarkSession session = marks.get(target.getUniqueId());
        if (session == null) {
            return;
        }
        Player attacker = attackingPlayer(event.getDamager());
        if (attacker == null
                || environment.teams().teamOf(attacker.getUniqueId())
                .filter(session.markingTeam::equals)
                .isEmpty()) {
            return;
        }
        FinalDamageScaler.multiply(event, settings.finalDamageMultiplier());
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

    private static CooldownKey userCooldownKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.MERCENARY,
                USER_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static CooldownKey targetLockKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.MERCENARY,
                TARGET_LOCK_ID,
                CooldownScope.TARGET,
                playerId.toString());
    }

    private static int durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        long ticks = Math.max(1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L);
        return Math.toIntExact(ticks);
    }

    private static long displaySeconds(Duration duration) {
        return Math.max(1L, Math.addExact(duration.toMillis(), 999L) / 1_000L);
    }

    private static void restorePreviousGlow(Player target, MarkSession session) {
        PotionEffect previous = session.previousGlow;
        if (previous == null) {
            return;
        }
        int remainingTicks = previous.getDuration() - session.markTicks;
        if (remainingTicks <= 0) {
            return;
        }
        target.addPotionEffect(new PotionEffect(
                previous.getType(),
                remainingTicks,
                previous.getAmplifier(),
                previous.isAmbient(),
                previous.hasParticles(),
                previous.hasIcon()));
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.MERCENARY);
        ClassItemDefinition chainHelmet = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.MERCENARY, "helmet"),
                "minecraft:chainmail_helmet",
                1,
                "Chainmail Helmet",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition mark = ClassItemDefinition.simple(
                MARK,
                "minecraft:skeleton_skull",
                1,
                "Mark",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(
                ClassLoadout.overlay(common, new ClassLoadout(
                        OfficialClassIds.MERCENARY,
                        List.of(new LoadoutEntry(
                                chainHelmet,
                                new EquipmentPosition(EquipmentPosition.EquipmentSlot.HEAD))))),
                new ClassLoadout(
                        OfficialClassIds.MERCENARY,
                        List.of(new LoadoutEntry(mark, new InventoryPosition(4)))));
    }

    private final class MercenaryListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || (event.getAction() != Action.RIGHT_CLICK_AIR
                    && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.MERCENARY)
                    || !environment.itemTagger().is(event.getItem(), MARK)) {
                return;
            }
            event.setUseItemInHand(Event.Result.DENY);
            tryMark(event.getPlayer());
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onPlayerDamage(EntityDamageByEntityEvent event) {
            if (event.getEntity() instanceof Player target) {
                amplifyMarkedDamage(event, target);
            }
        }

        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
        public void onSignalFireworkDamage(EntityDamageByEntityEvent event) {
            if (event.getDamager() instanceof Firework firework
                    && firework.getScoreboardTags().contains(MercenarySignal.SIGNAL_TAG)) {
                event.setCancelled(true);
            }
        }

        @EventHandler(priority = EventPriority.MONITOR)
        public void onPlayerDeath(PlayerDeathEvent event) {
            clearTarget(event.getPlayer(), true);
        }

        @EventHandler(priority = EventPriority.MONITOR)
        public void onPlayerQuit(PlayerQuitEvent event) {
            clearTarget(event.getPlayer(), false);
        }
    }

    private static final class MarkSession {
        private final TeamId markingTeam;
        private final PotionEffect previousGlow;
        private final int markTicks;
        private ScheduledTask task;

        private MarkSession(TeamId markingTeam, PotionEffect previousGlow, int markTicks) {
            this.markingTeam = markingTeam;
            this.previousGlow = previousGlow;
            this.markTicks = markTicks;
        }
    }
}
