package dev.annihilation.anticheat.common.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.uncertainty.TickHealthSnapshot;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlayerStateEngineTest {
    @Test
    void mailboxIsBoundedAndSessionEpochRejectsStaleObservations() {
        PlayerKey player = new PlayerKey(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        WorldPosition position = new WorldPosition(new WorldKey("minecraft:overworld"),
                0.0D, 64.0D, 0.0D, 0.0F, 0.0F);
        PlayerStateEngine engine = new PlayerStateEngine(8);
        long epoch = engine.open(player);
        for (int index = 0; index < 8; index++) {
            assertTrue(engine.ingest(new MovementObservation(player, epoch, engine.nextSequence(player),
                    index + 1L, 1L, position, true, false, true, false)));
        }
        assertFalse(engine.ingest(new MovementObservation(player, epoch, engine.nextSequence(player),
                10L, 1L, position, true, false, true, false)));
        assertEquals(1L, engine.rejectedObservations());
        assertEquals(8, engine.drain(player, 8));
        assertEquals(7L, engine.snapshot(player, TickHealthSnapshot.healthy(1L)).orElseThrow().lastSequence());
    }
}
