package dev.annihilation.anticheat.common.alert;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.evidence.ShadowEvidence;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class AlertAggregator {
    private final AlertPolicy policy;
    private final Map<PlayerKey, Instant> playerAlerts = new HashMap<>();
    private final Map<Key, Pending> pending = new HashMap<>();

    public AlertAggregator(AlertPolicy policy) {
        this.policy = Objects.requireNonNull(policy, "policy");
    }

    public synchronized Optional<AlertEvent> accept(ShadowEvidence evidence, Instant now) {
        Objects.requireNonNull(evidence, "evidence");
        Objects.requireNonNull(now, "now");
        if (!evidence.severity().isAtLeast(policy.minimumSeverity())) {
            return Optional.empty();
        }
        Key key = new Key(evidence.finding().player(), evidence.finding().checkId());
        Pending current = pending.get(key);
        Instant playerLast = playerAlerts.get(evidence.finding().player());
        boolean duplicate = current != null && elapsed(current.lastSeen(), now).compareTo(policy.duplicateWindow()) < 0;
        boolean playerCooling = playerLast != null && elapsed(playerLast, now).compareTo(policy.playerCooldown()) < 0;
        boolean checkCooling = current != null && current.lastEmitted() != null
                && elapsed(current.lastEmitted(), now).compareTo(policy.checkCooldown()) < 0;
        if (duplicate || playerCooling || checkCooling) {
            long count = current == null ? 1L : current.suppressed() + 1L;
            Instant emitted = current == null ? null : current.lastEmitted();
            pending.put(key, new Pending(evidence, now, emitted, count));
            return Optional.empty();
        }
        long additional = current == null ? 0L : current.suppressed();
        pending.put(key, new Pending(evidence, now, now, 0L));
        playerAlerts.put(evidence.finding().player(), now);
        return Optional.of(new AlertEvent(evidence, additional, now));
    }

    public synchronized List<AlertEvent> flushDue(Instant now) {
        Objects.requireNonNull(now, "now");
        List<AlertEvent> ready = new ArrayList<>();
        for (Map.Entry<Key, Pending> entry : pending.entrySet()) {
            Pending value = entry.getValue();
            Instant playerLast = playerAlerts.get(entry.getKey().player());
            if (value.suppressed() == 0L
                    || elapsed(value.lastSeen(), now).compareTo(policy.duplicateWindow()) < 0
                    || playerLast != null && elapsed(playerLast, now).compareTo(policy.playerCooldown()) < 0
                    || value.lastEmitted() != null
                    && elapsed(value.lastEmitted(), now).compareTo(policy.checkCooldown()) < 0) {
                continue;
            }
            ready.add(new AlertEvent(value.latest(), value.suppressed(), now));
            entry.setValue(new Pending(value.latest(), value.lastSeen(), now, 0L));
            playerAlerts.put(entry.getKey().player(), now);
        }
        return List.copyOf(ready);
    }

    private static Duration elapsed(Instant from, Instant to) {
        return to.isBefore(from) ? Duration.ZERO : Duration.between(from, to);
    }

    private record Key(PlayerKey player, String check) {
    }

    private record Pending(ShadowEvidence latest, Instant lastSeen, Instant lastEmitted, long suppressed) {
    }
}
