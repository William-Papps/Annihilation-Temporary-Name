package me.jadehypixel.annihilation.classes.impl.transporter;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.object.BlockObjectIndex;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Owns portal pairs for the round, independently of each owner's current class and life. */
final class TransporterPortalAbility implements Listener {
    private static final String TRAVEL_ABILITY = "travel";

    private final ClassEnvironment environment;
    private final TransporterSettings settings;
    private final ClassItemId portalMaker;
    private final BlockObjectIndex<TransporterPortalPair> endpoints = new BlockObjectIndex<>();
    private final Map<UUID, TransporterPortalPair> pairsByOwner = new HashMap<>();
    private final Map<UUID, Integer> pendingExperience = new HashMap<>();

    TransporterPortalAbility(
            ClassEnvironment environment,
            TransporterSettings settings,
            ClassItemId portalMaker
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.portalMaker = Objects.requireNonNull(portalMaker, "portalMaker");
        environment.scheduler().runRepeating(
                settings.particlePeriodTicks(),
                settings.particlePeriodTicks(),
                this::validateAndRenderPortals);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getHand() != EquipmentSlot.HAND
                || event.getClickedBlock() == null) {
            return;
        }

        Player player = event.getPlayer();
        Block clicked = event.getClickedBlock();
        TransporterPortalPair clickedPair = pairAt(clicked).orElse(null);
        boolean holdingMaker = environment.itemTagger().is(event.getItem(), portalMaker);
        if (clickedPair != null) {
            event.setCancelled(true);
            TeamId playerTeam = environment.teams().teamOf(player.getUniqueId())
                    .orElse(null);
            if (playerTeam != null && !clickedPair.ownerTeam().equals(playerTeam)) {
                removePair(clickedPair, DestroyCause.ENEMY, true);
                player.sendActionBar(Component.text(
                        "Enemy portals destroyed.", NamedTextColor.AQUA));
                return;
            }
            if (holdingMaker && clickedPair.ownerId().equals(player.getUniqueId())) {
                removePair(clickedPair, DestroyCause.OWNER, true);
                player.sendActionBar(Component.text(
                        "Portals removed.", NamedTextColor.AQUA));
            } else if (holdingMaker) {
                player.sendActionBar(Component.text(
                        "That portal belongs to another Transporter.", NamedTextColor.RED));
            }
            return;
        }

