package me.jadehypixel.annihilation.boss;

import me.jadehypixel.annihilation.boss.item.BossBuffTokenService;
import me.jadehypixel.annihilation.boss.item.LegendaryDropService;
import me.jadehypixel.annihilation.portal.BossPortalService;
import me.jadehypixel.annihilation.portal.BossWorldAnchors;
import me.jadehypixel.annihilation.stash.ItemStashService;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.logging.Level;

/**
 * One match-scoped boss state machine. All entity, portal and reward mutations
 * execute on the server thread and are guarded by match/encounter IDs.
 */
public final class BossLifecycleService implements Listener {
    private static final int MAXIMUM_FORCED_ARENA_CHUNKS = 256;
    private final Plugin plugin;
    private BossSystemSettings settings;
    private BossSystemSettings pendingSettings;
    private final BossPortalService portals;
    private final ItemStashService stash;
    private final BossRewardService rewards;
    private final BooleanSupplier matchActive;
    private final Supplier<String> currentMatchId;
    private final IntSupplier phase;
    private final Function<UUID, Optional<TeamId>> teamResolver;
    private final Function<TeamId, Location> teamSpawn;
    private final Supplier<Location> fallbackReturn;
    private final Supplier<Collection<? extends Player>> eligibleParticipants;
    private final Function<EntityDamageEvent, Optional<UUID>> damageResolver;
    private final Runnable statusChanged;
    private final BossSelector selector = new BossSelector();
    private final BossDamageTracker damage = new BossDamageTracker();
    private final NamespacedKey bossMarker;
    private final NamespacedKey bossTypeKey;
    private final NamespacedKey matchKey;
    private final NamespacedKey encounterKey;
    private final BossFactory factory;
    private final BossArenaWorldService arenaWorlds;
    private final Set<UUID> resolvedEncounters = new HashSet<>();
    private final Set<Chunk> forcedChunks = new HashSet<>();
    private final Map<UUID, Long> portalCooldownUntil = new HashMap<>();
    private final Set<BukkitTask> delayedMatchTasks = new HashSet<>();
    private final BukkitTask tickTask;
    private BossLifecycleState state = BossLifecycleState.DISABLED;
    private BossWorldAnchors anchors;
    private BossWorldAnchors pendingAnchors;
    private String matchId;
    private UUID encounterId;
    private UUID bossId;
    private BossType type;
    private BossType previousType;
    private long cooldownEndsAt;
    private String configurationProblem = "Boss system has not started.";
    private BossBar bossBar;
    private boolean resolving;
    private String lastNotifiedStatus = "";

