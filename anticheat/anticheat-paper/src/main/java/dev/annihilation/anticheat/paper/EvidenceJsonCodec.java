package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.common.evidence.ShadowEvidence;
import java.util.Map;
import java.util.StringJoiner;

final class EvidenceJsonCodec {
    String encode(ShadowEvidence evidence) {
        var finding = evidence.finding();
        var context = evidence.context();
        return "{" +
                field("schema", "annihilation-shadow-evidence-v1") + "," +
                field("evidenceId", evidence.id().value()) + "," +
                field("replayId", evidence.replayId().value()) + "," +
                field("player", context.playerName()) + "," +
                field("uuid", finding.player().uuid().toString()) + "," +
                field("timestamp", finding.timestamp().toString()) + "," +
                field("check", finding.checkId()) + "," +
                number("checkVersion", finding.checkVersion()) + "," +
                field("maturity", evidence.maturity().name()) + "," +
                field("family", evidence.family().name()) + "," +
                field("result", finding.result().name()) + "," +
                field("severity", evidence.severity().name()) + "," +
                number("confidence", evidence.confidence()) + "," +
                number("violationLevel", evidence.violationLevel()) + "," +
                number("evidenceScore", evidence.evidenceScore()) + "," +
                number("evidenceCount", evidence.evidenceCount()) + "," +
                number("residual", finding.residual()) + "," +
                number("uncertainty", finding.uncertainty()) + "," +
                number("packetSequence", finding.packetSequence()) + "," +
                number("serverTick", finding.serverTick()) + "," +
                number("pingMillis", finding.qualitativePingMillis()) + "," +
                number("jitterMillis", finding.jitterMillis()) + "," +
                number("tickMillis", finding.tickDurationMillis()) + "," +
                field("class", context.annihilationClass()) + "," +
                field("team", context.team()) + "," +
                field("phase", context.phase()) + "," +
                field("match", context.match()) + "," +
                field("world", finding.position().world().value()) + "," +
                number("x", finding.position().x()) + "," + number("y", finding.position().y()) + "," +
                number("z", finding.position().z()) + "," +
                field("velocityState", evidence.velocityState()) + "," +
                field("teleportState", evidence.teleportState()) + "," +
                field("explanation", finding.explanation()) + "," +
                object("observed", finding.observed()) + "," + object("legalEnvelope", finding.legalEnvelope()) +
                "}";
    }

    private static String field(String name, String value) {
        return quote(name) + ":" + quote(value);
    }

    private static String number(String name, Number value) {
        return quote(name) + ":" + value;
    }

    private static String object(String name, Map<String, Double> values) {
        StringJoiner joiner = new StringJoiner(",", "{", "}");
        values.forEach((key, value) -> joiner.add(quote(key) + ":" + value));
        return quote(name) + ":" + joiner;
    }

    private static String quote(String value) {
        StringBuilder escaped = new StringBuilder(value.length() + 8).append('"');
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (character < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
                }
            }
        }
        return escaped.append('"').toString();
    }
}
