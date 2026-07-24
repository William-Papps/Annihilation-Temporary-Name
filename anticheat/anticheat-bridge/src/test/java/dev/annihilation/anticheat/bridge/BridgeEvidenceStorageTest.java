package dev.annihilation.anticheat.bridge;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BridgeEvidenceStorageTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void persistsStructuredEvidenceWithTheSharedIdAndMap() throws Exception {
        var evidence = BridgeAlertFeedTest.evidence();
        try (BridgeEvidenceStorage storage = new BridgeEvidenceStorage(
                temporaryDirectory, 8, 24, "0.1.0-test",
                Logger.getLogger("BridgeEvidenceStorageTest"))) {
            storage.store(evidence);
        }

        Path destination = temporaryDirectory.resolve("evidence")
                .resolve(evidence.id().value() + ".json");
        String json = Files.readString(destination);
        assertTrue(json.contains("\"eventId\":\"" + evidence.id().value() + "\""));
        assertTrue(json.contains("\"map\":\"coastal\""));
        assertTrue(json.contains("\"mode\":\"OBSERVE\""));
        assertTrue(json.contains("\"engine\":\"GrimAC\""));
    }
}
