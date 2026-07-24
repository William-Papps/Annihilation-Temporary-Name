package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.common.evidence.ReplayId;
import dev.annihilation.anticheat.common.evidence.ShadowEvidence;
import dev.annihilation.anticheat.replay.ReplayCodec;
import dev.annihilation.anticheat.replay.ReplayTrace;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Local storage is authoritative; all writes are bounded and happen away from the server thread. */
final class ShadowStorageService implements AutoCloseable {
    private final Path evidenceDirectory;
    private final Path replayDirectory;
    private final Logger logger;
    private final ThreadPoolExecutor writer;
    private final EvidenceJsonCodec evidenceCodec = new EvidenceJsonCodec();
    private final ReplayCodec replayCodec = new ReplayCodec();
    private final AtomicLong dropped = new AtomicLong();

    ShadowStorageService(Path dataDirectory, int queueCapacity, int retentionHours, Logger logger) {
        this.evidenceDirectory = dataDirectory.resolve("evidence");
        this.replayDirectory = dataDirectory.resolve("replays");
        this.logger = logger;
        this.writer = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(queueCapacity), runnable -> {
                    Thread thread = new Thread(runnable, "annihilation-ac-storage");
                    thread.setDaemon(true);
                    return thread;
                }, (task, executor) -> dropped.incrementAndGet());
        submit(() -> {
            Files.createDirectories(evidenceDirectory);
            Files.createDirectories(replayDirectory);
            removeExpired(evidenceDirectory, Duration.ofHours(retentionHours));
            removeExpired(replayDirectory, Duration.ofHours(retentionHours));
        });
    }

    void store(ShadowEvidence evidence, Optional<ReplayTrace> replay) {
        submit(() -> {
            writeAtomically(evidenceDirectory.resolve(evidence.id().value() + ".json"),
                    evidenceCodec.encode(evidence));
            if (replay.isPresent()) {
                writeAtomically(replayDirectory.resolve(evidence.replayId().value() + ".aac"),
                        replayCodec.encode(replay.orElseThrow()));
            }
        });
    }

    void storeDiagnostic(String fileName, String content) {
        if (!fileName.matches("[A-Za-z0-9._-]{1,128}")) {
            throw new IllegalArgumentException("invalid diagnostic file name");
        }
        submit(() -> writeAtomically(evidenceDirectory.getParent().resolve("calibration").resolve(fileName), content));
    }

    Optional<Path> replayPath(ReplayId replayId) {
        Path path = replayDirectory.resolve(replayId.value() + ".aac");
        return Files.isRegularFile(path) ? Optional.of(path) : Optional.empty();
    }

    long droppedWrites() {
        return dropped.get();
    }

    int queuedWrites() {
        return writer.getQueue().size();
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
        Files.writeString(temporary, content, StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        try {
            Files.move(temporary, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
            Files.move(temporary, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void removeExpired(Path directory, Duration retention) throws IOException {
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
            if (!writer.awaitTermination(3, TimeUnit.SECONDS)) {
                writer.shutdownNow();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            writer.shutdownNow();
        }
    }

    @FunctionalInterface
    private interface IoTask {
        void run() throws IOException;
    }
}