    public BossLifecycleService(
            Plugin plugin,
            BossSystemSettings settings,
            BossWorldAnchors anchors,
            BossPortalService portals,
            LegendaryDropService legendaryDrops,
            BossBuffTokenService buffTokens,
            ItemStashService stash,
            BooleanSupplier matchActive,
            Supplier<String> currentMatchId,
            IntSupplier phase,
            Function<UUID, Optional<TeamId>> teamResolver,
            Function<TeamId, Location> teamSpawn,
            Supplier<Location> fallbackReturn,
            Supplier<Collection<? extends Player>> eligibleParticipants,
            Function<EntityDamageEvent, Optional<UUID>> damageResolver,
            Runnable statusChanged
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.anchors = Objects.requireNonNull(anchors, "anchors");
        this.portals = Objects.requireNonNull(portals, "portals");
        this.stash = Objects.requireNonNull(stash, "stash");
        this.matchActive = Objects.requireNonNull(matchActive, "matchActive");
        this.currentMatchId = Objects.requireNonNull(currentMatchId, "currentMatchId");
        this.phase = Objects.requireNonNull(phase, "phase");
        this.teamResolver = Objects.requireNonNull(teamResolver, "teamResolver");
        this.teamSpawn = Objects.requireNonNull(teamSpawn, "teamSpawn");
        this.fallbackReturn = Objects.requireNonNull(fallbackReturn, "fallbackReturn");
        this.eligibleParticipants = Objects.requireNonNull(
                eligibleParticipants, "eligibleParticipants");
        this.damageResolver = Objects.requireNonNull(damageResolver, "damageResolver");
        this.statusChanged = Objects.requireNonNull(statusChanged, "statusChanged");
        bossMarker = new NamespacedKey(plugin, "boss_entity");
        bossTypeKey = new NamespacedKey(plugin, "boss_type");
        matchKey = new NamespacedKey(plugin, "boss_match_id");
        encounterKey = new NamespacedKey(plugin, "boss_encounter_id");
        factory = new BossFactory(bossMarker, bossTypeKey, matchKey, encounterKey);
        arenaWorlds = new BossArenaWorldService(plugin);
        rewards = new BossRewardService(
                plugin, settings, legendaryDrops, buffTokens, stash, teamResolver,
                this::eligibleParticipant);
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public BossRewardService rewards() {
        return rewards;
    }

    public void replaceConfiguration(
            BossSystemSettings settings,
            BossWorldAnchors anchors
    ) {
        BossSystemSettings checkedSettings = Objects.requireNonNull(settings, "settings");
        BossWorldAnchors checkedAnchors = Objects.requireNonNull(anchors, "anchors");
        if (state == BossLifecycleState.ACTIVE
                || state == BossLifecycleState.SPAWNING
                || state == BossLifecycleState.DEATH_RESOLUTION) {
            pendingSettings = checkedSettings;
            pendingAnchors = checkedAnchors;
            return;
        }
        this.settings = checkedSettings;
        this.anchors = checkedAnchors;
        rewards.replaceSettings(checkedSettings);
    }

    public void revalidate() {
        if (!matchActive.getAsBoolean()
                || state == BossLifecycleState.ACTIVE
                || state == BossLifecycleState.SPAWNING
                || state == BossLifecycleState.DEATH_RESOLUTION
                || state == BossLifecycleState.COOLDOWN) {
            return;
        }
        if (!settings.enabled()) {
            state = BossLifecycleState.DISABLED;
            configurationProblem = "Boss system is disabled in gameplay.yml.";
            return;
        }
        List<String> problems = validate(resolveBossWorld().orElse(null));
        if (!problems.isEmpty()) {
            state = BossLifecycleState.CONFIGURATION_BLOCKED;
            configurationProblem = String.join("; ", problems);
            return;
        }
        configurationProblem = "";
        state = BossLifecycleState.WAITING_FOR_PHASE_4;
        onPhase(phase.getAsInt());
    }

    public void startMatch(String matchId) {
        cleanup(false, BossLifecycleState.DISABLED);
        this.matchId = Objects.requireNonNull(matchId, "matchId");
        resolvedEncounters.clear();
        rewards.beginMatch(matchId);
        previousType = null;
        if (!settings.enabled()) {
            state = BossLifecycleState.DISABLED;
            configurationProblem = "Boss system is disabled in gameplay.yml.";
            return;
        }
        Optional<World> world = resolveBossWorld();
        List<String> problems = validate(world.orElse(null));
        if (!problems.isEmpty()) {
            state = BossLifecycleState.CONFIGURATION_BLOCKED;
            configurationProblem = String.join("; ", problems);
            plugin.getLogger().warning("Boss system blocked: " + configurationProblem);
            return;
        }
        configurationProblem = "";
        state = BossLifecycleState.WAITING_FOR_PHASE_4;
    }

    public void onPhase(int phaseNumber) {
        if (phaseNumber >= settings.activationPhase()
                && state == BossLifecycleState.WAITING_FOR_PHASE_4) {
            spawn(null);
        }
    }

    public boolean forceSpawn(BossType requested) {
        if (!matchActive.getAsBoolean() || state == BossLifecycleState.ACTIVE
                || state == BossLifecycleState.SPAWNING
                || state == BossLifecycleState.DEATH_RESOLUTION) {
            return false;
        }
        return spawn(Objects.requireNonNull(requested, "requested"));
    }

    /**
     * Development-only spawn path. It deliberately bypasses world/anchor/portal
     * validation but retains the match and one-active-encounter guarantees.
     */
    public boolean forceSpawnAt(BossType requested, Location location) {
        Objects.requireNonNull(requested, "requested");
        Location target = Objects.requireNonNull(location, "location").clone();
        if (target.getWorld() == null
                || !matchActive.getAsBoolean()
                || !Objects.equals(matchId, currentMatchId.get())
                || activeBoss().isPresent()
                || state == BossLifecycleState.SPAWNING
                || state == BossLifecycleState.ACTIVE
                || state == BossLifecycleState.DEATH_RESOLUTION) {
            return false;
        }
        BossDefinition definition = settings.definitions().get(requested);
        if (definition == null) {
            return false;
        }
        state = BossLifecycleState.SPAWNING;
        UUID nextEncounter = UUID.randomUUID();
        try {
            LivingEntity spawned = factory.spawn(
                    definition, target, matchId, nextEncounter);
            encounterId = nextEncounter;
            bossId = spawned.getUniqueId();
            type = requested;
            previousType = requested;
            resolving = false;
            damage.begin(nextEncounter);
            showBossBar(spawned);
            portals.close();
            configurationProblem = "";
            state = BossLifecycleState.ACTIVE;
            Bukkit.broadcast(Component.text(
                    requested.displayName() + " was spawned for development testing.",
                    NamedTextColor.LIGHT_PURPLE));
            return true;
        } catch (RuntimeException exception) {
            state = BossLifecycleState.CONFIGURATION_BLOCKED;
            configurationProblem = "Development boss spawn failed: "
                    + exception.getMessage();
            plugin.getLogger().log(Level.SEVERE, configurationProblem, exception);
            return false;
        }
    }

    public boolean kill() {
        LivingEntity boss = activeBoss().orElse(null);
        if (boss == null || state != BossLifecycleState.ACTIVE) {
            return false;
        }
        Location location = boss.getLocation().clone();
        resolveDeath(location);
        boss.remove();
        return true;
    }

    public void skipCooldown() {
        if (state == BossLifecycleState.COOLDOWN) {
            cooldownEndsAt = System.currentTimeMillis();
        }
    }

    public void reset() {
        cleanup(false, matchActive.getAsBoolean()
                ? BossLifecycleState.WAITING_FOR_PHASE_4
                : BossLifecycleState.MATCH_ENDED);
        resolvedEncounters.clear();
        if (matchActive.getAsBoolean() && matchId != null) {
            rewards.beginMatch(matchId);
        } else {
            rewards.endMatch();
        }
    }

    public void endMatch() {
        String ending = matchId;
        cleanup(false, BossLifecycleState.MATCH_ENDED);
        rewards.endMatch();
        if (ending != null) {
            stash.purgeMatch(ending);
        }
        matchId = null;
    }

    public void close() {
        endMatch();
        tickTask.cancel();
        state = BossLifecycleState.DISABLED;
    }

    public void enter(Player player) {
        if (!eligibleParticipant(player)
                || state != BossLifecycleState.ACTIVE
                || !Objects.equals(matchId, currentMatchId.get())) {
            player.sendActionBar(Component.text(
                    "The boss portal is unavailable.", NamedTextColor.RED));
            return;
        }
        long now = System.currentTimeMillis();
        if (portalCooldownUntil.getOrDefault(player.getUniqueId(), 0L) > now) {
            return;
        }
        World world = resolveBossWorld().orElse(null);
        if (world == null || anchors.playerSpawn().isEmpty()) {
            player.sendActionBar(Component.text(
                    "Boss arena configuration is unavailable.", NamedTextColor.RED));
            return;
        }
        portalCooldownUntil.put(player.getUniqueId(),
                now + settings.portalTeleportCooldown().toMillis());
        player.teleport(anchors.playerSpawn().orElseThrow().location(world));
    }

    public Status status() {
        LivingEntity boss = activeBoss().orElse(null);
        double health = boss == null ? 0.0D : boss.getHealth();
        return new Status(
                state,
                phase.getAsInt(),
                matchId,
                type,
                bossId,
                encounterId,
                health,
                Math.max(0L, (cooldownEndsAt - System.currentTimeMillis()) / 1000L),
                Math.max(0L, cooldownEndsAt),
                portals.active(),
                Bukkit.getWorld(settings.worldName()) != null,
                configurationProblem);
    }

    public boolean containsArena(Location location) {
        if (location.getWorld() == null
                || !location.getWorld().getName().equals(settings.worldName())
                || anchors.arenaMinimum().isEmpty()
                || anchors.arenaMaximum().isEmpty()) {
            return false;
        }
        BossWorldAnchors.Position a = anchors.arenaMinimum().orElseThrow();
        BossWorldAnchors.Position b = anchors.arenaMaximum().orElseThrow();
        return location.getX() >= Math.min(a.x(), b.x())
                && location.getX() <= Math.max(a.x(), b.x())
                && location.getY() >= Math.min(a.y(), b.y())
                && location.getY() <= Math.max(a.y(), b.y())
                && location.getZ() >= Math.min(a.z(), b.z())
                && location.getZ() <= Math.max(a.z(), b.z());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!isCurrentBoss(event.getEntity()) || state != BossLifecycleState.ACTIVE
                || resolving) {
            return;
        }
        Optional<UUID> source = damageResolver.apply(event);
        Player sourcePlayer = source.map(Bukkit::getPlayer).orElse(null);
        if (sourcePlayer == null || !eligibleParticipant(sourcePlayer)) {
            return;
        }
        LivingEntity boss = (LivingEntity) event.getEntity();
        damage.credit(encounterId, source.get(),
                event.getFinalDamage(), boss.getHealth());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void rejectStaleBossDamage(org.bukkit.event.entity.EntityDamageEvent event) {
        if (hasBossMarker(event.getEntity())
                && (state != BossLifecycleState.ACTIVE
                || !isCurrentBoss(event.getEntity()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(EntityDeathEvent event) {
        if (!hasBossMarker(event.getEntity())) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        if (isCurrentBoss(event.getEntity()) && state == BossLifecycleState.ACTIVE) {
            resolveDeath(event.getEntity().getLocation().clone());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBossBlockChange(EntityChangeBlockEvent event) {
        if (isCurrentBossEffect(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBossExplosion(EntityExplodeEvent event) {
        if (isCurrentBossEffect(event.getEntity())) {
            event.blockList().clear();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBossProjectile(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile.getShooter() instanceof Entity shooter)
                || !isCurrentBoss(shooter)) {
            return;
        }
        projectile.getPersistentDataContainer().set(
                bossMarker, PersistentDataType.BYTE, (byte) 1);
        projectile.getPersistentDataContainer().set(
                matchKey, PersistentDataType.STRING, matchId);
        projectile.getPersistentDataContainer().set(
                encounterKey, PersistentDataType.STRING, encounterId.toString());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBossPortal(EntityPortalEvent event) {
        if (isCurrentBoss(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBossTeleport(EntityTeleportEvent event) {
        if (!isCurrentBoss(event.getEntity())) {
            return;
        }
        Location destination = event.getTo();
        if (destination == null || !containsArena(destination)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        portalCooldownUntil.remove(event.getPlayer().getUniqueId());
    }

    private boolean spawn(BossType requested) {
        if (!matchActive.getAsBoolean()
                || !Objects.equals(matchId, currentMatchId.get())
                || activeBoss().isPresent()
                || state == BossLifecycleState.SPAWNING
                || state == BossLifecycleState.ACTIVE
                || state == BossLifecycleState.DEATH_RESOLUTION) {
            return false;
        }
        World world = resolveBossWorld().orElse(null);
        List<String> problems = validate(world);
        if (!problems.isEmpty()) {
            state = BossLifecycleState.CONFIGURATION_BLOCKED;
            configurationProblem = String.join("; ", problems);
            plugin.getLogger().warning("Boss spawn blocked: " + configurationProblem);
            return false;
        }
        BossType chosen = requested;
        if (chosen == null) {
            chosen = selector.select(
                    settings.enabledDefinitions(),
                    previousType,
                    settings.preventConsecutiveDuplicate(),
                    ThreadLocalRandom.current()).orElse(null);
        }
        BossDefinition definition = chosen == null ? null : settings.definitions().get(chosen);
        if (definition == null || !definition.enabled()) {
            state = BossLifecycleState.CONFIGURATION_BLOCKED;
            configurationProblem = "No enabled boss definitions are available.";
            return false;
        }

        state = BossLifecycleState.SPAWNING;
        UUID nextEncounter = UUID.randomUUID();
        LivingEntity spawned = null;
        try {
            spawned = factory.spawn(
                    definition,
                    anchors.bossSpawn().orElseThrow().location(world),
                    matchId,
                    nextEncounter);
            BossPortalService.OpenResult opened = portals.open(settings.enabledPortalIds());
            if (!opened.successful()) {
                spawned.remove();
                portals.close();
                state = BossLifecycleState.CONFIGURATION_BLOCKED;
                configurationProblem = "Enabled boss portals could not all be opened: "
                        + String.join(", ", opened.failures());
                return false;
            }
            encounterId = nextEncounter;
            bossId = spawned.getUniqueId();
            type = chosen;
            previousType = chosen;
            resolving = false;
            damage.begin(nextEncounter);
            forceArenaChunks(world);
            showBossBar(spawned);
            state = BossLifecycleState.ACTIVE;
            Bukkit.broadcast(Component.text(chosen.displayName() + " has awakened!",
                    NamedTextColor.LIGHT_PURPLE));
            Bukkit.broadcast(Component.text(
                    "A portal to the boss arena has opened!", NamedTextColor.GOLD));
            return true;
        } catch (RuntimeException exception) {
            if (spawned != null) {
                spawned.remove();
            }
            portals.close();
            state = BossLifecycleState.CONFIGURATION_BLOCKED;
            configurationProblem = "Boss spawn failed: " + exception.getMessage();
            plugin.getLogger().log(Level.SEVERE, configurationProblem, exception);
            return false;
        }
    }

    private void resolveDeath(Location deathLocation) {
        if (resolving || encounterId == null
                || !resolvedEncounters.add(encounterId)) {
            return;
        }
        resolving = true;
        state = BossLifecycleState.DEATH_RESOLUTION;
        UUID resolvedId = encounterId;
        BossType defeated = type;
        portals.close();
        hideBossBar();
        releaseChunks();
        rewards.resolve(
                defeated, resolvedId, deathLocation, damage.winner(),
                phase.getAsInt());
        Bukkit.broadcast(Component.text(
                defeated.displayName() + " has been defeated!",
                NamedTextColor.LIGHT_PURPLE));
        scheduleReturns();
        bossId = null;
        damage.clear();
        resolving = false;
        applyPendingConfiguration();
        state = BossLifecycleState.COOLDOWN;
        cooldownEndsAt = System.currentTimeMillis() + settings.cooldown().toMillis();
        Bukkit.broadcast(Component.text(
                "The next boss will appear in "
                        + Math.max(1L, settings.cooldown().toMinutes()) + " minutes.",
                NamedTextColor.GRAY));
    }

    private void scheduleReturns() {
        String returnWorldName = settings.worldName();
        long delayTicks = Math.max(1L, settings.returnDelay().toMillis() / 50L);
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            World world = Bukkit.getWorld(returnWorldName);
            if (world == null) {
                return;
            }
            for (Player player : new ArrayList<>(world.getPlayers())) {
                returnPlayer(player);
            }
        }, delayTicks);
        delayedMatchTasks.add(task);
    }

    private void tick() {
        tickLifecycle();
        String signature = state + "|" + bossId + "|" + encounterId + "|"
                + type + "|" + cooldownEndsAt;
        if (!signature.equals(lastNotifiedStatus)) {
            lastNotifiedStatus = signature;
            statusChanged.run();
        }
    }

    private void tickLifecycle() {
        if (state == BossLifecycleState.ACTIVE) {
            LivingEntity boss = activeBoss().orElse(null);
            if (boss == null) {
                plugin.getLogger().warning(
                        "Active boss entity disappeared; closing the encounter without rewards.");
                cleanupEncounter();
                state = BossLifecycleState.COOLDOWN;
                cooldownEndsAt = System.currentTimeMillis()
                        + settings.removalRecoveryDelay().toMillis();
                return;
            }
            keepInsideArena(boss);
            updateBossBar(boss);
        } else if (state == BossLifecycleState.COOLDOWN
                && System.currentTimeMillis() >= cooldownEndsAt
                && matchActive.getAsBoolean()
                && Objects.equals(matchId, currentMatchId.get())) {
            spawn(null);
        }
    }

    private void keepInsideArena(LivingEntity boss) {
        if (anchors.arenaMinimum().isEmpty() || anchors.arenaMaximum().isEmpty()) {
            return;
        }
        Location location = boss.getLocation();
        BossWorldAnchors.Position a = anchors.arenaMinimum().orElseThrow();
        BossWorldAnchors.Position b = anchors.arenaMaximum().orElseThrow();
        double minX = Math.min(a.x(), b.x());
        double maxX = Math.max(a.x(), b.x());
        double minY = Math.min(a.y(), b.y());
        double maxY = Math.max(a.y(), b.y());
        double minZ = Math.min(a.z(), b.z());
        double maxZ = Math.max(a.z(), b.z());
        if (location.getX() < minX || location.getX() > maxX
                || location.getY() < minY || location.getY() > maxY
                || location.getZ() < minZ || location.getZ() > maxZ) {
            anchors.bossSpawn().ifPresent(spawn ->
                    boss.teleport(spawn.location(location.getWorld())));
        }
    }

    private Optional<World> resolveBossWorld() {
        World loaded = Bukkit.getWorld(settings.worldName());
        if (loaded != null) {
            return Optional.of(loaded);
        }
        if (!arenaWorlds.exists(settings.worldName())
                && !settings.autoCreateTestWorld()) {
            return Optional.empty();
        }
        return settings.autoCreateTestWorld()
                ? Optional.of(arenaWorlds.createOrLoad(settings.worldName()))
                : arenaWorlds.loadIfPresent(settings.worldName());
    }

    private List<String> validate(World world) {
        List<String> problems = new ArrayList<>();
        if (world == null) {
            problems.add("boss world '" + settings.worldName() + "' is missing");
        }
        if (!anchors.complete()) {
            problems.add("boss spawn, player spawn, arena-pos1 and arena-pos2 are required");
        }
        if (!anchors.worldName().equals(settings.worldName())) {
            problems.add("map boss-world anchors target '" + anchors.worldName()
                    + "' but gameplay.yml targets '" + settings.worldName() + "'");
        }
        if (world != null && anchors.playerSpawn().isPresent()) {
            Location arrival = anchors.playerSpawn().orElseThrow().location(world);
            Material feet = arrival.getBlock().getType();
            Material head = arrival.clone().add(0.0D, 1.0D, 0.0D)
                    .getBlock().getType();
            boolean supported = arrival.clone().subtract(0.0D, 1.0D, 0.0D)
                    .getBlock().getType().isSolid();
            if (!arrival.getBlock().isPassable()
                    || !arrival.clone().add(0.0D, 1.0D, 0.0D).getBlock().isPassable()
                    || !supported
                    || feet == Material.END_PORTAL
                    || feet == Material.NETHER_PORTAL
                    || head == Material.END_PORTAL
                    || head == Material.NETHER_PORTAL) {
                problems.add("player arrival is obstructed or inside a portal");
            }
        }
        if (anchors.arenaMinimum().isPresent() && anchors.arenaMaximum().isPresent()) {
            BossWorldAnchors.Position a = anchors.arenaMinimum().orElseThrow();
            BossWorldAnchors.Position b = anchors.arenaMaximum().orElseThrow();
            long chunkWidth = Math.abs(
                    (((long) Math.floor(a.x())) >> 4)
                            - (((long) Math.floor(b.x())) >> 4)) + 1L;
            long chunkDepth = Math.abs(
                    (((long) Math.floor(a.z())) >> 4)
                            - (((long) Math.floor(b.z())) >> 4)) + 1L;
            if (chunkWidth * chunkDepth > MAXIMUM_FORCED_ARENA_CHUNKS) {
                problems.add("boss arena spans more than "
                        + MAXIMUM_FORCED_ARENA_CHUNKS + " chunks");
            }
        }
        if (settings.enabledDefinitions().isEmpty()) {
            problems.add("no boss types are enabled");
        }
        if (settings.enabledPortalIds().isEmpty()) {
            problems.add("no boss portal IDs are enabled");
        }
        return problems;
    }

    private void forceArenaChunks(World world) {
        releaseChunks();
        List<BossWorldAnchors.Position> points = List.of(
                anchors.arenaMinimum().orElseThrow(),
                anchors.arenaMaximum().orElseThrow());
        int minChunkX = Math.min(((int) Math.floor(points.get(0).x())) >> 4,
                ((int) Math.floor(points.get(1).x())) >> 4);
        int maxChunkX = Math.max(((int) Math.floor(points.get(0).x())) >> 4,
                ((int) Math.floor(points.get(1).x())) >> 4);
        int minChunkZ = Math.min(((int) Math.floor(points.get(0).z())) >> 4,
                ((int) Math.floor(points.get(1).z())) >> 4);
        int maxChunkZ = Math.max(((int) Math.floor(points.get(0).z())) >> 4,
                ((int) Math.floor(points.get(1).z())) >> 4);
        for (int x = minChunkX; x <= maxChunkX; x++) {
            for (int z = minChunkZ; z <= maxChunkZ; z++) {
                Chunk chunk = world.getChunkAt(x, z);
                chunk.setForceLoaded(true);
                forcedChunks.add(chunk);
            }
        }
    }

    private void releaseChunks() {
        forcedChunks.forEach(chunk -> chunk.setForceLoaded(false));
        forcedChunks.clear();
    }

    private void showBossBar(LivingEntity boss) {
        hideBossBar();
        bossBar = Bukkit.createBossBar(
                type.displayName(), BarColor.PURPLE, BarStyle.SOLID);
        reconcileBossBarViewers();
        updateBossBar(boss);
    }

    private void updateBossBar(LivingEntity boss) {
        if (bossBar == null) {
            return;
        }
        reconcileBossBarViewers();
        AttributeInstance max = boss.getAttribute(Attribute.MAX_HEALTH);
        double maximum = max == null ? boss.getHealth() : max.getValue();
        bossBar.setProgress(Math.max(0.0D,
                Math.min(1.0D, boss.getHealth() / Math.max(1.0D, maximum))));
    }

    private void hideBossBar() {
        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }
    }

    public void removeViewer(Player player) {
        if (bossBar != null) {
            bossBar.removePlayer(Objects.requireNonNull(player, "player"));
        }
    }

    public void reconcileBossBarViewers() {
        if (bossBar == null) {
            return;
        }
        Collection<? extends Player> eligible = Objects.requireNonNull(
                eligibleParticipants.get(),
                "eligibleParticipants returned null");
        Set<UUID> eligibleIds = eligible.stream()
                .filter(Objects::nonNull)
                .filter(Player::isOnline)
                .map(Player::getUniqueId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        List.copyOf(bossBar.getPlayers()).stream()
                .filter(player -> !eligibleIds.contains(
                        player.getUniqueId()))
                .forEach(bossBar::removePlayer);
        eligible.stream()
                .filter(Player::isOnline)
                .forEach(bossBar::addPlayer);
    }

    private boolean eligibleParticipant(Player player) {
        UUID playerId = Objects.requireNonNull(
                player, "player").getUniqueId();
        return eligibleParticipants.get().stream()
                .filter(Objects::nonNull)
                .anyMatch(candidate -> candidate.getUniqueId()
                        .equals(playerId));
    }

    private Optional<LivingEntity> activeBoss() {
        Entity entity = bossId == null ? null : Bukkit.getEntity(bossId);
        return entity instanceof LivingEntity living
                && !living.isDead()
                && isCurrentBoss(living)
                ? Optional.of(living) : Optional.empty();
    }

    private boolean isCurrentBoss(Entity entity) {
        return bossId != null
                && entity.getUniqueId().equals(bossId)
                && encounterId != null
                && Objects.equals(matchId, entity.getPersistentDataContainer()
                .get(matchKey, PersistentDataType.STRING))
                && encounterId.toString().equals(entity.getPersistentDataContainer()
                .get(encounterKey, PersistentDataType.STRING));
    }

    private boolean hasBossMarker(Entity entity) {
        return entity.getPersistentDataContainer()
                .has(bossMarker, PersistentDataType.BYTE);
    }

    private boolean isCurrentBossEffect(Entity entity) {
        return isCurrentBoss(entity)
                || hasBossMarker(entity)
                && Objects.equals(matchId, entity.getPersistentDataContainer()
                        .get(matchKey, PersistentDataType.STRING))
                && encounterId != null
                && encounterId.toString().equals(entity.getPersistentDataContainer()
                        .get(encounterKey, PersistentDataType.STRING));
    }

    private void cleanup(boolean rewards, BossLifecycleState target) {
        if (rewards && activeBoss().isPresent()) {
            resolveDeath(activeBoss().orElseThrow().getLocation());
        }
        String cleanupWorldName = settings.worldName();
        cleanupEncounter();
        World bossWorld = Bukkit.getWorld(cleanupWorldName);
        if (bossWorld != null) {
            new ArrayList<>(bossWorld.getPlayers()).forEach(this::returnPlayer);
        }
        delayedMatchTasks.forEach(BukkitTask::cancel);
        delayedMatchTasks.clear();
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (hasBossMarker(entity)) {
                    entity.remove();
                }
            }
        }
        state = target;
    }

    private void returnPlayer(Player player) {
        Location destination = teamResolver.apply(player.getUniqueId())
                .map(teamSpawn)
                .orElseGet(fallbackReturn);
        if (destination.getWorld() != null) {
            player.teleport(destination);
        }
    }

    private void cleanupEncounter() {
        activeBoss().ifPresent(Entity::remove);
        portals.close();
        hideBossBar();
        releaseChunks();
        damage.clear();
        bossId = null;
        encounterId = null;
        type = null;
        resolving = false;
        portalCooldownUntil.clear();
        applyPendingConfiguration();
    }

    private void applyPendingConfiguration() {
        if (pendingSettings != null && pendingAnchors != null) {
            settings = pendingSettings;
            anchors = pendingAnchors;
            rewards.replaceSettings(settings);
            pendingSettings = null;
            pendingAnchors = null;
        }
    }

    public record Status(
            BossLifecycleState state,
            int phase,
            String matchId,
            BossType type,
            UUID bossId,
            UUID encounterId,
            double health,
            long cooldownSeconds,
            long cooldownEndsAtEpochMillis,
            boolean portalActive,
            boolean worldLoaded,
            String configurationProblem
    ) {
    }
}
