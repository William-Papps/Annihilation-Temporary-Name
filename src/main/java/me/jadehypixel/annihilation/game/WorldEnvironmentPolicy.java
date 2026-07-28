package me.jadehypixel.annihilation.game;

import com.destroystokyo.paper.event.entity.PreCreatureSpawnEvent;
import com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.advancement.Advancement;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.plugin.Plugin;

import java.util.EnumSet;
import java.util.Iterator;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

/**
 * Owns server-wide dimension, advancement, fire, and automatic-spawn policy.
 *
 * <p>Authored class and boss entry portals are recognized before ordinary
 * Nether/End travel is rejected.</p>
 */
public final class WorldEnvironmentPolicy implements Listener {
    private static final Set<CreatureSpawnEvent.SpawnReason> AUTOMATIC_SPAWNS =
            Set.copyOf(EnumSet.of(
                    CreatureSpawnEvent.SpawnReason.NATURAL,
                    CreatureSpawnEvent.SpawnReason.JOCKEY,
                    CreatureSpawnEvent.SpawnReason.VILLAGE_DEFENSE,
                    CreatureSpawnEvent.SpawnReason.VILLAGE_INVASION,
                    CreatureSpawnEvent.SpawnReason.REINFORCEMENTS,
                    CreatureSpawnEvent.SpawnReason.NETHER_PORTAL,
                    CreatureSpawnEvent.SpawnReason.OCELOT_BABY,
                    CreatureSpawnEvent.SpawnReason.MOUNT,
                    CreatureSpawnEvent.SpawnReason.TRAP,
                    CreatureSpawnEvent.SpawnReason.RAID,
                    CreatureSpawnEvent.SpawnReason.PATROL));

    private final Plugin plugin;
    private final Supplier<Location> fallbackLocation;
    private final BiPredicate<PlayerTeleportEvent.TeleportCause, Location> authoredPortal;
    private WorldEnvironmentSettings settings;

    public WorldEnvironmentPolicy(
            Plugin plugin,
            WorldEnvironmentSettings settings,
            Supplier<Location> fallbackLocation,
            BiPredicate<PlayerTeleportEvent.TeleportCause, Location> authoredPortal
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.fallbackLocation = Objects.requireNonNull(
                fallbackLocation, "fallbackLocation");
        this.authoredPortal = Objects.requireNonNull(
                authoredPortal, "authoredPortal");
    }

    public void start() {
        for (World world : Bukkit.getWorlds()) {
            configure(world);
            scheduleDisabledDimensionUnload(world);
        }
        if (!settings.minecraftAdvancementsEnabled()) {
            Bukkit.getOnlinePlayers().forEach(this::clearMinecraftAdvancements);
        }
    }

    public void replaceSettings(WorldEnvironmentSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
        start();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        configure(event.getWorld());
        scheduleDisabledDimensionUnload(event.getWorld());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        PlayerTeleportEvent.TeleportCause cause = event.getCause();
        if (!portalDimensionDisabled(cause)
                || authoredPortal.test(cause, event.getFrom())) {
            return;
        }
        event.setCanCreatePortal(false);
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event instanceof PlayerPortalEvent || event.getTo() == null) {
            return;
        }
        if (dimensionDisabled(event.getTo().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent event) {
        if (event.getTo() != null && dimensionDisabled(event.getTo().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAdvancementCriterion(PlayerAdvancementCriterionGrantEvent event) {
        if (!settings.minecraftAdvancementsEnabled()
                && isMinecraftAdvancement(event.getAdvancement())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!settings.minecraftAdvancementsEnabled()) {
            clearMinecraftAdvancements(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPreCreatureSpawn(PreCreatureSpawnEvent event) {
        if (!settings.naturalCreatureSpawningEnabled()
                && automaticSpawn(event.getReason())) {
            event.setShouldAbortSpawn(true);
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!settings.naturalCreatureSpawningEnabled()
                && automaticSpawn(event.getSpawnReason())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFireSpread(BlockSpreadEvent event) {
        if (!settings.fireSpreadEnabled()
                && (event.getSource().getType() == Material.FIRE
                || event.getSource().getType() == Material.SOUL_FIRE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFireIgnite(BlockIgniteEvent event) {
        if (!settings.fireSpreadEnabled()
                && (event.getCause() == BlockIgniteEvent.IgniteCause.SPREAD
                || event.getCause() == BlockIgniteEvent.IgniteCause.LAVA)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        if (!settings.fireSpreadEnabled()) {
            event.setCancelled(true);
        }
    }

    public static boolean automaticSpawn(CreatureSpawnEvent.SpawnReason reason) {
        CreatureSpawnEvent.SpawnReason checked =
                Objects.requireNonNull(reason, "reason");
        return AUTOMATIC_SPAWNS.contains(checked)
                || checked.name().equals("CHUNK_GEN");
    }

    static boolean isMinecraftAdvancement(Advancement advancement) {
        return Objects.requireNonNull(advancement, "advancement")
                .key()
                .namespace()
                .equals("minecraft");
    }

    private void configure(World world) {
        boolean naturalSpawns = settings.naturalCreatureSpawningEnabled();
        world.setSpawnFlags(naturalSpawns, naturalSpawns);
        world.setGameRule(GameRules.SPAWN_MOBS, naturalSpawns);
        world.setGameRule(
                GameRules.SHOW_ADVANCEMENT_MESSAGES,
                settings.minecraftAdvancementsEnabled());
    }

    private boolean portalDimensionDisabled(
            PlayerTeleportEvent.TeleportCause cause
    ) {
        return cause == PlayerTeleportEvent.TeleportCause.NETHER_PORTAL
                && !settings.netherEnabled()
                || (cause == PlayerTeleportEvent.TeleportCause.END_PORTAL
                || cause == PlayerTeleportEvent.TeleportCause.END_GATEWAY)
                && !settings.endEnabled();
    }

    private boolean dimensionDisabled(World world) {
        if (world == null) {
            return false;
        }
        return world.getEnvironment() == World.Environment.NETHER
                && !settings.netherEnabled()
                || world.getEnvironment() == World.Environment.THE_END
                && !settings.endEnabled();
    }

    private void scheduleDisabledDimensionUnload(World world) {
        if (!dimensionDisabled(world)) {
            return;
        }
        UUID worldId = world.getUID();
        Bukkit.getScheduler().runTask(plugin, () -> {
            World loaded = Bukkit.getWorld(worldId);
            if (loaded == null || !dimensionDisabled(loaded)) {
                return;
            }
            Location fallback = Objects.requireNonNull(
                    fallbackLocation.get(), "fallbackLocation");
            for (Player player : loaded.getPlayers()) {
                player.teleport(fallback, PlayerTeleportEvent.TeleportCause.PLUGIN);
            }
            if (!Bukkit.unloadWorld(loaded, false)) {
                plugin.getLogger().warning(
                        "Could not unload disabled dimension world '"
                                + loaded.getName() + "'. Travel remains blocked.");
            }
        });
    }

    private void clearMinecraftAdvancements(Player player) {
        Iterator<Advancement> advancements = Bukkit.advancementIterator();
        while (advancements.hasNext()) {
            Advancement advancement = advancements.next();
            if (!isMinecraftAdvancement(advancement)) {
                continue;
            }
            AdvancementProgress progress =
                    player.getAdvancementProgress(advancement);
            for (String criterion : Set.copyOf(progress.getAwardedCriteria())) {
                progress.revokeCriteria(criterion);
            }
        }
    }
}
