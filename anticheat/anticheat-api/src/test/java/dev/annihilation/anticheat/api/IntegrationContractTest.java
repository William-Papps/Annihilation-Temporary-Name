package dev.annihilation.anticheat.api;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class IntegrationContractTest {
    private static final PlayerKey PLAYER = new PlayerKey(UUID.fromString("00000000-0000-0000-0000-000000000001"));
    private static final ActionSource SOURCE = new ActionSource("AnnihilationPlugin", "scout.grapple", "match-1");

    @Test
    void rejectsNonFiniteAndUnboundedTrustedMovement() {
        assertThrows(IllegalArgumentException.class, () -> new MotionVector(Double.NaN, 0.0D, 0.0D));
        assertThrows(IllegalArgumentException.class, () -> new VelocityRequest(PLAYER, SOURCE,
                new ActionLifetime(Duration.ofSeconds(1)), new MotionVector(11.0D, 0.0D, 0.0D), false));
        assertThrows(IllegalArgumentException.class, () -> new ActionLifetime(Duration.ofHours(1)));
    }

    @Test
    void teleportToleranceIsNarrowlyBounded() {
        assertThrows(IllegalArgumentException.class, () -> new TeleportRequest(PLAYER, SOURCE,
                new ActionLifetime(Duration.ofSeconds(2)),
                new WorldPosition(new WorldKey("minecraft:overworld"), 0.0D, 64.0D, 0.0D, 0.0F, 0.0F), 3.0D));
    }

    @Test
    void miningAndCombatModifiersRequireExactFiniteBounds() {
        WorldKey world = new WorldKey("minecraft:overworld");
        new MiningModifierRequest(PLAYER, SOURCE, new ActionLifetime(Duration.ofSeconds(1)),
                MiningModifierType.RESOURCE_REGENERATION, world, 10, 64, 10, 1.0D,
                "resource node replacement");
        new CombatModifierRequest(PLAYER, SOURCE, new ActionLifetime(Duration.ofMillis(500)),
                CombatModifierType.ATTACK_RANGE, 4.0D, "bounded ability range");
        assertThrows(IllegalArgumentException.class, () -> new MiningModifierRequest(PLAYER, SOURCE,
                new ActionLifetime(Duration.ofSeconds(1)), MiningModifierType.SPEED_MULTIPLIER,
                world, 10, 64, 10, Double.POSITIVE_INFINITY, "invalid"));
        assertThrows(IllegalArgumentException.class, () -> new CombatModifierRequest(PLAYER, SOURCE,
                new ActionLifetime(Duration.ofSeconds(1)), CombatModifierType.ATTACK_RANGE,
                40.0D, "unbounded"));
    }
}
