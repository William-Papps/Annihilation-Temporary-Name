package dev.annihilation.anticheat.common.state;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.observation.PacketObservation;
import dev.annihilation.anticheat.common.uncertainty.TickHealthSnapshot;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public final class PlayerStateEngine {
    private final int mailboxCapacity;
    private final Map<PlayerKey, Session> sessions = new ConcurrentHashMap<>();

    public PlayerStateEngine(int mailboxCapacity) {
        if (mailboxCapacity < 8 || mailboxCapacity > 65_536) {
            throw new IllegalArgumentException("mailboxCapacity must be in [8, 65536]");
        }
        this.mailboxCapacity = mailboxCapacity;
    }

    public long open(PlayerKey player) {
        Session session = sessions.compute(Objects.requireNonNull(player, "player"), (key, existing) -> {
            long epoch = existing == null ? 0L : existing.epoch.incrementAndGet();
            return new Session(epoch, mailboxCapacity, key);
        });
        return session.epoch.get();
    }

    public long epoch(PlayerKey player) {
        return requireSession(player).epoch.get();
    }

    public long nextSequence(PlayerKey player) {
        return requireSession(player).sequence.getAndIncrement();
    }

    public boolean ingest(PacketObservation observation) {
        Session session = sessions.get(Objects.requireNonNull(observation, "observation").player());
        return session != null && session.epoch.get() == observation.epoch() && session.mailbox.offer(observation);
    }

    public int drain(PlayerKey player, int maximum) {
        return drain(player, maximum, TickHealthSnapshot.healthy(0L), ignored -> { });
    }

    public int drain(PlayerKey player, int maximum, TickHealthSnapshot tickHealth,
                     Consumer<StateTransition> transitions) {
        Session session = requireSession(player);
        Objects.requireNonNull(tickHealth, "tickHealth");
        Objects.requireNonNull(transitions, "transitions");
        int accepted = 0;
        for (PacketObservation observation : session.mailbox.drain(maximum)) {
            PlayerStateSnapshot before = session.state.snapshot(tickHealth);
            if (session.state.accept(observation)) {
                accepted++;
                transitions.accept(new StateTransition(observation, before, session.state.snapshot(tickHealth)));
            }
        }
        return accepted;
    }

    public Optional<PlayerStateSnapshot> snapshot(PlayerKey player, TickHealthSnapshot tickHealth) {
        Session session = sessions.get(Objects.requireNonNull(player, "player"));
        return session == null ? Optional.empty() : Optional.of(session.state.snapshot(tickHealth));
    }

    public int backlog() {
        return sessions.values().stream().mapToInt(session -> session.mailbox.size()).sum();
    }

    public long rejectedObservations() {
        return sessions.values().stream().mapToLong(session -> session.mailbox.rejected()).sum();
    }

    public int trackedPlayers() {
        return sessions.size();
    }

    public void close(PlayerKey player) {
        sessions.remove(Objects.requireNonNull(player, "player"));
    }

    private Session requireSession(PlayerKey player) {
        Session session = sessions.get(Objects.requireNonNull(player, "player"));
        if (session == null) {
            throw new IllegalStateException("player session is not open");
        }
        return session;
    }

    private static final class Session {
        private final AtomicLong epoch;
        private final AtomicLong sequence = new AtomicLong();
        private final BoundedObservationMailbox mailbox;
        private final OrderedPlayerState state;

        private Session(long epoch, int mailboxCapacity, PlayerKey player) {
            this.epoch = new AtomicLong(epoch);
            this.mailbox = new BoundedObservationMailbox(mailboxCapacity);
            this.state = new OrderedPlayerState(player, epoch);
        }
    }
}
