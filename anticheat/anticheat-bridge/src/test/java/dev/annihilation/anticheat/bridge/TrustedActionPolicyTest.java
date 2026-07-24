package dev.annihilation.anticheat.bridge;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.annihilation.anticheat.api.ActionLifetime;
import dev.annihilation.anticheat.api.ActionSource;
import dev.annihilation.anticheat.api.MiningModifierRequest;
import dev.annihilation.anticheat.api.MiningModifierType;
import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.VelocityRequest;
import dev.annihilation.anticheat.api.WorldKey;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TrustedActionPolicyTest {
    private static final PlayerKey PLAYER =
            new PlayerKey(UUID.fromString("00000000-0000-0000-0000-000000000001"));
    private static final ActionSource SOURCE =
            new ActionSource("AnnihilationPlugin", "scout_grapple", "match-1");
    private static final ActionLifetime LIFETIME =
            new ActionLifetime(Duration.ofMillis(500));

    @Test
    void movementActionSuppressesOnlyMovement() {
        var velocity = new VelocityRequest(
                PLAYER, SOURCE, LIFETIME, new MotionVector(1.0D, 0.5D, 0.0D), false);
        TrustedActionPolicy policy = new TrustedActionPolicy();

        assertTrue(policy.evaluate(DetectionFamily.MOVEMENT, List.of(velocity)).suppressed());
        assertFalse(policy.evaluate(DetectionFamily.REACH, List.of(velocity)).suppressed());
        assertFalse(policy.evaluate(DetectionFamily.FAST_BREAK, List.of(velocity)).suppressed());
    }

    @Test
    void exactMiningActionSuppressesOnlyFastBreak() {
        var mining = new MiningModifierRequest(
                PLAYER,
                SOURCE,
                LIFETIME,
                MiningModifierType.RESOURCE_REGENERATION,
                new WorldKey("minecraft:overworld"),
                1,
                64,
                2,
                1.0D,
                "resource regeneration");
        TrustedActionPolicy policy = new TrustedActionPolicy();

        assertTrue(policy.evaluate(DetectionFamily.FAST_BREAK, List.of(mining)).suppressed());
        assertFalse(policy.evaluate(DetectionFamily.MOVEMENT, List.of(mining)).suppressed());
        assertFalse(policy.evaluate(DetectionFamily.REACH, List.of(mining)).suppressed());
    }
}
