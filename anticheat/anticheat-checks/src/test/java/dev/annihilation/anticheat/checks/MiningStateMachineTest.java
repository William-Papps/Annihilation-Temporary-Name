package dev.annihilation.anticheat.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.observation.DigObservation;
import dev.annihilation.anticheat.common.observation.HeldItemObservation;
import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.PlayerInput;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import dev.annihilation.anticheat.common.uncertainty.ConnectionUncertainty;
import dev.annihilation.anticheat.common.uncertainty.TickHealthSnapshot;
import dev.annihilation.anticheat.checks.mining.MiningContext;
import dev.annihilation.anticheat.checks.mining.MiningStateMachine;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MiningStateMachineTest {
    private static final PlayerKey PLAYER = new PlayerKey(new UUID(0L, 33L));
    private static final WorldKey WORLD = new WorldKey("minecraft:overworld");
    private static final PlayerContextSnapshot PLAYER_CONTEXT = new PlayerContextSnapshot(
            "Miner", "miner", "BLUE", "PHASE_3", "match", 1L);

    @Test
    void earlyFinishCreatesDeterministicEvidence() {
        MiningStateMachine machine = new MiningStateMachine();
        evaluate(machine, dig(1L, 10L, DigObservation.Action.START), context(0.1D), snapshot(1L, false, 0.0D));
        CheckEvaluation result = evaluate(machine, dig(2L, 12L, DigObservation.Action.FINISH), context(0.1D),
                snapshot(2L, false, 0.0D));
        assertEquals(CheckResult.SUSPICIOUS, result.result());
        assertTrue(result.evidence().orElseThrow().explanation().contains("7 tick(s) before"));
    }

    @Test
    void legalEfficiencyOrHasteTimingPasses() {
        MiningStateMachine machine = new MiningStateMachine();
        evaluate(machine, dig(1L, 10L, DigObservation.Action.START), context(0.5D), snapshot(1L, false, 0.0D));
        assertEquals(CheckResult.VALID, evaluate(machine, dig(2L, 11L, DigObservation.Action.FINISH),
                context(0.5D), snapshot(2L, false, 0.0D)).result());
    }

    @Test
    void classSpeedModifierUsesDeclaredUpperBound() {
        MiningStateMachine machine = new MiningStateMachine();
        MiningContext modified = context(0.5D, false, false, List.of("Annihilation:Miner:MiningModifierRequest"));
        evaluate(machine, dig(1L, 10L, DigObservation.Action.START), modified, snapshot(1L, false, 0.0D));
        assertEquals(CheckResult.VALID, evaluate(machine, dig(2L, 11L, DigObservation.Action.FINISH),
                modified, snapshot(2L, false, 0.0D)).result());
    }

    @Test
    void finishWithoutStartCreatesEvidenceOnlyInStableState() {
        MiningStateMachine machine = new MiningStateMachine();
        assertEquals(CheckResult.SUSPICIOUS, evaluate(machine, dig(2L, 12L, DigObservation.Action.FINISH),
                context(0.1D), snapshot(2L, false, 0.0D)).result());
        assertEquals(CheckResult.INCONCLUSIVE, evaluate(new MiningStateMachine(),
                dig(2L, 12L, DigObservation.Action.FINISH), context(0.1D),
                snapshot(2L, true, 0.0D)).result());
    }

    @Test
    void abortThenFinishDetectsInvalidContinuation() {
        MiningStateMachine machine = new MiningStateMachine();
        evaluate(machine, dig(1L, 10L, DigObservation.Action.START), context(0.1D), snapshot(1L, false, 0.0D));
        assertEquals(CheckResult.VALID, evaluate(machine, dig(2L, 11L, DigObservation.Action.ABORT),
                context(0.1D), snapshot(2L, false, 0.0D)).result());
        assertEquals(CheckResult.SUSPICIOUS, evaluate(machine, dig(3L, 20L, DigObservation.Action.FINISH),
                context(0.1D), snapshot(3L, false, 0.0D)).result());
    }

    @Test
    void targetReplacementDoesNotAccuseUntilOldTargetFinishes() {
        MiningStateMachine machine = new MiningStateMachine();
        evaluate(machine, dig(1L, 10L, DigObservation.Action.START), context(0.1D), snapshot(1L, false, 0.0D));
        DigObservation second = new DigObservation(PLAYER, 0L, 2L, 2L, 11L, WORLD,
                2, 64, 1, DigObservation.Action.START, 2);
        assertEquals(CheckResult.INCONCLUSIVE, evaluate(machine, second, context(0.1D),
                snapshot(2L, false, 0.0D)).result());
        assertEquals(CheckResult.SUSPICIOUS, evaluate(machine, dig(3L, 20L, DigObservation.Action.FINISH),
                context(0.1D), snapshot(3L, false, 0.0D)).result());
    }

    @Test
    void toolChangeResourceRegenerationAndLowTpsAreInconclusive() {
        MiningStateMachine toolMachine = new MiningStateMachine();
        evaluate(toolMachine, dig(1L, 10L, DigObservation.Action.START), context(0.1D), snapshot(1L, false, 0.0D));
        toolMachine.observeToolChange(new HeldItemObservation(PLAYER, 0L, 2L, 2L, 11L, 1));
        assertEquals(CheckResult.INCONCLUSIVE, evaluate(toolMachine,
                dig(3L, 20L, DigObservation.Action.FINISH), context(0.1D),
                snapshot(3L, false, 0.0D)).result());

        MiningStateMachine regenMachine = new MiningStateMachine();
        evaluate(regenMachine, dig(1L, 10L, DigObservation.Action.START), context(0.1D), snapshot(1L, false, 0.0D));
        assertEquals(CheckResult.INCONCLUSIVE, evaluate(regenMachine,
                dig(2L, 12L, DigObservation.Action.FINISH), context(0.1D, false, true, List.of("regen")),
                snapshot(2L, false, 0.0D)).result());

        assertEquals(CheckResult.INCONCLUSIVE, evaluate(new MiningStateMachine(),
                dig(1L, 10L, DigObservation.Action.START), context(0.1D),
                snapshot(1L, true, 0.0D)).result());
    }

    @Test
    void creativeInstantBreakAndHighUncertaintyNeverFlag() {
        assertEquals(CheckResult.EXEMPT, evaluate(new MiningStateMachine(),
                dig(1L, 10L, DigObservation.Action.START), context(1.0D, true, false, List.of()),
                snapshot(1L, false, 0.0D)).result());
        assertEquals(CheckResult.EXEMPT, evaluate(new MiningStateMachine(),
                dig(1L, 10L, DigObservation.Action.START), context(1.0D, false, false, List.of(), true),
                snapshot(1L, false, 0.0D)).result());
        assertEquals(CheckResult.INCONCLUSIVE, evaluate(new MiningStateMachine(),
                dig(1L, 10L, DigObservation.Action.START), context(0.1D),
                snapshot(1L, false, 0.7D)).result());
    }

    private static CheckEvaluation evaluate(MiningStateMachine machine, DigObservation dig,
                                            MiningContext context, PlayerStateSnapshot state) {
        return machine.evaluate(dig, state, context, Instant.EPOCH, PLAYER_CONTEXT);
    }

    private static DigObservation dig(long sequence, long tick, DigObservation.Action action) {
        return new DigObservation(PLAYER, 0L, sequence, Math.max(1L, sequence), tick,
                WORLD, 1, 64, 1, action, (int) sequence);
    }

    private static MiningContext context(double progress) {
        return context(progress, false, false, List.of());
    }

    private static MiningContext context(double progress, boolean creative, boolean regeneration,
                                         List<String> modifiers) {
        return context(progress, creative, regeneration, modifiers, false);
    }

    private static MiningContext context(double progress, boolean creative, boolean regeneration,
                                         List<String> modifiers, boolean instant) {
        return new MiningContext(true, "DIAMOND_ORE", "minecraft:diamond_ore", "IRON_PICKAXE",
                progress, creative, instant, regeneration, 3.0D, 4.5D, true, false,
                true, "[]", "vanilla", modifiers);
    }

    private static PlayerStateSnapshot snapshot(long sequence, boolean degraded, double uncertainty) {
        WorldPosition position = new WorldPosition(WORLD, 0.5D, 64.0D, 0.5D, 0.0F, 0.0F);
        KinematicState state = new KinematicState(position, MotionVector.ZERO, true, false, PlayerInput.NONE);
        return new PlayerStateSnapshot(PLAYER, 0L, sequence, Optional.of(state), Optional.of(state),
                List.of(), List.of(), new ConnectionUncertainty(uncertainty, 0.0D, 0.0D, -1,
                uncertainty == 0.0D ? List.of() : List.of("test uncertainty")),
                new TickHealthSnapshot(sequence, degraded ? 80.0D : 50.0D, 50.0D, 0, degraded), false);
    }
}
