package me.jadehypixel.annihilation.boss;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Encounter-local, overkill-clamped contribution ledger. */
public final class BossDamageTracker {
    private final Clock clock;
    private final Map<UUID, MutableContribution> contributions = new HashMap<>();
    private UUID encounterId;

    public BossDamageTracker() {
        this(Clock.systemUTC());
    }

    BossDamageTracker(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void begin(UUID encounterId) {
        this.encounterId = Objects.requireNonNull(encounterId, "encounterId");
        contributions.clear();
    }

    public double credit(
            UUID encounterId,
            UUID playerId,
            double finalDamage,
            double remainingHealth
    ) {
        if (!Objects.equals(this.encounterId, encounterId)
                || !Double.isFinite(finalDamage)
                || !Double.isFinite(remainingHealth)
                || finalDamage <= 0.0D
                || remainingHealth <= 0.0D) {
            return 0.0D;
        }
        double credited = Math.min(finalDamage, remainingHealth);
        Instant now = clock.instant();
        contributions.computeIfAbsent(
                Objects.requireNonNull(playerId, "playerId"),
                ignored -> new MutableContribution(now))
                .add(credited, now);
        return credited;
    }

    public Optional<UUID> winner() {
        return snapshots().entrySet().stream()
                .min(Map.Entry.comparingByValue(
                        Comparator.comparingDouble(Contribution::totalDamage).reversed()
                                .thenComparing(Contribution::lastContribution)
                                .thenComparing(entry -> entry.playerId().toString())))
                .map(Map.Entry::getKey);
    }

    public Map<UUID, Contribution> snapshots() {
        Map<UUID, Contribution> result = new HashMap<>();
        contributions.forEach((id, value) -> result.put(id, value.snapshot(id)));
        return Map.copyOf(result);
    }

    public void clear() {
        encounterId = null;
        contributions.clear();
    }

    public record Contribution(
            UUID playerId,
            double totalDamage,
            Instant firstContribution,
            Instant lastContribution,
            int hits
    ) {
    }

    private static final class MutableContribution {
        private double total;
        private final Instant first;
        private Instant last;
        private int hits;

        private MutableContribution(Instant first) {
            this.first = first;
            this.last = first;
        }

        private void add(double amount, Instant timestamp) {
            total += amount;
            last = timestamp;
            hits++;
        }

        private Contribution snapshot(UUID playerId) {
            return new Contribution(playerId, total, first, last, hits);
        }
    }
}
