package dev.annihilation.anticheat.common.state;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.observation.InputObservation;
import dev.annihilation.anticheat.common.observation.LifecycleObservation;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.observation.PacketObservation;
import dev.annihilation.anticheat.common.observation.PacketAnomalyObservation;
import dev.annihilation.anticheat.common.observation.AttackObservation;
import dev.annihilation.anticheat.common.observation.DigObservation;
import dev.annihilation.anticheat.common.observation.HeldItemObservation;
import dev.annihilation.anticheat.common.observation.ServerTeleportObservation;
import dev.annihilation.anticheat.common.observation.TeleportConfirmObservation;
import dev.annihilation.anticheat.common.observation.VelocityObservation;
import dev.annihilation.anticheat.common.uncertainty.ConnectionEstimator;
import dev.annihilation.anticheat.common.uncertainty.ConnectionUncertainty;
import dev.annihilation.anticheat.common.uncertainty.TickHealthSnapshot;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class OrderedPlayerState {
    private static final int FORCE_HISTORY_CAPACITY = 16;
    private static final long TELEPORT_EXPIRY_NANOS = Duration.ofSeconds(5).toNanos();
    private static final long VELOCITY_EXPIRY_NANOS = Duration.ofSeconds(3).toNanos();

    private final PlayerKey player;
    private final ConnectionEstimator connectionEstimator = new ConnectionEstimator();
    private final ArrayDeque<PendingTeleport> teleports = new ArrayDeque<>();
    private final ArrayDeque<PendingVelocity> velocities = new ArrayDeque<>();
    private long epoch;
    private long lastSequence = -1L;
    private KinematicState previous;
    private KinematicState current;
    private PlayerInput input = PlayerInput.NONE;
    private boolean transition = true;

    public OrderedPlayerState(PlayerKey player, long epoch) {
        this.player = Objects.requireNonNull(player, "player");
        if (epoch < 0L) {
            throw new IllegalArgumentException("epoch must be non-negative");
        }
        this.epoch = epoch;
    }

    public synchronized boolean accept(PacketObservation observation) {
        Objects.requireNonNull(observation, "observation");
        if (!player.equals(observation.player()) || observation.epoch() != epoch
                || observation.sequence() <= lastSequence) {
            return false;
        }
        lastSequence = observation.sequence();
        purgeExpired(observation.receivedNanos());

        switch (observation) {
            case MovementObservation movement -> acceptMovement(movement);
            case InputObservation inputObservation -> input = inputObservation.input();
            case ServerTeleportObservation teleport -> acceptTeleport(teleport);
            case TeleportConfirmObservation confirmation -> acceptTeleportConfirmation(confirmation);
            case VelocityObservation velocity -> acceptVelocity(velocity);
            case LifecycleObservation lifecycle -> acceptLifecycle(lifecycle);
            case PacketAnomalyObservation ignored -> {
                // The ordered sequence is retained; anomaly evaluation is performed by checks.
            }
            case AttackObservation ignored -> {
                // Historical combat evaluation consumes this without changing kinematic state.
            }
            case DigObservation ignored -> {
                // The mining state machine consumes this without changing kinematic state.
            }
            case HeldItemObservation ignored -> {
                // Tool changes are consumed by the mining state machine.
            }
        }
        return true;
    }

    private void acceptMovement(MovementObservation movement) {
        connectionEstimator.observeMovement(movement.receivedNanos());
        if (!movement.positionChanged() && current != null) {
            WorldPosition position = new WorldPosition(current.position().world(), current.position().x(),
                    current.position().y(), current.position().z(),
                    movement.rotationChanged() ? movement.position().yaw() : current.position().yaw(),
                    movement.rotationChanged() ? movement.position().pitch() : current.position().pitch());
            current = new KinematicState(position, current.velocity(), movement.onGround(),
                    movement.horizontalCollision(), input);
            return;
        }
        WorldPosition position = movement.positionChanged() || current == null
                ? movement.position() : new WorldPosition(current.position().world(), current.position().x(),
                current.position().y(), current.position().z(), movement.position().yaw(), movement.position().pitch());
        MotionVector measuredVelocity = current == null || !current.position().world().equals(position.world())
                ? MotionVector.ZERO
                : new MotionVector(position.x() - current.position().x(), position.y() - current.position().y(),
                position.z() - current.position().z());
        previous = current;
        current = new KinematicState(position, measuredVelocity, movement.onGround(),
                movement.horizontalCollision(), input);
        if (matchesAnyTeleport(position)) {
            transition = false;
        }
        if (!velocities.isEmpty() && !velocities.getFirst().consumed()) {
            PendingVelocity pending = velocities.removeFirst();
            velocities.addFirst(new PendingVelocity(pending.velocity(), pending.sentSequence(), pending.sentNanos(),
                    pending.expiresAtNanos(), true));
        }
    }

    private void acceptTeleport(ServerTeleportObservation observation) {
        teleports.addLast(new PendingTeleport(observation.teleportId(), observation.destination(),
                observation.sequence(), observation.receivedNanos(),
                safeAdd(observation.receivedNanos(), TELEPORT_EXPIRY_NANOS), false));
        trim(teleports);
        transition = true;
    }

    private void acceptTeleportConfirmation(TeleportConfirmObservation observation) {
        Iterator<PendingTeleport> iterator = teleports.iterator();
        List<PendingTeleport> updated = new ArrayList<>(teleports.size());
        while (iterator.hasNext()) {
            PendingTeleport pending = iterator.next();
            if (pending.teleportId() == observation.teleportId()) {
                connectionEstimator.observeAcknowledgementRtt(pending.sentNanos(), observation.receivedNanos());
                updated.add(pending.confirm());
            } else {
                updated.add(pending);
            }
        }
        teleports.clear();
        teleports.addAll(updated);
    }

    private void acceptVelocity(VelocityObservation observation) {
        velocities.addLast(new PendingVelocity(observation.velocity(), observation.sequence(),
                observation.receivedNanos(), safeAdd(observation.receivedNanos(), VELOCITY_EXPIRY_NANOS), false));
        trim(velocities);
    }

    private void acceptLifecycle(LifecycleObservation observation) {
        if (observation.kind() == LifecycleObservation.Kind.STABLE) {
            transition = false;
            return;
        }
        transition = true;
        previous = null;
        current = null;
        input = PlayerInput.NONE;
        teleports.clear();
        velocities.clear();
    }

    public synchronized PlayerStateSnapshot snapshot(TickHealthSnapshot tickHealth) {
        ConnectionUncertainty uncertainty = connectionEstimator.snapshot(tickHealth, transition,
                velocities.stream().anyMatch(velocity -> !velocity.consumed()));
        return new PlayerStateSnapshot(player, epoch, lastSequence, Optional.ofNullable(previous),
                Optional.ofNullable(current), List.copyOf(teleports), List.copyOf(velocities),
                uncertainty, tickHealth, transition);
    }

    public synchronized long epoch() {
        return epoch;
    }

    public synchronized void reset(long newEpoch) {
        if (newEpoch <= epoch) {
            throw new IllegalArgumentException("new epoch must be greater than current epoch");
        }
        epoch = newEpoch;
        lastSequence = -1L;
        previous = null;
        current = null;
        input = PlayerInput.NONE;
        teleports.clear();
        velocities.clear();
        transition = true;
    }

    private boolean matchesAnyTeleport(WorldPosition position) {
        return teleports.stream().anyMatch(pending -> pending.destination().distanceSquared(position) <= 0.25D);
    }

    private void purgeExpired(long nowNanos) {
        teleports.removeIf(pending -> pending.expiresAtNanos() < nowNanos);
        velocities.removeIf(pending -> pending.expiresAtNanos() < nowNanos);
    }

    private static <T> void trim(ArrayDeque<T> deque) {
        while (deque.size() > FORCE_HISTORY_CAPACITY) {
            deque.removeFirst();
        }
    }

    private static long safeAdd(long first, long second) {
        try {
            return Math.addExact(first, second);
        } catch (ArithmeticException ignored) {
            return Long.MAX_VALUE;
        }
    }
}
