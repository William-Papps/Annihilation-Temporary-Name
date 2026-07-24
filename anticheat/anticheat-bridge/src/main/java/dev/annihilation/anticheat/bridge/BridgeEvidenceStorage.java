package dev.annihilation.anticheat.bridge;

import dev.annihilation.anticheat.common.evidence.ShadowEvidence;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

final class BridgeEvidenceStorage implements AutoCloseable {
    private final Path directory;
    private final String bridgeVersion;
    private final Logger logger;
    private final ThreadPoolExecutor writer;
    private final BridgeEvidenceJsonCodec codec = new BridgeEvidenceJsonCodec();
    private final AtomicLong stored = new AtomicLong();
    private final AtomicLong dropped = new AtomicLong();

    BridgeEvidenceStorage(Path dataDirectory, int queueCapacity, int retentionHours,
                          String bridgeVersion, Logger logger) {
        directory = dataDirectory.resolve("evidence");
        this.bridgeVersion = bridgeVersion;
        this.logger = logger;
        writer = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(queueCapacity), runnable -> {
                    Thread thread = new Thread(runnable, "annihilation-ac-evidence");
                    thread.setDaemon(true);
                    return thread;
                }, (task, executor) -> dropped.incrementAndGet());
        submit(() -> {
            Files.createDirectories(directory);
            removeExpired(Duration.ofHours(retentionHours));
        });
    }

    void store(ShadowEvidence evidence) {
        submit(() -> {
            writeAtomically(directory.resolve(evidence.id().value() + ".json"),
                    codec.encode(evidence, bridgeVersion));
            stored.incrementAndGet();
        });
    }

    Snapshot snapshot() {
        return new Snapshot(stored.get(), dropped.get(), writer.getQueue().size());
    }

    private void submit(IoTask task) {
        writer.execute(() -> {
            try {
                task.run();
            } catch (IOException exception) {
                logger.log(Level.WARNING, "Could not persist anticheat evidence", exception);
            }
        });
    }

    private static void writeAtomically(Path destination, String content) throws IOException {
        Files.createDirectories(destination.getParent());
        Path temporary = destination.resolveSibling(destination.getFileName() + ".tmp");
        Files.writeString(temporary, content, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE);
        try {
            Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
            Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void removeExpired(Duration retention) throws IOException {
        if (!Files.isDirectory(directory)) {
            return;
        }
        Instant cutoff = Instant.now().minus(retention);
        try (var files = Files.list(directory)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                if (Files.getLastModifiedTime(file).toInstant().isBefore(cutoff)) {
                    Files.deleteIfExists(file);
                }
            }
        }
    }

    @Override
    public void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(3L, TimeUnit.SECONDS)) {
                writer.shutdownNow();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            writer.shutdownNow();
        }
    }

    record Snapshot(long stored, long dropped, int queued) {
    }

    @FunctionalInterface
    private interface IoTask {
        void run() throws IOException;
    }
}
