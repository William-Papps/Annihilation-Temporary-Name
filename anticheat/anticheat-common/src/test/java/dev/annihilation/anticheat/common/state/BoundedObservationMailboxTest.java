package dev.annihilation.anticheat.common.state;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BoundedObservationMailboxTest {
    @Test
    void drainsByStampedSequenceEvenWhenProducerInsertionRaces() {
        PlayerKey player = new PlayerKey(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        WorldPosition position = new WorldPosition(new WorldKey("minecraft:overworld"),
                0.0D, 64.0D, 0.0D, 0.0F, 0.0F);
        BoundedObservationMailbox mailbox = new BoundedObservationMailbox(8);
        mailbox.offer(new MovementObservation(player, 0L, 2L, 3L, 1L, position, true, false, true, false));
        mailbox.offer(new MovementObservation(player, 0L, 0L, 1L, 1L, position, true, false, true, false));
        mailbox.offer(new MovementObservation(player, 0L, 1L, 2L, 1L, position, true, false, true, false));
        assertEquals(java.util.List.of(0L, 1L, 2L),
                mailbox.drain(8).stream().map(observation -> observation.sequence()).toList());
    }
}
