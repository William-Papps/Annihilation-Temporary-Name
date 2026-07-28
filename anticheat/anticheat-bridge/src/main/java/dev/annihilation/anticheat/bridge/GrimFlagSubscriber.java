package dev.annihilation.anticheat.bridge;

import ac.grim.grimac.api.GrimAbstractAPI;
import ac.grim.grimac.api.event.EventBus;
import ac.grim.grimac.api.event.events.CommandExecuteEvent;
import ac.grim.grimac.api.event.events.FlagEvent;
import ac.grim.grimac.api.plugin.GrimPlugin;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.integration.DefaultAnticheatIntegration;
import java.time.Instant;
import java.util.function.Supplier;
import org.bukkit.plugin.java.JavaPlugin;

final class GrimFlagSubscriber implements AutoCloseable {
    private static final int FINAL_OBSERVER_PRIORITY = -1_000_000;
    private final EventBus eventBus;
    private final GrimPlugin owner;
    private final GrimFlagIngress ingress;
    private final Supplier<BridgeConfiguration> configuration;
    private final DefaultAnticheatIntegration integration;
    private final TrustedActionPolicy trustedActionPolicy = new TrustedActionPolicy();
    private final String engineVersion;

    GrimFlagSubscriber(
            JavaPlugin plugin,
            GrimAbstractAPI api,
            GrimFlagIngress ingress,
            Supplier<BridgeConfiguration> configuration,
            DefaultAnticheatIntegration integration) {
        this.eventBus = api.getEventBus();
        this.owner = api.getGrimPlugin(plugin);
        this.ingress = ingress;
        this.configuration = configuration;
        this.integration = integration;
        this.engineVersion = api.getGrimVersion();
        eventBus.subscribe(owner, FlagEvent.class, this::onFlag,
                FINAL_OBSERVER_PRIORITY, false, getClass());
        eventBus.subscribe(owner, CommandExecuteEvent.class,
                GrimFlagSubscriber::cancelCommand,
                FINAL_OBSERVER_PRIORITY, false, getClass());
    }

    private void onFlag(FlagEvent event) {
        var family = GrimCheckAllowlist.family(event.getCheck().getCheckName());
        if (family.isEmpty()) {
            event.setCancelled(true);
            ingress.recordFlag(true);
            ingress.recordIgnored();
            return;
        }
        DetectionFamily detectionFamily = family.orElseThrow();
        boolean trustedAction = trustedActionPolicy.evaluate(
                detectionFamily,
                integration.activeActions(new PlayerKey(
                        event.getUser().getUniqueId()))).suppressed();
        boolean configuredPrevention = !trustedAction
                && GrimPreventionPolicy.allowsNativeFlag(
                        detectionFamily, configuration.get().prevention());
        if (!configuredPrevention) {
            event.setCancelled(true);
        }
        boolean nativePrevention = !event.isCancelled();
        try {
            ingress.offer(new GrimFlagObservation(
                    event.getUser().getUniqueId(),
                    event.getUser().getName(),
                    event.getCheck().getCheckName(),
                    family.orElseThrow(),
                    event.getVerbose(),
                    Math.max(0.0D, event.getViolations() + 1.0D),
                    event.getUser().getTransactionPing(),
                    event.getCheck().isExperimental(),
                    nativePrevention,
                    engineVersion,
                    Instant.now()));
            ingress.recordFlag(!nativePrevention);
        } catch (IllegalArgumentException exception) {
            event.setCancelled(true);
            ingress.recordFlag(true);
            ingress.recordIgnored();
        }
    }

    static void cancelCommand(CommandExecuteEvent event) {
        // Native packet cancellation needs the Reach/FastBreak flag method to return true.
        // Commands are separate events, so cancel every punishment, webhook, proxy, log,
        // alert, kick, or ban while retaining the bridge's own evidence and summaries.
        event.setCancelled(true);
    }

    @Override
    public void close() {
        eventBus.unregisterAllListeners(owner);
    }
}
