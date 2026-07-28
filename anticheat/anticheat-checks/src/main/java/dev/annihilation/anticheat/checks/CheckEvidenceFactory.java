package dev.annihilation.anticheat.checks;

import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.EvidenceRecord;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class CheckEvidenceFactory {
    private CheckEvidenceFactory() {
    }

    public static EvidenceRecord create(PlayerStateSnapshot snapshot, String id, int version, CheckResult result,
                                 Instant timestamp, double residual, Map<String, Double> observed,
                                 Map<String, Double> legal, PlayerContextSnapshot context,
                                 List<String> trustedActions, String explanation) {
        WorldPosition position = snapshot.current().orElseThrow().position();
        return new EvidenceRecord(snapshot.player(), id, version, timestamp, snapshot.tickHealth().tick(),
                snapshot.lastSequence(), result, position, observed, legal, residual,
                snapshot.uncertainty().score(), snapshot.uncertainty().reasons(), trustedActions,
                snapshot.uncertainty().qualitativePingMillis(), snapshot.uncertainty().jitterMillis(),
                snapshot.tickHealth().lastTickMillis(), context.annihilationClass(), context.phase(), explanation);
    }
}
