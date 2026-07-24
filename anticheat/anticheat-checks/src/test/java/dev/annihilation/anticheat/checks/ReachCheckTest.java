package dev.annihilation.anticheat.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.observation.AttackObservation;
import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.PlayerInput;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import dev.annihilation.anticheat.common.uncertainty.ConnectionUncertainty;
import dev.annihilation.anticheat.common.uncertainty.TickHealthSnapshot;
import dev.annihilation.anticheat.checks.combat.AxisAlignedBox;
import dev.annihilation.anticheat.checks.combat.CombatSnapshot;
import dev.annihilation.anticheat.checks.combat.ReachContext;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReachCheckTest {
    private static final PlayerKey ATTACKER = key(1);
    private static final PlayerKey VICTIM = key(2);
    private static final WorldKey WORLD = new WorldKey("minecraft:overworld");
    private static final WorldPosition ATTACKER_POSITION = position(0.5D, 64.0D, 0.5D);
    private static final PlayerContextSnapshot PLAYER_CONTEXT = new PlayerContextSnapshot(
            "Attacker", "civilian", "RED", "PHASE_2", "match", 1L);

    @Test
    void legalHistoricalIntersectionIsValid() {
        assertEquals(CheckResult.VALID, evaluate(List.of(victimAt(3.5D, false)), OptionalDouble.empty()).result());
    }

    @Test
    void everyPlausibleCandidateBeyondRangeCreatesEvidence() {
        CheckEvaluation result = evaluate(List.of(victimAt(5.5D, false), victimAt(5.7D, false)), OptionalDouble.empty());
        assertEquals(CheckResult.SUSPICIOUS, result.result());
        assertTrue(result.evidence().isPresent());
    }

    @Test
    void anyLegalPlausibleCandidatePreventsReachEvidence() {
        assertEquals(CheckResult.VALID, evaluate(List.of(victimAt(5.5D, false), victimAt(3.5D, false)),
                OptionalDouble.empty()).result());
    }

    @Test
    void staleRotationRayMissIsInconclusive() {
        CombatSnapshot side = victim(2.7D, 64.0D, 1.5D, false);
        assertEquals(CheckResult.INCONCLUSIVE, evaluate(List.of(side), OptionalDouble.empty()).result());
    }

    @Test
    void rayMissBeyondAllPossibleInteractionRangesCreatesEvidence() {
        CombatSnapshot distantSide = victim(5.0D, 64.0D, 3.5D, false);
        CheckEvaluation result = evaluate(List.of(distantSide), OptionalDouble.empty());

        assertEquals(CheckResult.SUSPICIOUS, result.result());
        assertTrue(result.evidence().orElseThrow().explanation()
                .contains("closest point to the attacker eye"));
    }

    @Test
    void missedNearbyCandidatePreventsEvidenceFromAnotherDistantIntersection() {
        CombatSnapshot nearbySide = victim(2.7D, 64.0D, 1.5D, false);
        CombatSnapshot distantAhead = victimAt(5.5D, false);

        assertEquals(CheckResult.INCONCLUSIVE,
                evaluate(List.of(nearbySide, distantAhead), OptionalDouble.empty()).result());
    }

    @Test
    void eyeToBoundingBoxDistanceUsesZeroForPointsInsideTheBox() {
        AxisAlignedBox box = new AxisAlignedBox(0.0D, 0.0D, 0.0D, 1.0D, 2.0D, 1.0D);

        assertEquals(0.0D, ReachCheck.distanceToBox(0.5D, 1.5D, 0.5D, box), 0.0D);
        assertEquals(3.0D, ReachCheck.distanceToBox(4.0D, 1.5D, 0.5D, box), 1.0E-12D);
    }

    @Test
    void confirmedOcclusionAcrossAllCandidatesCreatesEvidence() {
        assertEquals(CheckResult.SUSPICIOUS,
                evaluate(List.of(victimAt(3.5D, false)), OptionalDouble.of(1.0D)).result());
    }

    @Test
    void teleportAdjacentCandidateIsInconclusive() {
        assertEquals(CheckResult.INCONCLUSIVE,
                evaluate(List.of(victimAt(5.5D, true)), OptionalDouble.empty()).result());
    }

    private static CheckEvaluation evaluate(List<CombatSnapshot> victims, OptionalDouble occlusion) {
        CombatSnapshot attacker = new CombatSnapshot(ATTACKER, 10, 100L, 20L, ATTACKER_POSITION,
                box(ATTACKER_POSITION), 1.62D, "STANDING", false, false, true);
        ReachContext context = new ReachContext(attacker, victims, 3.0D, occlusion, 0.0D, 0.0D,
                List.of(), false);
        return new ReachCheck().evaluate(new AttackObservation(ATTACKER, 0L, 21L, 1L,
                100L, 11, false), snapshot(), context, Instant.EPOCH, PLAYER_CONTEXT);
    }

    private static CombatSnapshot victimAt(double z, boolean teleport) {
        return victim(0.5D, 64.0D, z, teleport);
    }

    private static CombatSnapshot victim(double x, double y, double z, boolean teleport) {
        WorldPosition position = position(x, y, z);
        return new CombatSnapshot(VICTIM, 11, 100L, 19L, position, box(position), 1.62D,
                "STANDING", teleport, false, true);
    }

    private static AxisAlignedBox box(WorldPosition position) {
        return new AxisAlignedBox(position.x() - 0.3D, position.y(), position.z() - 0.3D,
                position.x() + 0.3D, position.y() + 1.8D, position.z() + 0.3D);
    }

    private static PlayerStateSnapshot snapshot() {
        KinematicState state = new KinematicState(ATTACKER_POSITION, MotionVector.ZERO, true,
                false, PlayerInput.NONE);
        return new PlayerStateSnapshot(ATTACKER, 0L, 21L, Optional.of(state), Optional.of(state),
                List.of(), List.of(), ConnectionUncertainty.certain(), TickHealthSnapshot.healthy(100L), false);
    }

    private static WorldPosition position(double x, double y, double z) {
        return new WorldPosition(WORLD, x, y, z, 0.0F, 0.0F);
    }

    private static PlayerKey key(long suffix) {
        return new PlayerKey(new UUID(0L, suffix));
    }
}