        if (event.useInteractedBlock() == Event.Result.DENY
                || event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        if (!holdingMaker || !environment.activeClassGuard().isActive(
                player, OfficialClassIds.TRANSPORTER)) {
            return;
        }
        event.setCancelled(true);
        place(player, clicked);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        TransporterPortalPair pair = pairAt(event.getBlock()).orElse(null);
        if (pair == null) {
            return;
        }
        event.setCancelled(true);
        event.setDropItems(false);
        event.setExpToDrop(0);

        Player breaker = event.getPlayer();
        if (pair.ownerId().equals(breaker.getUniqueId())) {
            removePair(pair, DestroyCause.OWNER, true);
            breaker.sendActionBar(Component.text(
                    "Portals removed.", NamedTextColor.AQUA));
            return;
        }

        TeamId breakerTeam = environment.teams().teamOf(breaker.getUniqueId())
                .orElse(null);
        if (pair.ownerTeam().equals(breakerTeam)) {
            breaker.sendActionBar(Component.text(
                    "You cannot break a teammate's portal.", NamedTextColor.RED));
            return;
        }
        if (breakerTeam == null) {
            breaker.sendActionBar(Component.text(
                    "Join a team before breaking a portal.", NamedTextColor.RED));
            return;
        }

        removePair(pair, DestroyCause.ENEMY, true);
        breaker.sendActionBar(Component.text(
                "Enemy portals destroyed.", NamedTextColor.AQUA));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (TransporterPlacementRules.isAllowedClearance(
                event.getBlockPlaced().getType())) {
            return;
        }
        if (pairBelow(event.getBlockPlaced()).isEmpty()) {
            return;
        }
        event.setCancelled(true);
        event.getPlayer().sendActionBar(Component.text(
                "You cannot block a portal.", NamedTextColor.RED));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPhysics(BlockPhysicsEvent event) {
        if (pairAt(event.getBlock()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> pairAt(block).isPresent())
                || event.getBlocks().stream()
                        .map(block -> block.getRelative(event.getDirection()))
                        .anyMatch(block -> pairAt(block).isPresent()
                                || pairBelow(block).isPresent())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> pairAt(block).isPresent())
                || event.getBlocks().stream()
                        .map(block -> block.getRelative(event.getDirection()))
                        .anyMatch(block -> pairAt(block).isPresent()
                                || pairBelow(block).isPresent())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> pairAt(block).isPresent());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> pairAt(block).isPresent());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (pairAt(event.getBlock()).isPresent()
                || pairBelow(event.getBlock()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        if (pairAt(event.getBlock()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFluidFlow(BlockFromToEvent event) {
        if (pairBelow(event.getToBlock()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPlayerDeath(PlayerDeathEvent event) {
        onOwnerDeath(event.getPlayer().getUniqueId());
    }

    void onOwnerDeath(UUID ownerId) {
        TransporterPortalPair pair = pairsByOwner.get(
                Objects.requireNonNull(ownerId, "ownerId"));
        if (pair != null && !pair.complete()) {
            removePair(pair, DestroyCause.OWNER_DEATH, true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onToggleSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking()) {
            attemptTravel(event.getPlayer());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!event.getPlayer().isSneaking()) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getBlockX() == to.getBlockX()
                && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ()) {
            return;
        }
        attemptTravel(event.getPlayer());
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Integer experience = pendingExperience.remove(
                event.getPlayer().getUniqueId());
        if (experience != null && experience > 0) {
            event.getPlayer().giveExp(experience);
        }
    }

    private void place(Player player, Block block) {
        TeamId team = environment.teams().teamOf(player.getUniqueId()).orElse(null);
        if (team == null) {
            player.sendActionBar(Component.text(
                    "Join a team before placing a portal.", NamedTextColor.RED));
            return;
        }

        TransporterPlacementRules.Failure failure = TransporterPlacementRules.validate(
                player.getUniqueId(),
                block,
                environment.regions(),
                position -> endpoints.find(position).isPresent());
        if (failure != TransporterPlacementRules.Failure.NONE) {
            player.sendActionBar(Component.text(
                    placementFailureMessage(failure), NamedTextColor.RED));
            return;
        }

        UUID ownerId = player.getUniqueId();
        TransporterPortalPair pair = pairsByOwner.get(ownerId);
        if (pair != null && !pair.ownerTeam().equals(team)) {
            removePair(pair, DestroyCause.OWNER, true);
            pair = null;
        }

        TransporterPortalEndpoint endpoint = new TransporterPortalEndpoint(
                BlockPosition.from(block.getLocation()), block.getBlockData());
        block.setType(Material.NETHER_QUARTZ_ORE, false);
        if (pair == null) {
            pair = new TransporterPortalPair(
                    UUID.randomUUID(), ownerId, team, endpoint);
            pairsByOwner.put(ownerId, pair);
            endpoints.put(endpoint.position(), ownerId, pair);
            player.sendActionBar(Component.text(
                    "First portal placed. Set the second endpoint.", NamedTextColor.AQUA));
            return;
        }

        if (!pair.complete()) {
            pair.second(endpoint);
            endpoints.put(endpoint.position(), ownerId, pair);
            player.sendActionBar(Component.text(
                    "Portal connection established.", NamedTextColor.AQUA));
            return;
        }

        TransporterPortalEndpoint retired = pair.first();
        removeEndpoint(retired, true);
        pair.first(pair.second());
        pair.second(endpoint);
        endpoints.put(endpoint.position(), ownerId, pair);
        player.sendActionBar(Component.text(
                "Oldest endpoint replaced.", NamedTextColor.AQUA));
    }

    boolean attemptTravel(Player player) {
        EndpointMatch match = endpointAtPlayer(player).orElse(null);
        if (match == null || !match.pair().complete()) {
            return false;
        }
        TransporterPortalPair pair = match.pair();
        if (!environment.teams().teamOf(player.getUniqueId())
                .filter(pair.ownerTeam()::equals)
                .isPresent()) {
            return false;
        }
        TransporterPortalEndpoint destination = pair.other(match.endpoint());
        if (destination == null) {
            return false;
        }
        if (!isPortalBlock(match.endpoint()) || !isPortalBlock(destination)) {
            removePair(pair, DestroyCause.INVALIDATED, true);
            return false;
        }
        if (!hasClearance(match.endpoint()) || !hasClearance(destination)) {
            player.sendActionBar(Component.text(
                    "The portal is blocked.", NamedTextColor.RED));
            return false;
        }

        CooldownKey cooldownKey = cooldownKey(pair);
        if (!environment.cooldowns().tryStart(cooldownKey, settings.travelCooldown())) {
            Duration remaining = environment.cooldowns().remaining(cooldownKey);
            long tenths = Math.max(1L, (remaining.toMillis() + 99L) / 100L);
            player.sendActionBar(Component.text(
                    "Portal recharging: " + tenths / 10.0D + "s",
                    NamedTextColor.RED));
            return false;
        }

        World world = Bukkit.getWorld(destination.position().worldId());
        if (world == null) {
            environment.cooldowns().reset(cooldownKey);
            return false;
        }
        Location target = new Location(
                world,
                destination.position().x() + 0.5D,
                destination.position().y() + 1.0D,
                destination.position().z() + 0.5D,
                player.getLocation().getYaw(),
                player.getLocation().getPitch());
        if (!player.teleport(target, PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            environment.cooldowns().reset(cooldownKey);
            return false;
        }

        environment.freshSpawns().clear(player.getUniqueId());
        awardExperience(pair.ownerId(), settings.experiencePerUse());
        player.sendActionBar(Component.text(
                "Connection traversed.", NamedTextColor.AQUA));
        return true;
    }

    boolean namePortal(Player player, String[] arguments) {
        if (!environment.activeClassGuard().isActive(
                player, OfficialClassIds.TRANSPORTER)) {
            player.sendMessage(Component.text(
                    "You must be an active Transporter to name a portal.",
                    NamedTextColor.RED));
            return true;
        }
        if (arguments.length == 0) {
            player.sendMessage(Component.text(
                    "Use /portal <name> while standing on your portal.",
                    NamedTextColor.YELLOW));
            return true;
        }

        EndpointMatch match = endpointAtPlayer(player).orElse(null);
        if (match == null || !match.pair().ownerId().equals(player.getUniqueId())) {
            player.sendMessage(Component.text(
                    "Stand on one of your portals first.", NamedTextColor.RED));
            return true;
        }
        String name = String.join(" ", arguments).trim();
        if (name.isEmpty() || name.codePointCount(0, name.length())
                > settings.maximumPortalNameLength()) {
            player.sendMessage(Component.text(
                    "Portal names must be 1-"
                            + settings.maximumPortalNameLength() + " characters.",
                    NamedTextColor.RED));
            return true;
        }

        match.endpoint().name(name);
        refreshHologram(match.endpoint());
        player.sendMessage(Component.text(
                "Portal named " + name + ".", NamedTextColor.AQUA));
        return true;
    }

    boolean blocksSelfKill(Player player) {
        TransporterPortalPair pair = pairsByOwner.get(player.getUniqueId());
        return pair != null
                && !pair.complete()
                && environment.activeClassGuard().isActive(
                        player, OfficialClassIds.TRANSPORTER);
    }

    void onResourceRegeneration(Location location) {
        TransporterPortalPair pair = endpoints.find(BlockPosition.from(location))
                .map(object -> object.value())
                .orElse(null);
        if (pair != null) {
            removePair(pair, DestroyCause.RESOURCE_REGENERATION, true);
        }
    }

    void onRoundEnd() {
        for (TransporterPortalPair pair : new ArrayList<>(pairsByOwner.values())) {
            removePair(pair, DestroyCause.ROUND_END, true);
        }
        pendingExperience.clear();
        environment.cooldowns().clear(OfficialClassIds.TRANSPORTER);
    }

    int pairCount() {
        return pairsByOwner.size();
    }

    int endpointCount() {
        return endpoints.size();
    }

    boolean hasCompletePair(UUID ownerId) {
        TransporterPortalPair pair = pairsByOwner.get(ownerId);
        return pair != null && pair.complete();
    }

    boolean hasEndpointAtPlayer(Player player) {
        return endpointAtPlayer(player).isPresent();
    }

    boolean hasEndpointAt(Location location) {
        return endpoints.find(BlockPosition.from(
                Objects.requireNonNull(location, "location"))).isPresent();
    }

    Optional<String> portalNameAt(Location location) {
        return endpoints.find(BlockPosition.from(location))
                .map(object -> endpointAt(object.value(), BlockPosition.from(location)))
                .map(TransporterPortalEndpoint::name)
                .filter(Objects::nonNull);
    }

    private Optional<TransporterPortalPair> pairAt(Block block) {
        return endpoints.find(BlockPosition.from(block.getLocation()))
                .map(object -> object.value());
    }

    private Optional<TransporterPortalPair> pairBelow(Block block) {
        Block oneBelow = block.getRelative(BlockFace.DOWN);
        Optional<TransporterPortalPair> one = pairAt(oneBelow);
        if (one.isPresent()) {
            return one;
        }
        return pairAt(oneBelow.getRelative(BlockFace.DOWN));
    }

    private Optional<EndpointMatch> endpointAtPlayer(Player player) {
        Block feet = player.getLocation().getBlock();
        Optional<EndpointMatch> atFeet = endpointAt(feet);
        if (atFeet.isPresent()) {
            return atFeet;
        }
        return endpointAt(feet.getRelative(BlockFace.DOWN));
    }

    private Optional<EndpointMatch> endpointAt(Block block) {
        BlockPosition position = BlockPosition.from(block.getLocation());
        return endpoints.find(position).map(object -> new EndpointMatch(
                object.value(), endpointAt(object.value(), position)));
    }

    private static TransporterPortalEndpoint endpointAt(
            TransporterPortalPair pair,
            BlockPosition position
    ) {
        if (pair.first().position().equals(position)) {
            return pair.first();
        }
        if (pair.second() != null && pair.second().position().equals(position)) {
            return pair.second();
        }
        throw new IllegalStateException("Portal index and pair endpoints diverged");
    }

    private boolean hasClearance(TransporterPortalEndpoint endpoint) {
        World world = Bukkit.getWorld(endpoint.position().worldId());
        if (world == null) {
            return false;
        }
        Block portal = world.getBlockAt(
                endpoint.position().x(), endpoint.position().y(), endpoint.position().z());
        return TransporterPlacementRules.isAllowedClearance(
                portal.getRelative(BlockFace.UP).getType())
                && TransporterPlacementRules.isAllowedClearance(
                        portal.getRelative(BlockFace.UP, 2).getType());
    }

    private boolean isPortalBlock(TransporterPortalEndpoint endpoint) {
        World world = Bukkit.getWorld(endpoint.position().worldId());
        return world != null && world.getBlockAt(
                endpoint.position().x(), endpoint.position().y(), endpoint.position().z())
                .getType() == Material.NETHER_QUARTZ_ORE;
    }

    private void validateAndRenderPortals() {
        for (TransporterPortalPair pair : new ArrayList<>(pairsByOwner.values())) {
            if (!isPortalBlock(pair.first())
                    || pair.second() != null && !isPortalBlock(pair.second())) {
                removePair(pair, DestroyCause.INVALIDATED, true);
                continue;
            }
            if (!pair.complete()) {
                continue;
            }
            spawnSmoke(pair.first());
            spawnSmoke(pair.second());
        }
    }

    private void spawnSmoke(TransporterPortalEndpoint endpoint) {
        World world = Bukkit.getWorld(endpoint.position().worldId());
        if (world == null) {
            return;
        }
        try {
            world.spawnParticle(
                    Particle.WHITE_SMOKE,
                    endpoint.position().x() + 0.5D,
                    endpoint.position().y() + 1.2D,
                    endpoint.position().z() + 0.5D,
                    5,
                    0.25D,
                    0.15D,
                    0.25D,
                    0.01D);
        } catch (UnsupportedOperationException ignored) {
            // Some lightweight server test doubles do not implement particles.
        }
    }

    private void refreshHologram(TransporterPortalEndpoint endpoint) {
        removeHologram(endpoint);
        World world = Bukkit.getWorld(endpoint.position().worldId());
        if (world == null || endpoint.name() == null) {
            return;
        }
        Location location = new Location(
                world,
                endpoint.position().x() + 0.5D,
                endpoint.position().y() + 1.75D,
                endpoint.position().z() + 0.5D);
        TextDisplay display = null;
        try {
            display = world.spawn(location, TextDisplay.class);
            display.text(Component.text(endpoint.name(), NamedTextColor.AQUA));
            display.setBillboard(Display.Billboard.CENTER);
            display.setPersistent(false);
            display.setSeeThrough(true);
            display.setShadowed(true);
            endpoint.hologramId(display.getUniqueId());
        } catch (RuntimeException renderingFailure) {
            if (display != null) {
                display.remove();
            }
            // Naming remains authoritative even if an optional display cannot be rendered.
            environment.plugin().getLogger().fine(
                    "Portal hologram could not be rendered: "
                            + renderingFailure.getMessage());
        }
    }

    private void removePair(
            TransporterPortalPair pair,
            DestroyCause cause,
            boolean restoreBlocks
    ) {
        if (!pairsByOwner.remove(pair.ownerId(), pair)) {
            return;
        }
        removeEndpoint(pair.first(), restoreBlocks);
        if (pair.second() != null) {
            removeEndpoint(pair.second(), restoreBlocks);
        }
        environment.cooldowns().reset(cooldownKey(pair));
        if (cause.alertOwner()) {
            alertOwner(pair.ownerId(), cause.message());
        }
    }

    private void removeEndpoint(
            TransporterPortalEndpoint endpoint,
            boolean restoreBlock
    ) {
        endpoints.remove(endpoint.position());
        removeHologram(endpoint);
        World world = Bukkit.getWorld(endpoint.position().worldId());
        if (restoreBlock && world != null) {
            Block block = world.getBlockAt(
                    endpoint.position().x(), endpoint.position().y(), endpoint.position().z());
            if (block.getType() == Material.NETHER_QUARTZ_ORE) {
                block.setBlockData(endpoint.originalData(), false);
            }
        }
    }

    private static void removeHologram(TransporterPortalEndpoint endpoint) {
        if (endpoint.hologramId() == null) {
            return;
        }
        Entity entity = Bukkit.getEntity(endpoint.hologramId());
        if (entity != null) {
            entity.remove();
        }
        endpoint.hologramId(null);
    }

    private void alertOwner(UUID ownerId, String message) {
        Player owner = Bukkit.getPlayer(ownerId);
        if (owner == null || !owner.isOnline()) {
            return;
        }
        owner.sendMessage(Component.text(message, NamedTextColor.RED));
        owner.playSound(
                owner.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.0F, 0.8F);
    }

    private void awardExperience(UUID ownerId, int amount) {
        if (amount <= 0) {
            return;
        }
        Player owner = Bukkit.getPlayer(ownerId);
        if (owner != null && owner.isOnline()) {
            owner.giveExp(amount);
            return;
        }
        pendingExperience.merge(ownerId, amount, Integer::sum);
    }

    private static String placementFailureMessage(
            TransporterPlacementRules.Failure failure
    ) {
        return switch (failure) {
            case OUTSIDE_MAP -> "You cannot place a portal outside the map.";
            case PROTECTED -> "You cannot place a portal in a protected area.";
            case OCCUPIED -> "A portal already occupies that block.";
            case SOUL_SAND -> "Portals cannot replace Soul Sand.";
            case UNSUITABLE_SURFACE -> "Portals cannot replace fences or walls.";
            case ITEM_STORAGE -> "Portals cannot replace item storage.";
            case UNDERWATER -> "Portals cannot be placed underwater.";
            case BLOCKED_ABOVE -> "A portal needs two clear blocks above it.";
            case NONE -> throw new IllegalArgumentException("No placement failure");
        };
    }

    private static CooldownKey cooldownKey(TransporterPortalPair pair) {
        return new CooldownKey(
                OfficialClassIds.TRANSPORTER,
                TRAVEL_ABILITY,
                CooldownScope.PORTAL_PAIR,
                pair.id().toString());
    }

    private record EndpointMatch(
            TransporterPortalPair pair,
            TransporterPortalEndpoint endpoint
    ) {
    }

    private enum DestroyCause {
        OWNER(false, ""),
        OWNER_DEATH(false, ""),
        ROUND_END(false, ""),
        ENEMY(true, "An enemy destroyed your portal connection."),
        RESOURCE_REGENERATION(true, "A regenerating resource destroyed your portal connection."),
        INVALIDATED(true, "Your portal connection was destroyed.");

        private final boolean alertOwner;
        private final String message;

        DestroyCause(boolean alertOwner, String message) {
            this.alertOwner = alertOwner;
            this.message = message;
        }

        boolean alertOwner() {
            return alertOwner;
        }

        String message() {
            return message;
        }
    }
}
