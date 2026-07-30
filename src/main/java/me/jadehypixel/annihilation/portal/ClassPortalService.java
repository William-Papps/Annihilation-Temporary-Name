package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.logging.Logger;

/**
 * Resolves map-relative class portal regions inside the player's owning game.
 *
 * <p>Registrations are keyed by GameInstance UUID and retarget template
 * coordinates to that instance's disposable world. No template-world
 * {@link Location} is retained.</p>
 */
public final class ClassPortalService implements Listener {
    static final long REQUIRED_DWELL_TICKS = 20L;
    private static final long SELECTOR_OPEN_DELAY_TICKS = 2L;
    private static final long DEBOUNCE_MILLIS =
            Duration.ofSeconds(2).toMillis();
    private final Plugin plugin;
    private final Logger logger;
    private final Function<UUID, Optional<UUID>> gameResolver;
    private final Predicate<UUID> gameActive;
    private final BiFunction<UUID, UUID, Optional<TeamId>> teamResolver;
    private final BiFunction<UUID, TeamId, Location> teamSpawn;
    private final Consumer<Player> openSelector;
    private final Map<UUID, Registration> registrations = new HashMap<>();
    private final Map<UUID, Long> debounceUntil = new HashMap<>();
    private final Map<UUID, PendingSelection> pendingSelections =
            new HashMap<>();
    private final Map<UUID, PortalDwell> portalDwells = new HashMap<>();

    public ClassPortalService(
            Plugin plugin,
            Function<UUID, Optional<UUID>> gameResolver,
            Predicate<UUID> gameActive,
            BiFunction<UUID, UUID, Optional<TeamId>> teamResolver,
            BiFunction<UUID, TeamId, Location> teamSpawn,
            Consumer<Player> openSelector
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        logger = plugin.getLogger();
        this.gameResolver = Objects.requireNonNull(
                gameResolver, "gameResolver");
        this.gameActive = Objects.requireNonNull(gameActive, "gameActive");
        this.teamResolver = Objects.requireNonNull(
                teamResolver, "teamResolver");
        this.teamSpawn = Objects.requireNonNull(teamSpawn, "teamSpawn");
        this.openSelector = Objects.requireNonNull(
                openSelector, "openSelector");
    }

    public Validation register(
            UUID gameId,
            String runtimeWorldName,
            Map<TeamId, BlockBox> templatePortals
    ) {
        UUID checkedGame = Objects.requireNonNull(gameId, "gameId");
        String checkedWorld = requireWorld(runtimeWorldName);
        EnumMap<TeamId, BlockBox> resolved = new EnumMap<>(TeamId.class);
        Objects.requireNonNull(templatePortals, "templatePortals")
                .forEach((team, portal) -> resolved.put(
                        Objects.requireNonNull(team, "team"),
                        new BlockBox(
                                checkedWorld,
                                portal.minimumX(),
                                portal.maximumX(),
                                portal.minimumY(),
                                portal.maximumY(),
                                portal.minimumZ(),
                                portal.maximumZ())));
        Registration registration = new Registration(
                checkedWorld, Map.copyOf(resolved));
        cancelGameDwells(checkedGame);
        registrations.put(checkedGame, registration);
        Validation validation = validate(registration);
        if (!validation.worldLoaded()) {
            logger.severe("Class portal validation failed for game "
                    + checkedGame + ": runtime world '" + checkedWorld
                    + "' is not loaded.");
        }
        validation.missingTeams().forEach(team ->
                logger.severe("Class portal validation failed for game "
                        + checkedGame + " team " + team
                        + ": the configured region contains no Nether portal blocks."));
        return validation;
    }

    public void unregister(UUID gameId) {
        UUID checked = Objects.requireNonNull(gameId, "gameId");
        registrations.remove(checked);
        pendingSelections.entrySet().removeIf(entry ->
                entry.getValue().gameId().equals(checked));
        cancelGameDwells(checked);
    }

    private void cancelGameDwells(UUID gameId) {
        portalDwells.entrySet().removeIf(entry -> {
            if (!entry.getValue().gameId().equals(gameId)) {
                return false;
            }
            entry.getValue().cancel();
            return true;
        });
    }

