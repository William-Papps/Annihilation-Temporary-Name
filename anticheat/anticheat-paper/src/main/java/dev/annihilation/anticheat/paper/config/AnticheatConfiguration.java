package dev.annihilation.anticheat.paper.config;

import dev.annihilation.anticheat.common.evidence.EvidenceSeverity;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

public record AnticheatConfiguration(boolean developmentMode, Mode mode, int mailboxCapacity,
                                     int maximumDrainPerTick, boolean replayRecording,
                                     boolean punishmentsEnabled, EvidenceSettings evidence,
                                     AlertSettings alerts, DiscordSettings discord,
                                     CheckSettings checks, PermissionSettings permissions,
                                     MessageSettings messages) {
    public AnticheatConfiguration {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(evidence, "evidence");
        Objects.requireNonNull(alerts, "alerts");
        Objects.requireNonNull(discord, "discord");
        Objects.requireNonNull(checks, "checks");
        Objects.requireNonNull(permissions, "permissions");
        Objects.requireNonNull(messages, "messages");
        if (mailboxCapacity < 64 || mailboxCapacity > 65_536) {
            throw new IllegalArgumentException("packet-mailbox-capacity must be in [64, 65536]");
        }
        if (maximumDrainPerTick < 16 || maximumDrainPerTick > mailboxCapacity) {
            throw new IllegalArgumentException("maximum-drain-per-tick must be in [16, mailbox capacity]");
        }
        if (!developmentMode || mode != Mode.SHADOW || punishmentsEnabled) {
            throw new IllegalArgumentException("this milestone requires SHADOW mode and disabled punishments");
        }
    }

    public enum Mode {
        SHADOW
    }

    public record EvidenceSettings(int perPlayerCapacity, int persistenceQueueCapacity,
                                   int retentionHours, Duration halfLife, double mediumScore,
                                   double highScore, double criticalScore) {
        public EvidenceSettings {
            Objects.requireNonNull(halfLife, "halfLife");
            if (perPlayerCapacity < 16 || perPlayerCapacity > 10_000
                    || persistenceQueueCapacity < 16 || persistenceQueueCapacity > 100_000
                    || retentionHours < 1 || retentionHours > 24 * 365
                    || halfLife.isZero() || halfLife.isNegative()
                    || mediumScore <= 0.0D || highScore <= mediumScore || criticalScore <= highScore) {
                throw new IllegalArgumentException("invalid evidence settings");
            }
        }
    }

    public record AlertSettings(boolean enabled, boolean verboseDefault, boolean includeExperimental,
                                EvidenceSeverity minimumSeverity,
                                Duration duplicateWindow, Duration playerCooldown,
                                Duration checkCooldown, String conciseFormat,
                                Map<EvidenceSeverity, String> colours) {
        public AlertSettings {
            Objects.requireNonNull(minimumSeverity, "minimumSeverity");
            duration(duplicateWindow, "duplicateWindow");
            duration(playerCooldown, "playerCooldown");
            duration(checkCooldown, "checkCooldown");
            conciseFormat = text(conciseFormat, "conciseFormat", 512);
            colours = Map.copyOf(Objects.requireNonNull(colours, "colours"));
            for (EvidenceSeverity severity : EvidenceSeverity.values()) {
                text(colours.get(severity), "colour." + severity, 32);
            }
        }
    }

    public record DiscordSettings(boolean enabled, boolean anticheatEnabled, boolean includeExperimental,
                                  String channelId,
                                  EvidenceSeverity minimumSeverity, boolean mentionRoleEnabled,
                                  String mentionRoleId, int queueCapacity, int maximumPerMinute,
                                  String feedHost, int feedPort, String feedApiKey) {
        public DiscordSettings {
            channelId = snowflake(channelId, "channelId", true);
            Objects.requireNonNull(minimumSeverity, "minimumSeverity");
            mentionRoleId = snowflake(mentionRoleId, "mentionRoleId", false);
            feedHost = text(feedHost, "feedHost", 128);
            feedApiKey = text(feedApiKey, "feedApiKey", 128);
            if (mentionRoleEnabled && mentionRoleId.isEmpty()
                    || queueCapacity < 1 || queueCapacity > 100_000
                    || maximumPerMinute < 1 || maximumPerMinute > 300
                    || feedPort < 1_024 || feedPort > 65_535) {
                throw new IllegalArgumentException("invalid Discord/event-feed settings");
            }
        }
    }

    public record CheckSettings(boolean movementPrediction, boolean timer, boolean velocity,
                                boolean invalidGround, boolean impossiblePackets,
                                boolean reach, boolean mining) {
    }

    public record PermissionSettings(String alerts, String verbose, String inspect,
                                     String replay, String admin) {
        public PermissionSettings {
            alerts = permission(alerts, "alerts");
            verbose = permission(verbose, "verbose");
            inspect = permission(inspect, "inspect");
            replay = permission(replay, "replay");
            admin = permission(admin, "admin");
        }
    }

    public record MessageSettings(String prefix, String noPermission, String alertFormat) {
        public MessageSettings {
            prefix = text(prefix, "prefix", 256);
            noPermission = text(noPermission, "noPermission", 256);
            alertFormat = text(alertFormat, "alertFormat", 512);
        }
    }

    private static void duration(Duration value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isNegative() || value.compareTo(Duration.ofHours(1)) > 0) {
            throw new IllegalArgumentException(name + " must be in [0, 1 hour]");
        }
    }

    private static String permission(String value, String name) {
        String checked = text(value, name, 128);
        if (!checked.matches("[a-z0-9._-]+")) {
            throw new IllegalArgumentException(name + " is not a valid permission node");
        }
        return checked;
    }

    private static String snowflake(String value, String name, boolean required) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty() && !required) {
            return checked;
        }
        if (!checked.matches("[0-9]{15,22}")) {
            throw new IllegalArgumentException(name + " must be a Discord snowflake");
        }
        return checked;
    }

    private static String text(String value, String name, int maximum) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty() || checked.length() > maximum) {
            throw new IllegalArgumentException(name + " must contain 1-" + maximum + " characters");
        }
        return checked;
    }
}
