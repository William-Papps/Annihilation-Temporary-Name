package me.jadehypixel.annihilation.rank;

import me.jadehypixel.annihilation.rank.event.PlayerRankUpEvent;
import me.jadehypixel.annihilation.rank.event.PlayerRankXpChangeEvent;
import org.bukkit.event.Event;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.logging.Logger;

/** Thread-safe lifetime Rank XP ledger, deliberately independent from kit and Minecraft XP. */
public final class DefaultRankXpService implements RankXpService {
    private final RankService ranks;
    private final Consumer<Event> eventPublisher;
    private final Consumer<UUID> persistenceRequest;
    private final Logger logger;
    private final LongSupplier suspiciousAwardThreshold;
    private final Map<UUID, Long> rankXpByPlayer = new HashMap<>();
    private final Set<UUID> publishing = new HashSet<>();

    public DefaultRankXpService(
            RankService ranks,
            Consumer<Event> eventPublisher,
            Consumer<UUID> persistenceRequest,
            Logger logger,
            long suspiciousAwardThreshold
    ) {
        this(ranks, eventPublisher, persistenceRequest, logger, () -> suspiciousAwardThreshold);
    }

    public DefaultRankXpService(
            RankService ranks,
            Consumer<Event> eventPublisher,
            Consumer<UUID> persistenceRequest,
            Logger logger,
            LongSupplier suspiciousAwardThreshold
    ) {
        this.ranks = Objects.requireNonNull(ranks, "ranks");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher");
        this.persistenceRequest = Objects.requireNonNull(persistenceRequest, "persistenceRequest");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.suspiciousAwardThreshold = Objects.requireNonNull(
                suspiciousAwardThreshold, "suspiciousAwardThreshold");
        if (this.suspiciousAwardThreshold.getAsLong() < 1L) {
            throw new IllegalArgumentException("suspiciousAwardThreshold must be positive");
        }
    }

    @Override
    public synchronized long getRankXp(UUID playerId) {
        return rankXpByPlayer.getOrDefault(Objects.requireNonNull(playerId, "playerId"), 0L);
    }

    @Override
    public synchronized RankXpAwardResult setRankXp(
            UUID playerId, long amount, RankXpAwardReason reason) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        RankXpAwardReason checkedReason = Objects.requireNonNull(reason, "reason");
        if (amount < 0L) {
            throw new IllegalArgumentException("Rank XP cannot be negative");
        }
        if (!publishing.add(checkedPlayer)) {
            throw new IllegalStateException("Recursive Rank XP change rejected for " + checkedPlayer);
        }
        try {
            long previousXp = getRankXp(checkedPlayer);
            RankDefinition previousRank = ranks.getRankForXp(previousXp);
            RankDefinition newRank = ranks.getRankForXp(amount);
            long delta = Math.subtractExact(amount, previousXp);
            if (delta == 0L) {
                return result(previousXp, amount, 0L, 0L, previousRank, newRank, false, false);
            }

            PlayerRankXpChangeEvent changeEvent = new PlayerRankXpChangeEvent(
                    checkedPlayer, previousXp, amount, checkedReason);
            eventPublisher.accept(changeEvent);
            if (changeEvent.isCancelled()) {
                return result(previousXp, previousXp, delta, 0L,
                        previousRank, previousRank, false, true);
            }

            rankXpByPlayer.put(checkedPlayer, amount);
            persistenceRequest.accept(checkedPlayer);
            boolean rankUp = newRank.ordinal() > previousRank.ordinal();
            if (rankUp) {
                logger.info("Rank up player=" + checkedPlayer + " old=" + previousRank.name()
                        + " new=" + newRank.name() + " rankXp=" + amount);
                eventPublisher.accept(new PlayerRankUpEvent(
                        checkedPlayer, previousXp, amount, previousRank, newRank, checkedReason));
            }
            if (checkedReason.name().startsWith("ADMIN_")) {
                logger.info("Rank XP admin change player=" + checkedPlayer + " reason=" + checkedReason
                        + " old=" + previousXp + " new=" + amount);
            } else if (Math.abs(delta) >= suspiciousAwardThreshold.getAsLong()) {
                logger.warning("Large Rank XP change player=" + checkedPlayer + " reason=" + checkedReason
                        + " amount=" + delta + " old=" + previousXp + " new=" + amount);
            }
            return result(previousXp, amount, delta, delta, previousRank, newRank, rankUp, false);
        } finally {
            publishing.remove(checkedPlayer);
        }
    }

    @Override
    public synchronized RankXpAwardResult addRankXp(
            UUID playerId, long amount, RankXpAwardReason reason) {
        if (amount < 0L) {
            throw new IllegalArgumentException("Rank XP award cannot be negative");
        }
        long current = getRankXp(playerId);
        long available = Long.MAX_VALUE - current;
        long applied = Math.min(amount, available);
        RankXpAwardResult result = setRankXp(playerId, current + applied, reason);
        if (applied == amount) {
            return result;
        }
        return new RankXpAwardResult(
                result.previousRankXp(),
                result.newRankXp(),
                amount,
                result.amountActuallyAwarded(),
                result.previousRank(),
                result.newRank(),
                result.rankUp(),
                result.cappedByMatch(),
                result.cancelled());
    }

    @Override
    public RankDefinition getRankForXp(long rankXp) {
        return ranks.getRankForXp(rankXp);
    }

    @Override
    public java.util.Optional<RankDefinition> getNextRank(RankDefinition currentRank) {
        return ranks.getNextRank(currentRank);
    }

    @Override
    public synchronized void restoreRankXp(UUID playerId, long amount) {
        if (amount < 0L) {
            throw new IllegalArgumentException("Persisted Rank XP cannot be negative");
        }
        rankXpByPlayer.put(Objects.requireNonNull(playerId, "playerId"), amount);
    }

    @Override
    public synchronized Set<UUID> knownPlayerIds() {
        return Set.copyOf(rankXpByPlayer.keySet());
    }

    private static RankXpAwardResult result(
            long previousXp,
            long newXp,
            long requested,
            long actual,
            RankDefinition previousRank,
            RankDefinition newRank,
            boolean rankUp,
            boolean cancelled
    ) {
        return new RankXpAwardResult(
                previousXp, newXp, requested, actual, previousRank, newRank,
                rankUp, false, cancelled);
    }
}