    public boolean willHandlePortal(Location location) {
        Location checked = Objects.requireNonNull(location, "location");
        return registrations.entrySet().stream()
                .filter(entry -> gameActive.test(entry.getKey()))
                .map(Map.Entry::getValue)
                .anyMatch(registration ->
                        registration.portals().values().stream()
                                .anyMatch(portal -> portal.contains(checked)));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        if (event.getCause()
                != PlayerTeleportEvent.TeleportCause.NETHER_PORTAL) {
            return;
        }
        if (observePortal(event.getPlayer(), event.getFrom())) {
            event.setCancelled(true);
        }
    }

    /**
     * Paper may suppress vanilla Nether travel before emitting a portal
     * event when that dimension is disabled. Class portals are authored
     * interaction regions, so entering their portal blocks is authoritative.
     */
    @EventHandler(
            priority = EventPriority.MONITOR,
            ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        if (event.getTo().getBlock().getType()
                == Material.NETHER_PORTAL) {
            observePortal(event.getPlayer(), event.getTo());
            return;
        }
        cancelDwell(event.getPlayer().getUniqueId());
    }

    private boolean observePortal(Player player, Location location) {
        UUID gameId = gameResolver.apply(player.getUniqueId())
                .filter(gameActive)
                .orElse(null);
        Registration registration = gameId == null
                ? null : registrations.get(gameId);
        if (registration == null
                || !registration.worldName().equals(
                        location.getWorld().getName())) {
            return false;
        }
        Optional<TeamId> configuredOwner =
                registration.portals().entrySet().stream()
                        .filter(entry -> entry.getValue()
                                .contains(location))
                        .map(Map.Entry::getKey)
                        .findFirst();
        if (configuredOwner.isEmpty()) {
            return false;
        }
        Optional<TeamId> playerTeam = teamResolver.apply(
                gameId, player.getUniqueId());
        if (playerTeam.isEmpty()
                || playerTeam.orElseThrow()
                != configuredOwner.orElseThrow()) {
            cancelDwell(player.getUniqueId());
            player.sendActionBar(Component.text(
                    "Only that team can use this class portal.",
                    NamedTextColor.RED));
            return true;
        }
        if (awaitingSelection(player.getUniqueId())) {
            cancelDwell(player.getUniqueId());
            return true;
        }
        long now = System.currentTimeMillis();
        if (debounceUntil.getOrDefault(
                player.getUniqueId(), 0L) > now) {
            cancelDwell(player.getUniqueId());
            return true;
        }
        TeamId owner = configuredOwner.orElseThrow();
        BlockBox portal = registration.portals().get(owner);
        PortalDwell current = portalDwells.get(player.getUniqueId());
        if (current == null
                || !current.matches(gameId, owner, portal)) {
            beginDwell(player.getUniqueId(), gameId, owner, portal);
        }
        return true;
    }

    private void beginDwell(
            UUID playerId,
            UUID gameId,
            TeamId team,
            BlockBox portal
    ) {
        cancelDwell(playerId);
        PortalDwell dwell = new PortalDwell(gameId, team, portal);
        portalDwells.put(playerId, dwell);
        dwell.task(Bukkit.getScheduler().runTaskLater(
                plugin,
                () -> completeDwell(playerId, dwell),
                REQUIRED_DWELL_TICKS));
    }

