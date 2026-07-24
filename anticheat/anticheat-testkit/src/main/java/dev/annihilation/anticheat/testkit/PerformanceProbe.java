package dev.annihilation.anticheat.testkit;

import com.sun.management.ThreadMXBean;
import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.PlayerInput;
import dev.annihilation.anticheat.common.state.PlayerStateEngine;
import dev.annihilation.anticheat.simulation.MovementEnvironment;
import dev.annihilation.anticheat.simulation.Physics_1_21_11;
import dev.annihilation.anticheat.simulation.collision.CollisionSnapshot;
import java.lang.management.ManagementFactory;

public final class PerformanceProbe {
    private static final int WARMUP_ITERATIONS = 50_000;
    private static final int MEASURED_ITERATIONS = 500_000;

    private PerformanceProbe() {
    }

    public static void main(String[] arguments) {
        Physics_1_21_11 physics = new Physics_1_21_11();
        PlayerInput input = new PlayerInput(true, false, false, false, false, false, true);
        WorldPosition position = new WorldPosition(ReplayFixtures.WORLD, 0.5D, 1.0D, 0.5D, 0.0F, 0.0F);
        KinematicState prior = new KinematicState(position, MotionVector.ZERO, true, false, input);
        CollisionSnapshot collision = ReplayFixtures.flatGround(0);
        MovementEnvironment environment = MovementEnvironment.ordinary(collision, input);
        for (int index = 0; index < WARMUP_ITERATIONS; index++) {
            physics.simulate(prior, input, environment, collision);
        }

        AllocationMeter allocation = new AllocationMeter();
        long allocatedBefore = allocation.currentThreadBytes();
        long start = System.nanoTime();
        double checksum = 0.0D;
        for (int index = 0; index < MEASURED_ITERATIONS; index++) {
            checksum += physics.simulate(prior, input, environment, collision).state().position().z();
        }
        long simulationNanos = System.nanoTime() - start;
        long simulationAllocated = difference(allocatedBefore, allocation.currentThreadBytes());

        PlayerStateEngine engine = new PlayerStateEngine(1024);
        long epoch = engine.open(ReplayFixtures.PLAYER);
        allocatedBefore = allocation.currentThreadBytes();
        start = System.nanoTime();
        for (int index = 0; index < MEASURED_ITERATIONS; index++) {
            double z = 0.5D + (index % 1000) * 0.01D;
            WorldPosition observed = new WorldPosition(ReplayFixtures.WORLD, 0.5D, 1.0D, z, 0.0F, 0.0F);
            long sequence = engine.nextSequence(ReplayFixtures.PLAYER);
            if (!engine.ingest(new MovementObservation(ReplayFixtures.PLAYER, epoch, sequence,
                    sequence + 1L, sequence / 20L, observed, true, false, true, false))) {
                engine.drain(ReplayFixtures.PLAYER, 512);
                if (!engine.ingest(new MovementObservation(ReplayFixtures.PLAYER, epoch, sequence,
                        sequence + 1L, sequence / 20L, observed, true, false, true, false))) {
                    throw new IllegalStateException("probe mailbox did not recover after bounded drain");
                }
            }
            if ((index & 255) == 255) {
                engine.drain(ReplayFixtures.PLAYER, 512);
            }
        }
        engine.drain(ReplayFixtures.PLAYER, 1024);
        long stateNanos = System.nanoTime() - start;
        long stateAllocated = difference(allocatedBefore, allocation.currentThreadBytes());

        System.out.printf("simulation.operations=%d simulation.ns_per_op=%.2f simulation.allocated_bytes_per_op=%.2f checksum=%.2f%n",
                MEASURED_ITERATIONS, perOperation(simulationNanos), perOperation(simulationAllocated), checksum);
        System.out.printf("state.operations=%d state.ns_per_op=%.2f state.allocated_bytes_per_op=%.2f "
                        + "mailbox.capacity=1024 mailbox.rejected=%d%n",
                MEASURED_ITERATIONS, perOperation(stateNanos), perOperation(stateAllocated),
                engine.rejectedObservations());
    }

    private static double perOperation(long value) {
        return (double) value / MEASURED_ITERATIONS;
    }

    private static long difference(long before, long after) {
        return before < 0L || after < 0L ? -1L : Math.max(0L, after - before);
    }

    private static final class AllocationMeter {
        private final ThreadMXBean bean;

        private AllocationMeter() {
            java.lang.management.ThreadMXBean candidate = ManagementFactory.getThreadMXBean();
            bean = candidate instanceof ThreadMXBean supported ? supported : null;
            if (bean != null && bean.isThreadAllocatedMemorySupported() && !bean.isThreadAllocatedMemoryEnabled()) {
                bean.setThreadAllocatedMemoryEnabled(true);
            }
        }

        private long currentThreadBytes() {
            return bean == null || !bean.isThreadAllocatedMemoryEnabled()
                    ? -1L : bean.getThreadAllocatedBytes(Thread.currentThread().threadId());
        }
    }
}
