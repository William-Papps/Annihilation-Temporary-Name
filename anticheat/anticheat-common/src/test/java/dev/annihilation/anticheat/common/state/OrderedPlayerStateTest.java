package dev.annihilation.anticheat.common.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.observation.InputObservation;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.observation.ServerTeleportObservation;
import dev.annihilation.anticheat.common.observation.TeleportConfirmObservation;
import dev.annihilation.anticheat.common.observation.VelocityObservation;
import dev.annihilation.anticheat.common.uncertainty.TickHealthSnapshot;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderedPlayerStateTest {
    private static final PlayerKey PLAYER = new PlayerKey(UUID.fromString("00000000-0000-0000-0000-000000000001"));
    private static final WorldKey WORLD = new WorldKey("minecraft:overworld");

    @Test
    void reducesInputTeleportVelocityAndMovementInSequenceOrder() {
        OrderedPlayerState state = new OrderedPlayerState(PLAYER, 0L);
        PlayerInput input = new PlayerInput(true, false, false, false, false, false, true);
        assertTrue(state.accept(new InputObservation(PLAYER, 0L, 0L, 1L, 1L, input)));
        WorldPosition destination = position(10.0D, 64.0D, 10.0D);
        assertTrue(state.accept(new ServerTeleportObservation(PLAYER, 0L, 1L, 2L, 1L, 7, destination)));
        assertTrue(state.accept(new TeleportConfirmObservation(PLAYER, 0L, 2L, 3L, 1L, 7)));
        assertTrue(state.accept(new VelocityObservation(PLAYER, 0L, 3L, 4L, 1L,
                new MotionVector(0.5D, 0.4D, 0.0D))));
        assertTrue(state.accept(new MovementObservation(PLAYER, 0L, 4L, 5L, 2L, destination,
                true, true, false, false)));
        assertFalse(state.accept(new MovementObservation(PLAYER, 0L, 4L, 6L, 2L, destination,
                true, true, false, false)));

        PlayerStateSnapshot snapshot = state.snapshot(TickHealthSnapshot.healthy(2L));
        assertEquals(4L, snapshot.lastSequence());
        assertTrue(snapshot.pendingTeleports().getFirst().confirmed());
        assertTrue(snapshot.pendingVelocities().getFirst().consumed());
        assertEquals(input, snapshot.current().orElseThrow().input());
        assertFalse(snapshot.transition());
    }

    private static WorldPosition position(double x, double y, double z) {
        return new WorldPosition(WORLD, x, y, z, 0.0F, 0.0F);
    }
}