    private void completeDwell(UUID playerId, PortalDwell expected) {
        if (portalDwells.get(playerId) != expected) {
            return;
        }
        portalDwells.remove(playerId);
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline()) {
            return;
        }
        Location current = player.getLocation();
        if (!expected.portal().contains(current)
                || current.getBlock().getType()
                != Material.NETHER_PORTAL
                || gameResolver.apply(playerId)
                .filter(expected.gameId()::equals).isEmpty()
                || !gameActive.test(expected.gameId())
                || teamResolver.apply(expected.gameId(), playerId)
                .filter(expected.team()::equals).isEmpty()) {
            return;
        }
        Location exit = teamSpawn.apply(
                expected.gameId(), expected.team());
        if (!player.teleport(
                exit, PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            return;
        }
        long now = System.currentTimeMillis();
        debounceUntil.put(playerId, now + DEBOUNCE_MILLIS);
        pendingSelections.put(
                playerId,
                new PendingSelection(expected.gameId(), now + 30_000L));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && awaitingSelection(playerId)) {
                openSelector.accept(player);
            }
        }, SELECTOR_OPEN_DELAY_TICKS);
    }

    private void cancelDwell(UUID playerId) {
        PortalDwell removed = portalDwells.remove(playerId);
        if (removed != null) {
            removed.cancel();
        }
    }

    public boolean awaitingSelection(UUID playerId) {
        UUID checkedPlayer = Objects.requireNonNull(
                playerId, "playerId");
        PendingSelection pending = pendingSelections.get(checkedPlayer);
        if (pending == null) {
            return false;
        }
        if (pending.untilEpochMillis() <= System.currentTimeMillis()
                || gameResolver.apply(checkedPlayer)
                .filter(pending.gameId()::equals).isEmpty()
                || !gameActive.test(pending.gameId())) {
            pendingSelections.remove(checkedPlayer);
            return false;
        }
        return true;
    }

    public Optional<UUID> pendingGame(UUID playerId) {
        return awaitingSelection(playerId)
                ? Optional.of(pendingSelections.get(playerId).gameId())
                : Optional.empty();
    }

    public boolean consumeSelection(UUID playerId) {
        return awaitingSelection(playerId)
                && pendingSelections.remove(playerId) != null;
    }

    public boolean cancelSelection(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        if (pendingSelections.remove(checked) == null) {
            return false;
        }
        debounceUntil.remove(checked);
        return true;
    }

    public void clearPlayer(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        cancelDwell(checked);
        debounceUntil.remove(checked);
        pendingSelections.remove(checked);
    }

    public void clear() {
        portalDwells.values().forEach(PortalDwell::cancel);
        portalDwells.clear();
        registrations.clear();
        debounceUntil.clear();
        pendingSelections.clear();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clearPlayer(event.getPlayer().getUniqueId());
    }

    private static String requireWorld(String worldName) {
        String checked = Objects.requireNonNull(
                worldName, "runtimeWorldName").trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(
                    "runtimeWorldName cannot be blank");
        }
        return checked;
    }

    private static Validation validate(Registration registration) {
        World world = Bukkit.getWorld(registration.worldName());
        if (world == null) {
            return new Validation(false, registration.portals().keySet());
        }
        java.util.Set<TeamId> missing =
                java.util.EnumSet.noneOf(TeamId.class);
        registration.portals().forEach((team, portal) -> {
            boolean found = false;
            for (int x = portal.minimumX();
                 x <= portal.maximumX() && !found; x++) {
                for (int y = portal.minimumY();
                     y <= portal.maximumY() && !found; y++) {
                    for (int z = portal.minimumZ();
                         z <= portal.maximumZ(); z++) {
                        if (world.getBlockAt(x, y, z).getType()
                                == Material.NETHER_PORTAL) {
                            found = true;
                            break;
                        }
                    }
                }
            }
            if (!found) {
                missing.add(team);
            }
        });
        return new Validation(true, missing);
    }

    public record Validation(
            boolean worldLoaded,
            java.util.Set<TeamId> missingTeams
    ) {
        public Validation {
            missingTeams = java.util.Set.copyOf(
                    Objects.requireNonNull(
                            missingTeams, "missingTeams"));
        }

        public boolean valid() {
            return worldLoaded && missingTeams.isEmpty();
        }
    }

    private record Registration(
            String worldName,
            Map<TeamId, BlockBox> portals
    ) {
    }

    private record PendingSelection(
            UUID gameId,
            long untilEpochMillis
    ) {
    }

    private static final class PortalDwell {
        private final UUID gameId;
        private final TeamId team;
        private final BlockBox portal;
        private BukkitTask task;

        private PortalDwell(
                UUID gameId,
                TeamId team,
                BlockBox portal
        ) {
            this.gameId = Objects.requireNonNull(gameId, "gameId");
            this.team = Objects.requireNonNull(team, "team");
            this.portal = Objects.requireNonNull(portal, "portal");
        }

        private boolean matches(
                UUID expectedGame,
                TeamId expectedTeam,
                BlockBox expectedPortal
        ) {
            return gameId.equals(expectedGame)
                    && team == expectedTeam
                    && portal.equals(expectedPortal);
        }

        private UUID gameId() {
            return gameId;
        }

        private TeamId team() {
            return team;
        }

        private BlockBox portal() {
            return portal;
        }

        private void task(BukkitTask task) {
            this.task = Objects.requireNonNull(task, "task");
        }

        private void cancel() {
            if (task != null) {
                task.cancel();
            }
        }
    }
}
