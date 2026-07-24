package dev.annihilation.anticheat.paper;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.annihilation.anticheat.common.alert.BoundedAlertOutbox;
import dev.annihilation.anticheat.common.alert.PublishedAlertEvent;
import dev.annihilation.anticheat.paper.config.AnticheatConfiguration;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Authenticated localhost structured-event feed. It deliberately knows nothing about Discord libraries. */
final class AlertFeedServer implements AutoCloseable {
    private final Supplier<AnticheatConfiguration> configuration;
    private final BoundedAlertOutbox outbox;
    private final Logger logger;
    private final AtomicLong minute = new AtomicLong(-1L);
    private final AtomicInteger deliveredThisMinute = new AtomicInteger();
    private final String instanceId = java.util.UUID.randomUUID().toString();
    private HttpServer server;
    private ExecutorService executor;

    AlertFeedServer(Supplier<AnticheatConfiguration> configuration, BoundedAlertOutbox outbox, Logger logger) {
        this.configuration = configuration;
        this.outbox = outbox;
        this.logger = logger;
    }

    void start() {
        AnticheatConfiguration.DiscordSettings settings = configuration.get().discord();
        if (!settings.enabled() || !settings.anticheatEnabled()) return;
        try {
            server = HttpServer.create(new InetSocketAddress(settings.feedHost(), settings.feedPort()), 0);
            server.createContext("/health", this::health);
            server.createContext("/events", this::events);
            executor = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "annihilation-ac-event-feed");
                thread.setDaemon(true);
                return thread;
            });
            server.setExecutor(executor);
            server.start();
        } catch (IOException exception) {
            logger.log(Level.WARNING, "Anticheat event feed unavailable; local evidence and staff alerts remain active", exception);
        }
    }

    private void health(HttpExchange exchange) throws IOException {
        if (!authorized(exchange)) return;
        exchange.getResponseHeaders().set("X-Feed-Instance", instanceId);
        respond(exchange, 200, "{\"status\":\"ok\",\"queued\":" + outbox.size() + ",\"dropped\":" + outbox.dropped() + "}");
    }

    private void events(HttpExchange exchange) throws IOException {
        if (!authorized(exchange)) return;
        if (!"GET".equals(exchange.getRequestMethod())) {
            respond(exchange, 405, "{\"error\":\"method_not_allowed\"}");
            return;
        }
        long after = Math.max(0L, longParameter(exchange.getRequestURI(), "after", 0L));
        int requested = (int) Math.max(1L, Math.min(100L, longParameter(exchange.getRequestURI(), "limit", 25L)));
        int allowance = allowance(configuration.get().discord().maximumPerMinute());
        List<PublishedAlertEvent> events = allowance == 0 ? List.of() : outbox.after(after, Math.min(requested, allowance));
        deliveredThisMinute.addAndGet(events.size());
        String payload = events.stream().map(this::json).collect(java.util.stream.Collectors.joining(",", "[", "]"));
        exchange.getResponseHeaders().set("X-Feed-Instance", instanceId);
        respond(exchange, 200, payload);
    }

    private int allowance(int maximum) {
        long nowMinute = Instant.now().getEpochSecond() / 60L;
        long previous = minute.getAndSet(nowMinute);
        if (previous != nowMinute) deliveredThisMinute.set(0);
        return Math.max(0, maximum - deliveredThisMinute.get());
    }

    private boolean authorized(HttpExchange exchange) throws IOException {
        String supplied = exchange.getRequestHeaders().getFirst("X-API-Key");
        String expected = configuration.get().discord().feedApiKey();
        boolean valid = supplied != null && MessageDigest.isEqual(supplied.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8));
        if (!valid) respond(exchange, 401, "{\"error\":\"unauthorized\"}");
        return valid;
    }

    private String json(PublishedAlertEvent published) {
        var event = published.event();
        var evidence = event.evidence();
        var finding = evidence.finding();
        var discord = configuration.get().discord();
        return "{" + number("sequence", published.sequence()) + "," + field("channelId", discord.channelId()) + ","
                + field("severity", evidence.severity().name()) + "," + field("player", evidence.context().playerName()) + ","
                + field("maturity", evidence.maturity().name()) + "," + field("family", evidence.family().name()) + ","
                + field("uuid", finding.player().uuid().toString()) + "," + field("check", StaffAlertService.friendlyCheck(finding.checkId())) + ","
                + number("confidence", evidence.confidence()) + "," + number("violationLevel", evidence.violationLevel()) + ","
                + number("evidenceCount", evidence.evidenceCount()) + "," + number("additionalTriggers", event.additionalTriggers()) + ","
                + field("class", evidence.context().annihilationClass()) + "," + field("team", evidence.context().team()) + ","
                + field("phase", evidence.context().phase()) + "," + field("match", evidence.context().match()) + ","
                + field("world", finding.position().world().value()) + "," + number("x", finding.position().x()) + ","
                + number("y", finding.position().y()) + "," + number("z", finding.position().z()) + ","
                + number("pingMillis", finding.qualitativePingMillis()) + "," + number("tickMillis", finding.tickDurationMillis()) + ","
                + number("uncertainty", finding.uncertainty()) + "," + field("observed", finding.observed().toString()) + ","
                + field("legalBehaviorConsidered", finding.legalEnvelope().toString()) + ","
                + field("relevantModifiers", finding.trustedActions().toString()) + ","
                + field("timestamp", event.emittedAt().toString()) + "," + field("replayId", evidence.replayId().value()) + ","
                + field("evidenceId", evidence.id().value()) + "," + field("explanation", finding.explanation()) + ","
                + "\"mentionRoleEnabled\":" + discord.mentionRoleEnabled() + "," + field("mentionRoleId", discord.mentionRoleId()) + "}";
    }

    private static long longParameter(URI uri, String name, long fallback) {
        String query = uri.getRawQuery();
        if (query == null) return fallback;
        for (String part : query.split("&")) {
            String[] pair = part.split("=", 2);
            if (pair.length == 2 && pair[0].equals(name)) {
                try { return Long.parseLong(pair[1]); } catch (NumberFormatException ignored) { return fallback; }
            }
        }
        return fallback;
    }

    private static String field(String name, String value) { return quote(name) + ":" + quote(value); }
    private static String number(String name, Number value) { return quote(name) + ":" + value; }
    private static String quote(String value) {
        StringBuilder result = new StringBuilder(value.length() + 8).append('"');
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> result.append("\\\"");
                case '\\' -> result.append("\\\\");
                case '\n' -> result.append("\\n");
                case '\r' -> result.append("\\r");
                case '\t' -> result.append("\\t");
                default -> result.append(c < 0x20 ? String.format(Locale.ROOT, "\\u%04x", (int) c) : c);
            }
        }
        return result.append('"').toString();
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) { output.write(bytes); }
    }

    @Override
    public void close() {
        if (server != null) server.stop(0);
        if (executor != null) executor.shutdownNow();
    }
}
