package dev.annihilation.anticheat.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.alert.AlertEvent;
import dev.annihilation.anticheat.common.alert.BoundedAlertOutbox;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.CheckMaturity;
import dev.annihilation.anticheat.common.evidence.EvidenceAccumulator;
import dev.annihilation.anticheat.common.evidence.EvidenceFamily;
import dev.annihilation.anticheat.common.evidence.EvidencePolicy;
import dev.annihilation.anticheat.common.evidence.EvidenceRecord;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.evidence.ReplayId;
import dev.annihilation.anticheat.common.evidence.ShadowEvidence;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class BridgeAlertFeedTest {
    private static final String SECRET = "01234567890123456789012345678901";

    @Test
    void rejectsMissingSecretAndPublishesTheSameEvidenceId() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        BridgeConfiguration configuration = configuration(port);
        BoundedAlertOutbox outbox = new BoundedAlertOutbox(8);
        ShadowEvidence evidence = evidence();
        outbox.publish(new AlertEvent(evidence, 0L, Instant.now()));
        try (BridgeAlertFeed feed = new BridgeAlertFeed(
                () -> configuration,
                outbox,
                () -> new BridgeAlertFeed.HealthSnapshot(0L, 0L),
                Logger.getLogger("BridgeAlertFeedTest"))) {
            feed.start();
            HttpClient client = HttpClient.newHttpClient();
            URI uri = URI.create("http://127.0.0.1:" + port + "/events?after=0&limit=10");
            HttpResponse<String> denied = client.send(
                    HttpRequest.newBuilder(uri).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(401, denied.statusCode());

            HttpResponse<String> accepted = client.send(
                    HttpRequest.newBuilder(uri)
                            .header("X-API-Key", SECRET)
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, accepted.statusCode());
            assertTrue(accepted.body().contains(
                    "\"eventId\":\"" + evidence.id().value() + "\""));
            assertTrue(accepted.body().contains(
                    "\"evidenceId\":\"" + evidence.id().value() + "\""));
            assertTrue(accepted.body().contains("\"map\":\"coastal\""));
        }
    }

    private static BridgeConfiguration configuration(int port) {
        return new BridgeConfiguration(
                64,
                32,
                Set.of("simulation", "reach", "fastbreak"),
                new BridgeConfiguration.EvidenceSettings(
                        32, 32, 24, Duration.ofMinutes(10),
                        8.0D, 18.0D, 35.0D),
                new BridgeConfiguration.StaffAlertSettings(
                        true, dev.annihilation.anticheat.common.evidence.EvidenceSeverity.LOW,
                        Duration.ZERO, Duration.ZERO, Duration.ZERO, false),
                new BridgeConfiguration.DiscordSettings(
                        true, "1526791242560569357",
                        dev.annihilation.anticheat.common.evidence.EvidenceSeverity.LOW,
                        16.0D, 8, 60, false, "", "127.0.0.1", port, SECRET,
                        "feed-secret.key"),
                new BridgeConfiguration.PreventionSettings(true, true),
                new BridgeConfiguration.PermissionSettings(
                        "ac.alerts", "ac.verbose", "ac.inspect", "ac.admin"));
    }

    static ShadowEvidence evidence() {
        UUID uuid = UUID.fromString("00000000-0000-0000-0000-000000000001");
        EvidenceRecord record = new EvidenceRecord(
                new PlayerKey(uuid),
                "grim_reach",
                1,
                Instant.EPOCH,
                1L,
                1L,
                CheckResult.INVALID,
                new WorldPosition(new WorldKey("minecraft:overworld"),
                        1.0D, 64.0D, 2.0D, 0.0F, 0.0F),
                Map.of("reportedEngineViolation", 1.0D),
                Map.of(),
                0.0D,
                0.0D,
                List.of(),
                List.of(),
                50,
                0.0D,
                50.0D,
                "civilian",
                "PHASE_1",
                "test evidence");
        EvidenceAccumulator accumulator =
                new EvidenceAccumulator(EvidencePolicy.conservative());
        return accumulator.accumulate(
                record,
                new PlayerContextSnapshot(
                        "Player", "civilian", "RED", "PHASE_1",
                        "match-1", "coastal", 1L),
                new ReplayId("R-0000000000000001"),
                CheckMaturity.EXPERIMENTAL,
                EvidenceFamily.COMBAT,
                "observation only",
                "packet modification disabled",
                "GrimAC",
                "2.3.73",
                "3.5 blocks");
    }
}
