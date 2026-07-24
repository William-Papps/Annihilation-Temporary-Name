package dev.annihilation.anticheat.paper;

import com.github.retrooper.packetevents.PacketEvents;
import dev.annihilation.anticheat.api.AnticheatIntegration;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.integration.DefaultAnticheatIntegration;
import dev.annihilation.anticheat.common.integration.TrustedActionRegistry;
import dev.annihilation.anticheat.common.alert.BoundedAlertOutbox;
import dev.annihilation.anticheat.common.evidence.BoundedEvidenceRepository;
import dev.annihilation.anticheat.common.metrics.ProcessingMetrics;
import dev.annihilation.anticheat.common.state.PlayerStateEngine;
import dev.annihilation.anticheat.common.uncertainty.TickHealthMonitor;
import dev.annihilation.anticheat.paper.config.AnticheatConfiguration;
import dev.annihilation.anticheat.paper.config.ConfigurationService;
import java.util.Objects;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class AnnihilationAnticheatPlugin extends JavaPlugin {
    private ConfigurationService configurationService;
    private PlayerStateEngine stateEngine;
    private TickHealthMonitor tickHealth;
    private ProcessingMetrics processingMetrics;
    private DefaultAnticheatIntegration integration;
    private PacketIngressListener packetListener;
    private BukkitTask tickTask;
    private LiveAnalysisService liveAnalysis;
    private ShadowStorageService storage;
    private AlertFeedServer eventFeed;
    private CombatHistoryService combatHistory;
    private PaperMiningObservationCache miningObservationCache;

    @Override
    public void onEnable() {
        configurationService = new ConfigurationService(this);
        AnticheatConfiguration configuration = configurationService.initialize();
        stateEngine = new PlayerStateEngine(configuration.mailboxCapacity());
        tickHealth = new TickHealthMonitor();
        processingMetrics = new ProcessingMetrics();
        integration = new DefaultAnticheatIntegration(new TrustedActionRegistry(System::nanoTime,
                () -> tickHealth.snapshot().tick()));
        PlayerConnectionRegistry connections = new PlayerConnectionRegistry();

        BoundedEvidenceRepository evidence = new BoundedEvidenceRepository(configuration.evidence().perPlayerCapacity());
        BoundedAlertOutbox outbox = new BoundedAlertOutbox(configuration.discord().queueCapacity());
        StaffAlertService staffAlerts = new StaffAlertService(getServer(), configurationService::current);
        storage = new ShadowStorageService(getDataFolder().toPath(), configuration.evidence().persistenceQueueCapacity(),
                configuration.evidence().retentionHours(), getLogger());
        CalibrationService calibration = new CalibrationService(storage);
        combatHistory = new CombatHistoryService();
        miningObservationCache = new PaperMiningObservationCache(integration);
        liveAnalysis = new LiveAnalysisService(configurationService::current, integration, evidence, outbox,
                staffAlerts, storage, calibration, combatHistory, miningObservationCache);
        eventFeed = new AlertFeedServer(configurationService::current, outbox, getLogger());
        eventFeed.start();

        PaperLifecycleListener lifecycle = new PaperLifecycleListener(this, stateEngine, tickHealth, connections,
                liveAnalysis::clear);
        getServer().getPluginManager().registerEvents(lifecycle, this);
        getServer().getPluginManager().registerEvents(miningObservationCache, this);
        for (Player player : getServer().getOnlinePlayers()) {
            stateEngine.open(new PlayerKey(player.getUniqueId()));
            connections.update(player.getUniqueId(), player.getEntityId(), PaperLifecycleListener.world(player));
        }

        packetListener = new PacketIngressListener(stateEngine, tickHealth, connections, processingMetrics);
        PacketEvents.getAPI().getEventManager().registerListener(packetListener);
        getServer().getServicesManager().register(AnticheatIntegration.class, integration, this,
                ServicePriority.Normal);

        PluginCommand command = Objects.requireNonNull(getCommand("ac"), "ac command is missing from plugin.yml");
        AnticheatCommand commandHandler = new AnticheatCommand(stateEngine, tickHealth, processingMetrics,
                configurationService, liveAnalysis, staffAlerts, this::restartEventFeed);
        command.setExecutor(commandHandler);
        command.setTabCompleter(commandHandler);
        tickTask = getServer().getScheduler().runTaskTimer(this, this::tick, 1L, 1L);
        getLogger().warning("Shadow detection is active. No kicks, bans, setbacks, or automatic punishments exist.");
    }

    @Override
    public void onDisable() {
        if (tickTask != null) {
            tickTask.cancel();
        }
        if (packetListener != null) {
            PacketEvents.getAPI().getEventManager().unregisterListener(packetListener);
        }
        getServer().getServicesManager().unregisterAll(this);
        if (eventFeed != null) eventFeed.close();
        if (storage != null) storage.close();
    }

    private void tick() {
        var health = tickHealth.sample(stateEngine.backlog());
        int maximum = configurationService.current().maximumDrainPerTick();
        for (Player player : getServer().getOnlinePlayers()) {
            PlayerKey key = new PlayerKey(player.getUniqueId());
            try {
                stateEngine.drain(key, maximum, health, transition -> liveAnalysis.accept(transition, player));
            } catch (IllegalStateException ignored) {
                // Join/quit can cross this tick boundary; the lifecycle listener owns session creation.
            }
        }
        long historyStart = System.nanoTime();
        combatHistory.capture(getServer().getOnlinePlayers(), stateEngine, health);
        liveAnalysis.recordCombatHistoryCost(System.nanoTime() - historyStart);
        liveAnalysis.tick();
    }

    private void restartEventFeed() {
        if (eventFeed != null) eventFeed.close();
        eventFeed = new AlertFeedServer(configurationService::current, liveAnalysis.outbox(), getLogger());
        eventFeed.start();
    }
}
