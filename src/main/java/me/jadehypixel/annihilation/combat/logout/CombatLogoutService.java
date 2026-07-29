package me.jadehypixel.annihilation.combat.logout;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.rejoin.GameRejoinSession;
import me.jadehypixel.annihilation.game.rejoin.PlayerStateSnapshot;
import me.jadehypixel.annihilation.game.rejoin.RejoinOutcome;
import me.jadehypixel.annihilation.map.GameMapDefinition;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Server-thread owner of combat-logout reservations, bodies and exact-once
 * resolution.
 */
public final class CombatLogoutService
        implements Listener, AutoCloseable {
    public static final String DEBUG_PERMISSION =
            "annihilation.admin.debug";

    private final Plugin plugin;
    private final GameInstanceManager games;
    private final Function<EntityDamageEvent, Optional<UUID>>
            damageSource;
    private final BiConsumer<Kill, Location> killCallback;
    private final Clock clock;
    private final CombatLogoutBodyManager bodies;
    private final CombatLogoutDropEmitter drops;
    private final EnemyNexusLogoutPolicy nexusPolicy;
    private final Map<UUID, CombatLogoutSession> byPlayer =
            new HashMap<>();
    private final Map<UUID, CombatLogoutSession> byBody =
            new HashMap<>();
    private CombatLogoutSettings settings;
    private BukkitTask expiryTask;

    public CombatLogoutService(
            Plugin plugin,
            GameInstanceManager games,
            CombatLogoutSettings settings,
            Function<GameInstance, GameMapDefinition> maps,
            Function<EntityDamageEvent, Optional<UUID>> damageSource,
            Predicate<ItemStack> droppable,
            BiConsumer<Kill, Location> killCallback
    ) {
        this(
                plugin,
                games,
                settings,
                maps,
                damageSource,
                droppable,
                killCallback,
                Clock.systemUTC());
    }

    CombatLogoutService(
            Plugin plugin,
            GameInstanceManager games,
            CombatLogoutSettings settings,
            Function<GameInstance, GameMapDefinition> maps,
            Function<EntityDamageEvent, Optional<UUID>> damageSource,
            Predicate<ItemStack> droppable,
            BiConsumer<Kill, Location> killCallback,
            Clock clock
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.games = Objects.requireNonNull(games, "games");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.damageSource = Objects.requireNonNull(
                damageSource, "damageSource");
        this.killCallback = Objects.requireNonNull(
                killCallback, "killCallback");
        this.clock = Objects.requireNonNull(clock, "clock");
        bodies = new CombatLogoutBodyManager(plugin);
        drops = new CombatLogoutDropEmitter(droppable);
        nexusPolicy = new EnemyNexusLogoutPolicy(maps);
    }

    public void start() {
        if (expiryTask != null) {
            return;
        }
        expiryTask = Bukkit.getScheduler().runTaskTimer(
                plugin, this::tick, 10L, 10L);
        bodies.removeOrphansFromLoadedChunks();
    }

    public void replaceSettings(CombatLogoutSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /**
     * Saves exactly one leave reservation. A body is only created for a
     * combat-tagged player.
     */
    public synchronized boolean reserve(
            Player player,
            GameInstance game,
            TeamId team,
            ClassId classId,
            boolean combatTagged
    ) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(game, "game");
        Objects.requireNonNull(team, "team");
        Objects.requireNonNull(classId, "classId");
        if (game.rejoins().find(player.getUniqueId()).isPresent()) {
            return true;
        }

        PlayerStateSnapshot snapshot =
                PlayerStateSnapshot.capture(player);
        boolean restricted = nexusPolicy.restricted(
                game, team, player.getLocation(), settings);
        Instant now = clock.instant();

        if (!settings.enabled() || !combatTagged) {
            RejoinOutcome outcome = restricted
                    ? RejoinOutcome.RESPAWN_WITH_KIT
                    : RejoinOutcome.RESTORE_SNAPSHOT;
            PlayerStateSnapshot retained = restricted
                    ? snapshot.withoutEquipment() : snapshot;
            game.rejoins().save(new GameRejoinSession(
                    player.getUniqueId(),
                    game.id(),
                    team,
                    classId,
                    retained,
                    now,
                    outcome,
                    null,
                    restricted));
            return true;
        }

        UUID logoutId = UUID.randomUUID();
        GameRejoinSession rejoin = new GameRejoinSession(
                player.getUniqueId(),
                game.id(),
                team,
                classId,
                snapshot,
                now,
                RejoinOutcome.LOGGER_ACTIVE,
                logoutId,
                restricted);
        Zombie body;
        try {
            body = bodies.spawn(
                    player,
                    rejoin,
                    logoutId,
                    now,
                    settings.lifetime());
        } catch (RuntimeException failure) {
            plugin.getLogger().log(
                    java.util.logging.Level.SEVERE,
                    "Could not spawn combat logout body for "
                            + player.getUniqueId(),
                    failure);
            PlayerStateSnapshot retained = restricted
                    ? snapshot.withoutEquipment() : snapshot;
            game.rejoins().save(rejoin.withOutcome(
                    restricted
                            ? RejoinOutcome.RESPAWN_WITH_KIT
                            : RejoinOutcome.RESTORE_SNAPSHOT,
                    retained));
            return true;
        }

        CombatLogoutSession session = new CombatLogoutSession(
                logoutId,
                player.getName(),
                rejoin,
                body.getUniqueId(),
                now,
                now.plus(settings.lifetime()));
        game.rejoins().save(rejoin);
        byPlayer.put(player.getUniqueId(), session);
        byBody.put(body.getUniqueId(), session);
        return true;
    }

    public synchronized Optional<RejoinClaim> prepareRejoin(
            GameInstance game,
            GameRejoinSession available
    ) {
        Objects.requireNonNull(game, "game");
        Objects.requireNonNull(available, "available");
        if (available.outcome() != RejoinOutcome.LOGGER_ACTIVE) {
            CombatLogoutSession resolved = byPlayer.get(
                    available.playerId());
            return Optional.of(new RejoinClaim(
                    available,
                    available,
                    resolved == null ? null : resolved.id()));
        }
        CombatLogoutSession session = byPlayer.get(
                available.playerId());
        if (session == null
                || !session.id().equals(available.logoutSessionId())
                || !session.beginReclaim()) {
            return Optional.empty();
        }
        LivingEntity body = body(session).orElse(null);
        if (body == null || !body.isValid()) {
            session.cancelReclaim();
            return Optional.empty();
        }
        PlayerStateSnapshot current = available.playerState()
                .withLocationAndHealth(
                        PlayerStateSnapshot.SavedLocation.from(
                                body.getLocation()),
                        body.getHealth());
        return Optional.of(new RejoinClaim(
                available,
                available.withOutcome(
                        RejoinOutcome.RESTORE_SNAPSHOT, current),
                session.id()));
    }

    public synchronized void completeRejoin(RejoinClaim claim) {
        Objects.requireNonNull(claim, "claim");
        if (claim.logoutSessionId() == null) {
            return;
        }
        CombatLogoutSession session = byPlayer.get(
                claim.expected().playerId());
        if (session == null
                || !session.id().equals(claim.logoutSessionId())) {
            return;
        }
        removeBody(session);
        session.resolve();
        forget(session);
    }

    public synchronized void cancelRejoin(RejoinClaim claim) {
        if (claim == null || claim.logoutSessionId() == null) {
            return;
        }
        CombatLogoutSession session = byPlayer.get(
                claim.expected().playerId());
        if (session != null
                && session.id().equals(claim.logoutSessionId())) {
            session.cancelReclaim();
        }
    }

    public synchronized boolean hasUnresolved(UUID playerId) {
        CombatLogoutSession session = byPlayer.get(
                Objects.requireNonNull(playerId, "playerId"));
        return session != null
                && session.state() != CombatLogoutState.RESOLVED;
    }

    public synchronized Optional<UUID> unresolvedGame(UUID playerId) {
        CombatLogoutSession session = byPlayer.get(
                Objects.requireNonNull(playerId, "playerId"));
        return session == null
                || session.state() == CombatLogoutState.RESOLVED
                ? Optional.empty() : Optional.of(session.gameId());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBodyDamage(EntityDamageEvent event) {
        CombatLogoutSession session;
        synchronized (this) {
            session = byBody.get(event.getEntity().getUniqueId());
        }
        if (session == null && bodies.marked(event.getEntity())) {
            event.setCancelled(true);
            event.getEntity().remove();
            return;
        }
        if (session == null) {
            return;
        }

        UUID attackerId = damageSource.apply(event).orElse(null);
        Player attacker = attackerId == null
                ? null : Bukkit.getPlayer(attackerId);
        GameInstance game = games.find(session.gameId()).orElse(null);
        if (event.isCancelled()
                || attacker == null
                || game == null
                || game.lifecycle() != GameLifecycleState.RUNNING
                || !validEnemy(game, session, attacker)
                || environmental(event.getCause())) {
            event.setCancelled(true);
            return;
        }

        LivingEntity body = (LivingEntity) event.getEntity();
        if (event.getFinalDamage() + 1.0E-7D < body.getHealth()) {
            return;
        }
        synchronized (this) {
            if (!session.claimKill()) {
                event.setCancelled(true);
                return;
            }
        }
        event.setCancelled(true);
        Location deathLocation = body.getLocation().clone();
        resolveKilled(game, session, attacker, deathLocation);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBodyInteract(PlayerInteractEntityEvent event) {
        if (bodies.marked(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBodyPickup(EntityPickupItemEvent event) {
        if (bodies.marked(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBodyTarget(EntityTargetLivingEntityEvent event) {
        if (bodies.marked(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBodyPortal(EntityPortalEvent event) {
        if (bodies.marked(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUnexpectedBodyDeath(EntityDeathEvent event) {
        if (!bodies.marked(event.getEntity())) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        CombatLogoutSession session;
        synchronized (this) {
            session = byBody.get(event.getEntity().getUniqueId());
            if (session == null || !session.claimExpiry()) {
                return;
            }
        }
        GameInstance game = games.find(
                session.gameId()).orElse(null);
        if (game == null) {
            synchronized (this) {
                forget(session);
            }
        } else {
            resolveExpiry(game, session);
        }
    }

    @EventHandler
    public synchronized void onWorldUnload(WorldUnloadEvent event) {
        List.copyOf(byPlayer.values()).stream()
                .filter(session -> body(session)
                        .map(entity -> entity.getWorld().equals(
                                event.getWorld()))
                        .orElse(false))
                .forEach(session -> {
                    removeBody(session);
                    session.resolve();
                    forget(session);
                    games.find(session.gameId()).ifPresent(game ->
                            game.rejoins().remove(session.playerId()));
                });
    }

    @EventHandler
    public synchronized void onChunkLoad(ChunkLoadEvent event) {
        bodies.removeOrphans(event.getChunk());
    }

    public synchronized boolean handleAdmin(
            CommandSender sender,
            String[] args
    ) {
        if (!sender.hasPermission(DEBUG_PERMISSION)) {
            sender.sendMessage(Component.text(
                    "You do not have permission to inspect combat logouts.",
                    NamedTextColor.RED));
            return true;
        }
        if (args.length < 2
                || !"combatlogout".equalsIgnoreCase(args[1])) {
            return false;
        }
        if (args.length == 3
                && "list".equalsIgnoreCase(args[2])) {
            List<CombatLogoutSession> sessions =
                    new ArrayList<>(byPlayer.values());
            sessions.sort(Comparator.comparing(
                    CombatLogoutSession::playerName,
                    String.CASE_INSENSITIVE_ORDER));
            sender.sendMessage(Component.text(
                    "Combat logout sessions: " + sessions.size(),
                    NamedTextColor.GOLD));
            sessions.forEach(session ->
                    sender.sendMessage(diagnostic(session, false)));
            return true;
        }
        if (args.length == 4
                && "inspect".equalsIgnoreCase(args[2])) {
            CombatLogoutSession session = find(args[3]).orElse(null);
            sender.sendMessage(session == null
                    ? Component.text(
                    "No combat logout session matches " + args[3] + ".",
                    NamedTextColor.RED)
                    : diagnostic(session, true));
            return true;
        }
        if (args.length == 5
                && "remove".equalsIgnoreCase(args[2])
                && "confirm".equalsIgnoreCase(args[4])) {
            CombatLogoutSession session = find(args[3]).orElse(null);
            if (session == null) {
                sender.sendMessage(Component.text(
                        "No combat logout session matches " + args[3] + ".",
                        NamedTextColor.RED));
                return true;
            }
            GameInstance game = games.find(session.gameId()).orElse(null);
            removeBody(session);
            session.resolve();
            forget(session);
            if (game != null) {
                game.rejoins().remove(session.playerId());
            }
            sender.sendMessage(Component.text(
                    "Removed " + session.playerName()
                            + "'s logout body without drops.",
                    NamedTextColor.YELLOW));
            return true;
        }
        sender.sendMessage(Component.text(
                "Usage: /anni debug combatlogout "
                        + "<list|inspect <player>|remove <player> confirm>",
                NamedTextColor.YELLOW));
        return true;
    }

    public synchronized List<String> adminCompletions(String[] args) {
        if (args.length == 2) {
            return prefix(List.of("combatlogout"), args[1]);
        }
        if (args.length == 3
                && "combatlogout".equalsIgnoreCase(args[1])) {
            return prefix(
                    List.of("list", "inspect", "remove"), args[2]);
        }
        if (args.length == 4
                && "combatlogout".equalsIgnoreCase(args[1])
                && ("inspect".equalsIgnoreCase(args[2])
                || "remove".equalsIgnoreCase(args[2]))) {
            return prefix(byPlayer.values().stream()
                    .map(CombatLogoutSession::playerName)
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList(), args[3]);
        }
        if (args.length == 5
                && "combatlogout".equalsIgnoreCase(args[1])
                && "remove".equalsIgnoreCase(args[2])) {
            return prefix(List.of("confirm"), args[4]);
        }
        return List.of();
    }

    @Override
    public synchronized void close() {
        if (expiryTask != null) {
            expiryTask.cancel();
            expiryTask = null;
        }
        List.copyOf(byPlayer.values()).forEach(this::removeBody);
        byPlayer.clear();
        byBody.clear();
        bodies.close();
    }

    synchronized void tick() {
        Instant now = clock.instant();
        for (CombatLogoutSession session :
                List.copyOf(byPlayer.values())) {
            GameInstance game = games.find(session.gameId()).orElse(null);
            if (game == null
                    || game.lifecycle().terminal()
                    || game.lifecycle() == GameLifecycleState.ENDING) {
                removeBody(session);
                session.resolve();
                forget(session);
                continue;
            }
            if (session.state() == CombatLogoutState.ACTIVE
                    && !session.expiresAt().isAfter(now)
                    && session.claimExpiry()) {
                resolveExpiry(game, session);
            }
        }
    }

    private void resolveKilled(
            GameInstance game,
            CombatLogoutSession session,
            Player killer,
            Location location
    ) {
        GameRejoinSession current = game.rejoins()
                .find(session.playerId()).orElse(null);
        boolean committed = current != null
                && Objects.equals(
                current.logoutSessionId(), session.id())
                && game.rejoins().replace(
                current,
                current.withOutcome(
                        RejoinOutcome.RESPAWN_WITH_KIT,
                        current.playerState().withoutEquipment()));
        if (!committed) {
            removeBody(session);
            session.resolve();
            forget(session);
            return;
        }
        drops.emit(session.rejoin().playerState(), location);
        removeBody(session);
        location.getWorld().playSound(
                location, Sound.ENTITY_PLAYER_DEATH, 1.0F, 1.0F);
        location.getWorld().spawnParticle(
                Particle.CLOUD, location.clone().add(0.0D, 1.0D, 0.0D),
                18, 0.35D, 0.5D, 0.35D, 0.02D);
        killCallback.accept(
                new Kill(
                        game,
                        killer.getUniqueId(),
                        session.playerId(),
                        session.playerName()),
                location);
    }

    private synchronized void resolveExpiry(
            GameInstance game,
            CombatLogoutSession session
    ) {
        LivingEntity body = body(session).orElse(null);
        GameRejoinSession current = game.rejoins()
                .find(session.playerId()).orElse(null);
        if (current != null
                && Objects.equals(
                current.logoutSessionId(), session.id())) {
            RejoinOutcome outcome = session.restricted()
                    ? RejoinOutcome.RESPAWN_WITH_KIT
                    : RejoinOutcome.RESTORE_SNAPSHOT;
            PlayerStateSnapshot nextState = session.restricted()
                    ? current.playerState().withoutEquipment()
                    : body == null
                    ? current.playerState()
                    : current.playerState().withLocationAndHealth(
                            PlayerStateSnapshot.SavedLocation.from(
                                    body.getLocation()),
                            body.getHealth());
            game.rejoins().replace(
                    current, current.withOutcome(outcome, nextState));
        }
        removeBody(session);
        forget(session);
    }

    private boolean validEnemy(
            GameInstance game,
            CombatLogoutSession session,
            Player attacker
    ) {
        UUID attackerId = attacker.getUniqueId();
        return game.id().equals(games.findByPlayer(attackerId)
                .map(GameInstance::id).orElse(null))
                && game.participants().contains(attackerId)
                && !game.spectators().contains(attackerId)
                && game.rejoins().find(attackerId).isEmpty()
                && (attacker.getGameMode()
                == org.bukkit.GameMode.SURVIVAL
                || attacker.getGameMode()
                == org.bukkit.GameMode.ADVENTURE)
                && game.teams().teamOf(attackerId)
                .filter(team -> team != session.rejoin().team())
                .isPresent()
                && attacker.getWorld().getName().equals(game.worldId());
    }

    private synchronized void removeBody(
            CombatLogoutSession session
    ) {
        bodies.remove(session.bodyId());
        byBody.remove(session.bodyId());
    }

    private Optional<LivingEntity> body(
            CombatLogoutSession session
    ) {
        return bodies.find(session.bodyId());
    }

    private synchronized void forget(
            CombatLogoutSession session
    ) {
        byBody.remove(session.bodyId());
        byPlayer.remove(session.playerId(), session);
    }

    private Optional<CombatLogoutSession> find(String input) {
        String checked = Objects.requireNonNull(
                input, "input").trim();
        try {
            UUID id = UUID.fromString(checked);
            CombatLogoutSession byId = byPlayer.get(id);
            if (byId != null) {
                return Optional.of(byId);
            }
        } catch (IllegalArgumentException ignored) {
            // Continue with a case-insensitive player-name lookup.
        }
        return byPlayer.values().stream()
                .filter(session -> session.playerName()
                        .equalsIgnoreCase(checked))
                .findFirst();
    }

    private Component diagnostic(
            CombatLogoutSession session,
            boolean detailed
    ) {
        long remaining = Math.max(
                0L,
                Duration.between(
                        clock.instant(), session.expiresAt()).toSeconds());
        LivingEntity body = body(session).orElse(null);
        String location = body == null
                ? "body-missing"
                : body.getWorld().getName() + " "
                + body.getLocation().getBlockX() + ","
                + body.getLocation().getBlockY() + ","
                + body.getLocation().getBlockZ();
        String text = session.playerName()
                + " game=" + session.gameId()
                + " state=" + session.state()
                + " body=" + session.bodyId()
                + " remaining=" + remaining + "s"
                + " location=" + location
                + " restricted=" + session.restricted();
        if (detailed) {
            int stored = count(session.rejoin().playerState()
                    .storageContents())
                    + count(session.rejoin().playerState()
                    .armorContents())
                    + (empty(session.rejoin().playerState()
                    .offhand()) ? 0 : 1);
            text += " snapshot-items=" + stored
                    + " session=" + session.id()
                    + " team=" + session.rejoin().team();
        }
        return Component.text(text, NamedTextColor.GRAY);
    }

    private static boolean environmental(
            EntityDamageEvent.DamageCause cause
    ) {
        return switch (cause) {
            case FIRE, FIRE_TICK, LAVA, FALL, SUFFOCATION, DROWNING,
                    VOID, CONTACT,
                    CRAMMING, STARVATION, FREEZE, HOT_FLOOR,
                    FLY_INTO_WALL, WORLD_BORDER, KILL -> true;
            default -> false;
        };
    }

    private static boolean empty(ItemStack item) {
        return item == null
                || item.getType().isAir()
                || item.getAmount() <= 0;
    }

    private static int count(ItemStack[] items) {
        int count = 0;
        for (ItemStack item : items) {
            if (!empty(item)) {
                count++;
            }
        }
        return count;
    }

    private static List<String> prefix(
            List<String> values,
            String input
    ) {
        String prefix = input.toLowerCase(Locale.ROOT);
        return values.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT)
                        .startsWith(prefix))
                .toList();
    }

    public record RejoinClaim(
            GameRejoinSession expected,
            GameRejoinSession effective,
            UUID logoutSessionId
    ) {
        public RejoinClaim {
            Objects.requireNonNull(expected, "expected");
            Objects.requireNonNull(effective, "effective");
        }
    }

    public record Kill(
            GameInstance game,
            UUID killerId,
            UUID victimId,
            String victimName
    ) {
        public Kill {
            Objects.requireNonNull(game, "game");
            Objects.requireNonNull(killerId, "killerId");
            Objects.requireNonNull(victimId, "victimId");
            Objects.requireNonNull(victimName, "victimName");
        }
    }

}
