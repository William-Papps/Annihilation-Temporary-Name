package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.StateTransition;
import dev.annihilation.anticheat.replay.ReplayFrame;
import dev.annihilation.anticheat.replay.ReplayTrace;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Keeps only the bounded movement context needed to explain a later flag. Main-thread owned. */
final class ReplayCaptureService {
    private static final int MAXIMUM_FRAMES = 96;
    private final Map<PlayerKey, ArrayDeque<ReplayFrame>> frames = new HashMap<>();

    void record(StateTransition transition) {
        if (!(transition.observation() instanceof MovementObservation movement)
                || transition.before().current().isEmpty() || transition.after().current().isEmpty()) {
            return;
        }
        KinematicState prior = transition.before().current().orElseThrow();
        KinematicState received = transition.after().current().orElseThrow();
        ReplayFrame frame = new ReplayFrame(movement.sequence(), transition.after().tickHealth().tick(),
                prior.position(), prior.velocity(), prior.onGround(), prior.input(), received.position(),
                transition.after().uncertainty().score(), transition.after().transition(),
                floor(prior.position().y()) - 1);
        ArrayDeque<ReplayFrame> playerFrames = frames.computeIfAbsent(movement.player(), ignored -> new ArrayDeque<>());
        if (playerFrames.size() == MAXIMUM_FRAMES) {
            playerFrames.removeFirst();
        }
        playerFrames.addLast(frame);
    }

    Optional<ReplayTrace> snapshot(PlayerKey player) {
        ArrayDeque<ReplayFrame> playerFrames = frames.get(player);
        if (playerFrames == null || playerFrames.isEmpty()) {
            return Optional.empty();
        }
        ReplayFrame latest = playerFrames.getLast();
        return Optional.of(new ReplayTrace(player, latest.receivedPosition().world(), playerFrames.stream()
                .filter(frame -> frame.receivedPosition().world().equals(latest.receivedPosition().world()))
                .toList()));
    }

    void clear(PlayerKey player) {
        frames.remove(player);
    }

    private static int floor(double value) {
        int integer = (int) value;
        return value < integer ? integer - 1 : integer;
    }
}
