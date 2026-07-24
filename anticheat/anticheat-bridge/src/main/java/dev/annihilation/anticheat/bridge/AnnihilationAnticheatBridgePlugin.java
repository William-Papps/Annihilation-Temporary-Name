package dev.annihilation.anticheat.bridge;

import ac.grim.grimac.api.GrimAPIProvider;
import ac.grim.grimac.api.GrimAbstractAPI;
import dev.annihilation.anticheat.api.AnticheatIntegration;
import dev.annihilation.anticheat.common.alert.BoundedAlertOutbox;
import dev.annihilation.anticheat.common.evidence.BoundedEvidenceRepository;
import dev.annihilation.anticheat.common.integration.DefaultAnticheatIntegration;
import dev.annihilation.anticheat.common.integration.TrustedActionRegistry;
import java.util.Objects;
import java.util.logging.Level;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class AnnihilationAnticheatBridgePlugin extends JavaPlugin {
    private BridgeConfigurationService configurationService;
    private GrimFlagIngress ingress;
    private DefaultAnticheatIntegration integration;
    private BoundedAlertOutbox outbox;
    private BridgeEvidenceStorage storage;
    private BridgeDetectionService detection;
    private GrimFlagSubscriber subscriber;
    private ObservationSafetyListener safety;
    private BridgeAlertFeed feed;
    private BukkitTask tickTask;
    private GrimAbstractAPI grim;

    @Override
    public void onEnable() {
        try {
            enableBridge();
        } catch (RuntimeException exception) {
            getLogger().log(Level.SEVERE,
                    "The observation bridge failed closed; Grim will be disabled to prevent "
                            + "unreviewed punishment, setback, or packet modification.",
                    exception);
            disableGrim();
            closeResources();
            throw exception;
        }
    }

    private void enableBridge() {
        configurationService = new BridgeConfigurationService(this);
        BridgeConfiguration configuration = configurationService.initialize();
        grim = GrimAPIProvider.get();
        if (!grim.hasStarted()) {
            throw new IllegalStateException("GrimAPI has not completed startup");
        }
        ingress = new GrimFlagIngress(configuration.flagQueueCapacity());
        TrustedActionRegistry actions = new TrustedActionRegistry(
                System::nanoTime, () -> Math.max(0L, getServer().getCurrentTick()));
        integration = new DefaultAnticheatIntegration(actions);
        BoundedEvidenceRepository repository =
                new BoundedEvidenceRepository(configuration.evidence().perPlayerCapacity());
        outbox = new BoundedAlertOutbox(configuration.discord().queueCapacity());
        StaffAlertPublisher staffAlerts =
                new StaffAlertPublisher(getServer(), configurationService::current);
        String bridgeVersion = getPluginMeta().getVersion();
        storage = new BridgeEvidenceStorage(
                getDataFolder().toPath(),
                configuration.evidence().persistenceQueueCapacity(),
                configuration.evidence().retentionHours(),
                bridgeVersion,
                getLogger());
        detection = new BridgeDetectionService(
                getServer(),
                configurationService::current,
                integration,
                ingress,
                repository,
                outbox,
                staffAlerts,
                storage);

        // Subscribe before players receive any detector state. Every flag is cancelled in the
        // Grim async event itself; Bukkit enrichment happens later from the bounded queue.
        subscriber = new GrimFlagSubscriber(this, grim, ingress);
        safety = new ObservationSafetyListener(this, grim, integration);
        getServer().getPluginManager().registerEvents(safety, this);
        safety.protectOnlinePlayers();
        getServer().getServicesManager().register(
                AnticheatIntegration.class, integration, this, ServicePriority.Normal);

        PluginCommand command = Objects.requireNonNull(
                getCommand("ac"), "ac command is missing from plugin.yml");
        BridgeCommand handler = new BridgeCommand(
                configurationService::current,
                detection,
                ingress,
                storage,
                staffAlerts,
                outbox::size,
                outbox::dropped,
                grim::getGrimVersion,
                bridgeVersion,
                this::reloadBridge);
        command.setExecutor(handler);
        command.setTabCompleter(handler);
        tickTask = getServer().getScheduler().runTaskTimer(
                this, detection::tick, 1L, 1L);
        restartFeed();
        getLogger().info("Engine health: GrimAC " + grim.getGrimVersion()
                + " / GrimAPI started=true / allowlist=Simulation,Reach,FastBreak");
        getLogger().info("Integration health: Annihilation service registered; evidence directory="
                + getDataFolder().toPath().resolve("evidence"));
        getLogger().info("Discord delivery: "
                + (configuration.discord().enabled()
                ? "authenticated loopback feed enabled"
                : "disabled; local evidence and staff alerts remain enabled"));
        getLogger().warning(
                "Grim bridge is active in DETECTION-ONLY mode. Every Grim flag is cancelled; "
                        + "punishments, setbacks, and packet modification are disabled.");
    }

    private void reloadBridge() {
        if (!configurationService.reload()) {
            return;
        }
        detection.reloadPolicies();
        restartFeed();
    }

    private void restartFeed() {
        if (feed != null) {
            feed.close();
        }
        feed = new BridgeAlertFeed(
                configurationService::current,
                outbox,
                () -> new BridgeAlertFeed.HealthSnapshot(
                        ingress.snapshot().dropped(),
                        storage.snapshot().dropped()),
                getLogger());
        feed.start();
    }

    @Override
    public void onDisable() {
        closeResources();
    }

    private void closeResources() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        getServer().getServicesManager().unregisterAll(this);
        if (feed != null) {
            feed.close();
            feed = null;
        }
        if (subscriber != null) {
            subscriber.close();
            subscriber = null;
        }
        if (safety != null) {
            safety.close();
            safety = null;
        }
        if (storage != null) {
            storage.close();
            storage = null;
        }
    }

    private void disableGrim() {
        Plugin plugin = getServer().getPluginManager().getPlugin("GrimAC");
        if (plugin != null && plugin.isEnabled()) {
            getServer().getPluginManager().disablePlugin(plugin);
        }
    }
}
