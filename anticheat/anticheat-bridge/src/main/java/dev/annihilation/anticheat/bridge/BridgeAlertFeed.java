package dev.annihilation.anticheat.bridge;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.annihilation.anticheat.common.alert.BoundedAlertOutbox;
import dev.annihilation.anticheat.common.alert.PublishedAlertEvent;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

final class BridgeAlertFeed implements AutoCloseable {
    private final Supplier<BridgeConfiguration> configuration;
    private final BoundedAlertOutbox outbox;
    private final Supplier<HealthSnapshot> health;
    private final Logger logger;
    private final String instanceId = UUID.randomUUID().toString();
    private final AtomicLong currentMinute = new AtomicLong(-1L);
    private final AtomicInteger deliveredThisMinute = new AtomicInteger();
    private HttpServer server;
    private ExecutorService executor;

    BridgeAlertFeed(Supplier<BridgeConfiguration> configuration,
                    BoundedAlertOutbox outbox,
                    Supplier<HealthSnapshot> health,
                    Logger logger) {
        this.configuration = configuration;
        this.outbox = outbox;
        this.health = health;
        this.logger = logger;
    }

    void start() {
        BridgeConfiguration.DiscordSettings settings = configuration.get().discord();
        if (!settings.enabled()) {
            return;
        }
        try {
            server = HttpServer.create(
                    new InetSocketAddress(settings.feedHost(), settings.feedPort()), 0);
            server.createContext("/health", this::health);
            server.createContext("/events", this::events);
            executor = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "annihilation-ac-feed");
                thread.setDaemon(true);
                return thread;
            });
            server.setExecutor(executor);
            server.start();
            logger.info("Authenticated anticheat feed listening on 127.0.0.1:"
                    + settings.feedPort());
        } catch (IOException exception) {
            logger.log(Level.WARNING,
                    "Discord feed unavailable; local evidence and staff alerts remain active",
                    exception);
        }
    }

    private void health(HttpExchange exchange) throws IOException {
        if (!authorized(exchange)) {
            return;
        }
        HealthSnapshot snapshot = health.get();
        String payload = "{"
                + number("queued", outbox.size()) + ","
                + number("outboxDropped", outbox.dropped()) + ","
                + number("ingressDropped", snapshot.ingressDropped()) + ","
                + number("storageDropped", snapshot.storageDropped()) + ","
                + field("status", "ok") + "}";
        respond(exchange, 200, payload);
    }

    private void events(HttpExchange exchange) throws IOException {
        if (!authorized(exchange)) {
            return;
        }
        if (!"GET".equals(exchange.getRequestMethod())) {
            respond(exchange, 405, "{\"error\":\"method_not_allowed\"}");
            return;
        }
        long after = Math.max(0L, parameter(exchange.getRequestURI(), "after", 0L));
        int requested = (int) Math.max(1L,
                Math.min(100L, parameter(exchange.getRequestURI(), "limit", 25L)));
        int allowance = allowance(configuration.get().discord().maximumPerMinute());
        List<PublishedAlertEvent> events = allowance == 0
                ? List.of() : outbox.after(after, Math.min(requested, allowance));
        deliveredThisMinute.addAndGet(events.size());
        String payload = events.stream().map(this::json)
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
        respond(exchange, 200, payload);
    }

    private int allowance(int maximum) {
        long minute = Instant.now().getEpochSecond() / 60L;
        long previous = currentMinute.getAndSet(minute);
        if (previous != minute) {
            deliveredThisMinute.set(0);
        }
        return Math.max(0, maximum - deliveredThisMinute.get());
    }

    private boolean authorized(HttpExchange exchange) throws IOException {
        String supplied = exchange.getRequestHeaders().getFirst("X-API-Key");
        String expected = configuration.get().discord().feedSecret();
        boolean valid = supplied != null && MessageDigest.isEqual(
                supplied.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8));
        if (!valid) {
            respond(exchange, 401, "{\"error\":\"unauthorized\"}");
        }
        return valid;
    }

    private String json(PublishedAlertEvent published) {
        var event = published.event();
        var evidence = event.evidence();
        var finding = evidence.finding();
        var settings = configuration.get().discord();
        return "{"
                + number("sequence", published.sequence()) + ","
                + field("channelId", settings.channelId()) + ","
                + field("mode", "OBSERVE") + ","
                + field("eventId", evidence.id().value()) + ","
                + field("evidenceId", evidence.id().value()) + ","
                + field("timestamp", event.emittedAt().toString()) + ","
                + field("player", evidence.context().playerName()) + ","
                + field("uuid", finding.player().uuid().toString()) + ","
                + field("family", evidence.family().name()) + ","
                + field("check", StaffAlertPublisher.friendlyCheck(finding.checkId())) + ","
                + field("engine", evidence.engineName()) + ","
                + field("engineVersion", evidence.engineVersion()) + ","
                + field("severity", evidence.severity().name()) + ","
                + number("confidence", evidence.confidence()) + ","
                + number("violationLevel", evidence.violationLevel()) + ","
                + number("evidenceCount", evidence.evidenceCount()) + ","
                + number("additionalTriggers", event.additionalTriggers()) + ","
                + number("pingMillis", finding.qualitativePingMillis()) + ","
                + number("tickMillis", finding.tickDurationMillis()) + ","
                + field("class", evidence.context().annihilationClass()) + ","
                + field("team", evidence.context().team()) + ","
                + field("phase", evidence.context().phase()) + ","
                + field("match", evidence.context().match()) + ","
                + field("map", evidence.context().map()) + ","
                + field("world", finding.position().world().value()) + ","
                + number("x", finding.position().x()) + ","
                + number("y", finding.position().y()) + ","
                + number("z", finding.position().z()) + ","
                + field("trustedActions", finding.trustedActions().toString()) + ","
                + field("verbose", evidence.rawVerbose()) + ","
                + field("explanation", finding.explanation()) + ","
                + "\"mentionRoleEnabled\":" + settings.mentionRoleEnabled() + ","
                + field("mentionRoleId", settings.mentionRoleId()) + "}";
    }

    private static long parameter(URI uri, String name, long fallback) {
        String query = uri.getRawQuery();
        if (query == null) {
            return fallback;
        }
        for (String part : query.split("&")) {
            String[] pair = part.split("=", 2);
            if (pair.length == 2 && pair[0].equals(name)) {
                try {
                    return Long.parseLong(pair[1]);
                } catch (NumberFormatException ignored) {
                    return fallback;
                }
            }
        }
        return fallback;
    }

    private static String field(String name, String value) {
        return BridgeEvidenceJsonCodec.quote(name) + ":"
                + BridgeEvidenceJsonCodec.quote(value);
    }

    private static String number(String name, Number value) {
        return BridgeEvidenceJsonCodec.quote(name) + ":"
                + String.format(Locale.ROOT, "%s", value);
    }

    private void respond(HttpExchange exchange, int status, String body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Feed-Instance", instanceId);
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    @Override
    public void close() {
        if (server != null) {
            server.stop(0);
        }
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    record HealthSnapshot(long ingressDropped, long storageDropped) {
    }
}
