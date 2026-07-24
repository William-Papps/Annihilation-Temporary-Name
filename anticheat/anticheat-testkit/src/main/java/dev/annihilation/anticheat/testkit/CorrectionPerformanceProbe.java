package dev.annihilation.anticheat.testkit;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.observation.AttackObservation;
import dev.annihilation.anticheat.common.observation.DigObservation;
import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.PlayerInput;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import dev.annihilation.anticheat.common.uncertainty.ConnectionUncertainty;
import dev.annihilation.anticheat.common.uncertainty.TickHealthSnapshot;
import dev.annihilation.anticheat.checks.ReachCheck;
import dev.annihilation.anticheat.checks.combat.AxisAlignedBox;
import dev.annihilation.anticheat.checks.combat.CombatSnapshot;
import dev.annihilation.anticheat.checks.combat.ReachContext;
import dev.annihilation.anticheat.checks.mining.MiningContext;
import dev.annihilation.anticheat.checks.mining.MiningStateMachine;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

/** Neutral hot-path probe; Paper world ray/collision costs require the controlled live server test. */
public final class CorrectionPerformanceProbe {
    private static final int WARMUP = 20_000;
    private static final int ITERATIONS = 200_000;
    private static final WorldKey WORLD = new WorldKey("minecraft:overworld");
    private static final PlayerKey PLAYER = new PlayerKey(new UUID(0L, 90L));
    private static final PlayerKey VICTIM = new PlayerKey(new UUID(0L, 91L));
    private static final PlayerContextSnapshot PLAYER_CONTEXT = new PlayerContextSnapshot(
            "Probe", "civilian", "RED", "PHASE_2", "probe", 1L);

    private CorrectionPerformanceProbe() { }

    public static void main(String[] arguments) {
        ReachCheck reach = new ReachCheck();
        var reachFixture = reachFixture();
        for (int index = 0; index < WARMUP; index++) evaluateReach(reach, reachFixture);
        long start = System.nanoTime();
        for (int index = 0; index < ITERATIONS; index++) evaluateReach(reach, reachFixture);
        long reachNanos = System.nanoTime() - start;

        for (int index = 0; index < WARMUP; index++) evaluateMining(index);
        start = System.nanoTime();
        for (int index = 0; index < ITERATIONS; index++) evaluateMining(index);
        long miningNanos = System.nanoTime() - start;

        System.out.printf("reach.operations=%d reach.ns_per_op=%.2f candidates=1%n",
                ITERATIONS, (double) reachNanos / ITERATIONS);
        System.out.printf("mining.cycles=%d mining.ns_per_start_finish_cycle=%.2f%n",
                ITERATIONS, (double) miningNanos / ITERATIONS);
    }

    private static void evaluateReach(ReachCheck reach, ReachFixture fixture) {
        reach.evaluate(fixture.attack, fixture.state, fixture.context, Instant.EPOCH, PLAYER_CONTEXT);
    }

    private static void evaluateMining(int iteration) {
        MiningStateMachine machine = new MiningStateMachine();
        long tick = iteration * 2L + 1L;
        MiningContext context = new MiningContext(true, "STONE", "minecraft:stone", "IRON_PICKAXE",
                1.0D, false, false, false, 3.0D, 4.5D, true, false,
                true, "[]", "vanilla", List.of());
        PlayerStateSnapshot state = state(tick);
        machine.evaluate(new DigObservation(PLAYER, 0L, 1L, 1L, tick, WORLD,
                        1, 64, 1, DigObservation.Action.START, 1), state, context, Instant.EPOCH, PLAYER_CONTEXT);
        machine.evaluate(new DigObservation(PLAYER, 0L, 2L, 2L, tick + 1L, WORLD,
                        1, 64, 1, DigObservation.Action.FINISH, 2), state, context, Instant.EPOCH, PLAYER_CONTEXT);
    }

    private static ReachFixture reachFixture() {
        WorldPosition attackerPosition = new WorldPosition(WORLD, 0.5D, 64.0D, 0.5D, 0.0F, 0.0F);
        WorldPosition victimPosition = new WorldPosition(WORLD, 0.5D, 64.0D, 3.5D, 0.0F, 0.0F);
        CombatSnapshot attacker = new CombatSnapshot(PLAYER, 1, 1L, 1L, attackerPosition,
                box(attackerPosition), 1.62D, "STANDING", false, false, true);
        CombatSnapshot victim = new CombatSnapshot(VICTIM, 2, 1L, 1L, victimPosition,
                box(victimPosition), 1.62D, "STANDING", false, false, true);
        return new ReachFixture(new AttackObservation(PLAYER, 0L, 2L, 2L, 1L, 2, false),
                state(1L), new ReachContext(attacker, List.of(victim), 3.0D,
                OptionalDouble.empty(), 0.0D, 0.0D, List.of(), false));
    }

    private static PlayerStateSnapshot state(long tick) {
        WorldPosition position = new WorldPosition(WORLD, 0.5D, 64.0D, 0.5D, 0.0F, 0.0F);
        KinematicState kinematic = new KinematicState(position, MotionVector.ZERO, true,
                false, PlayerInput.NONE);
        return new PlayerStateSnapshot(PLAYER, 0L, 2L, Optional.of(kinematic), Optional.of(kinematic),
                List.of(), List.of(), ConnectionUncertainty.certain(), TickHealthSnapshot.healthy(tick), false);
    }

    private static AxisAlignedBox box(WorldPosition position) {
        return new AxisAlignedBox(position.x() - 0.3D, position.y(), position.z() - 0.3D,
                position.x() + 0.3D, position.y() + 1.8D, position.z() + 0.3D);
    }

    private record ReachFixture(AttackObservation attack, PlayerStateSnapshot state,
                                ReachContext context) { }
}
