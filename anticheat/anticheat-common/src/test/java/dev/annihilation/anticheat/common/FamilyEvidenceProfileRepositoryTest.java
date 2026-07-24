package dev.annihilation.anticheat.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.EvidenceFamily;
import dev.annihilation.anticheat.common.evidence.EvidencePolicy;
import dev.annihilation.anticheat.common.evidence.FamilyEvidenceProfileRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FamilyEvidenceProfileRepositoryTest {
    @Test
    void familiesTrackIndependentCountsRepetitionConsistencyAndDecay() {
        PlayerKey player = new PlayerKey(new UUID(0L, 7L));
        FamilyEvidenceProfileRepository repository = new FamilyEvidenceProfileRepository(
                new EvidencePolicy(Duration.ofSeconds(10), 3.0D, 6.0D, 10.0D));
        Instant start = Instant.EPOCH.plusSeconds(1);
        repository.observe(player, EvidenceFamily.MOVEMENT, "movement", CheckResult.INCONCLUSIVE,
                start, 0.0D, 0.8D);
        repository.observe(player, EvidenceFamily.COMBAT, "reach", CheckResult.SUSPICIOUS,
                start, 1.0D, 0.0D);
        var repeated = repository.observe(player, EvidenceFamily.COMBAT, "reach", CheckResult.SUSPICIOUS,
                start.plusSeconds(1), 1.0D, 0.0D);
        assertEquals(2, repeated.observationCount());
        assertEquals(2, repeated.repetition());
        assertEquals(1.0D, repeated.recentPatternConsistency());
        var profiles = repository.profiles(player, start.plusSeconds(21));
        assertEquals(2, profiles.size());
        var movement = profiles.stream().filter(value -> value.family() == EvidenceFamily.MOVEMENT)
                .findFirst().orElseThrow();
        assertEquals(1, movement.inconclusiveCount());
        assertTrue(profiles.stream().filter(value -> value.family() == EvidenceFamily.COMBAT)
                .findFirst().orElseThrow().decayingEvidence() < repeated.decayingEvidence());
    }
}
