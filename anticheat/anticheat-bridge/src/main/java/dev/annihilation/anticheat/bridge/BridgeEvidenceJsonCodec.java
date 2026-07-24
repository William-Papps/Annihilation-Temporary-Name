package dev.annihilation.anticheat.bridge;

import dev.annihilation.anticheat.common.evidence.ShadowEvidence;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

final class BridgeEvidenceJsonCodec {
    String encode(ShadowEvidence evidence, String bridgeVersion) {
        var finding = evidence.finding();
        var context = evidence.context();
        return "{" +
                field("schema", "annihilation-grim-observation-v1") + "," +
                field("eventId", evidence.id().value()) + "," +
                field("timestamp", finding.timestamp().toString()) + "," +
                field("player", context.playerName()) + "," +
                field("uuid", finding.player().uuid().toString()) + "," +
                field("family", evidence.family().name()) + "," +
                field("check", finding.checkId()) + "," +
                field("engine", evidence.engineName()) + "," +
                field("engineVersion", evidence.engineVersion()) + "," +
                field("bridgeVersion", bridgeVersion) + "," +
                field("mode", "OBSERVE") + "," +
                field("severity", evidence.severity().name()) + "," +
                number("confidence", evidence.confidence()) + "," +
                number("violationLevel", evidence.violationLevel()) + "," +
                number("evidenceCount", evidence.evidenceCount()) + "," +
                number("reportedEngineViolation", finding.observed()
                        .getOrDefault("reportedEngineViolation", 0.0D)) + "," +
                number("pingMillis", finding.qualitativePingMillis()) + "," +
                number("tickMillis", finding.tickDurationMillis()) + "," +
                field("world", finding.position().world().value()) + "," +
                number("x", finding.position().x()) + "," +
                number("y", finding.position().y()) + "," +
                number("z", finding.position().z()) + "," +
                field("class", context.annihilationClass()) + "," +
                field("team", context.team()) + "," +
                field("phase", context.phase()) + "," +
                field("match", context.match()) + "," +
                field("map", context.map()) + "," +
                array("trustedActions", finding.trustedActions()) + "," +
                field("verbose", evidence.rawVerbose()) + "," +
                field("explanation", finding.explanation()) +
                "}";
    }

    private static String field(String name, String value) {
        return quote(name) + ":" + quote(value);
    }

    private static String number(String name, Number value) {
        return quote(name) + ":" + String.format(Locale.ROOT, "%s", value);
    }

    private static String array(String name, Collection<String> values) {
        StringJoiner joiner = new StringJoiner(",", "[", "]");
        values.forEach(value -> joiner.add(quote(value)));
        return quote(name) + ":" + joiner;
    }

    static String object(Map<String, String> values) {
        StringJoiner joiner = new StringJoiner(",", "{", "}");
        values.forEach((key, value) -> joiner.add(field(key, value)));
        return joiner.toString();
    }

    static String quote(String value) {
        String checked = value == null ? "" : value;
        StringBuilder escaped = new StringBuilder(checked.length() + 8).append('"');
        for (int index = 0; index < checked.length(); index++) {
            char character = checked.charAt(index);
            switch (character) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (character < 0x20) {
                        escaped.append(String.format(Locale.ROOT, "\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
                }
            }
        }
        return escaped.append('"').toString();
    }
}
