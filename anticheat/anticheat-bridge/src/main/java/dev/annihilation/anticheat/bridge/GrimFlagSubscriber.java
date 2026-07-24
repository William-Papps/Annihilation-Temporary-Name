package dev.annihilation.anticheat.bridge;

import ac.grim.grimac.api.GrimAbstractAPI;
import ac.grim.grimac.api.event.EventBus;
import ac.grim.grimac.api.event.events.FlagEvent;
import ac.grim.grimac.api.plugin.GrimPlugin;
import java.time.Instant;
import org.bukkit.plugin.java.JavaPlugin;

final class GrimFlagSubscriber implements AutoCloseable {
    private static final int FINAL_OBSERVER_PRIORITY = -1_000_000;
    private final EventBus eventBus;
    private final GrimPlugin owner;
    private final GrimFlagIngress ingress;
    private final String engineVersion;

    GrimFlagSubscriber(JavaPlugin plugin, GrimAbstractAPI api, GrimFlagIngress ingress) {
        this.eventBus = api.getEventBus();
        this.owner = api.getGrimPlugin(plugin);
        this.ingress = ingress;
        this.engineVersion = api.getGrimVersion();
        eventBus.subscribe(owner, FlagEvent.class, this::onFlag,
                FINAL_OBSERVER_PRIORITY, false, getClass());
    }

    private void onFlag(FlagEvent event) {
        // Grim 2.3.73 checks this cancellation before incrementing its own VL or invoking
        // punishment handling. Cancel every family, including families we do not report.
        event.setCancelled(true);
        ingress.recordCancelled();
        var family = GrimCheckAllowlist.family(event.getCheck().getCheckName());
        if (family.isEmpty()) {
            ingress.recordIgnored();
            return;
        }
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
                    engineVersion,
                    Instant.now()));
        } catch (IllegalArgumentException exception) {
            ingress.recordIgnored();
        }
    }

    @Override
    public void close() {
        eventBus.unregisterAllListeners(owner);
    }
}
