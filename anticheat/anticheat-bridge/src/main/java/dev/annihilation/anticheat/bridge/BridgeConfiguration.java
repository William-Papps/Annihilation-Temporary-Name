package dev.annihilation.anticheat.bridge;

import dev.annihilation.anticheat.common.evidence.EvidenceSeverity;
import java.time.Duration;
import java.util.Objects;
import java.util.Set;

record BridgeConfiguration(
        int flagQueueCapacity,
        int maximumDrainPerTick,
        Set<String> allowlist,
        EvidenceSettings evidence,
        StaffAlertSettings staffAlerts,
        DiscordSettings discord,
        PreventionSettings prevention,
        PermissionSettings permissions) {

    BridgeConfiguration {
        if (flagQueueCapacity < 16 || flagQueueCapacity > 65_536
                || maximumDrainPerTick < 1 || maximumDrainPerTick > flagQueueCapacity) {
            throw new IllegalArgumentException("invalid flag queue settings");
        }
        allowlist = Set.copyOf(Objects.requireNonNull(allowlist, "allowlist"));
        if (!allowlist.equals(Set.of("simulation", "reach", "fastbreak"))) {
            throw new IllegalArgumentException(
                    "this milestone requires the exact Simulation, Reach, and FastBreak allowlist");
        }
        Objects.requireNonNull(evidence, "evidence");
        Objects.requireNonNull(staffAlerts, "staffAlerts");
        Objects.requireNonNull(discord, "discord");
        Objects.requireNonNull(prevention, "prevention");
        Objects.requireNonNull(permissions, "permissions");
    }

    record EvidenceSettings(
            int perPlayerCapacity,
            int persistenceQueueCapacity,
            int retentionHours,
            Duration halfLife,
            double mediumScore,
            double highScore,
            double criticalScore) {
        EvidenceSettings {
            Objects.requireNonNull(halfLife, "halfLife");
            if (perPlayerCapacity < 16 || perPlayerCapacity > 10_000
                    || persistenceQueueCapacity < 16 || persistenceQueueCapacity > 100_000
                    || retentionHours < 1 || retentionHours > 8_760
                    || halfLife.isNegative() || halfLife.isZero()
                    || mediumScore <= 0.0D || highScore <= mediumScore
                    || criticalScore <= highScore) {
                throw new IllegalArgumentException("invalid evidence settings");
            }
        }
    }

    record StaffAlertSettings(
            boolean enabled,
            EvidenceSeverity minimumSeverity,
            Duration duplicateWindow,
            Duration playerCooldown,
            Duration checkCooldown,
            boolean verboseDefault) {
        StaffAlertSettings {
            Objects.requireNonNull(minimumSeverity, "minimumSeverity");
            duration(duplicateWindow, "duplicateWindow");
            duration(playerCooldown, "playerCooldown");
            duration(checkCooldown, "checkCooldown");
        }
    }

    record DiscordSettings(
            boolean enabled,
            String channelId,
            EvidenceSeverity minimumSeverity,
            double movementMinimumScore,
            int queueCapacity,
            int maximumPerMinute,
            boolean mentionRoleEnabled,
            String mentionRoleId,
            String feedHost,
            int feedPort,
            String feedSecret,
            String feedSecretFile) {
        DiscordSettings {
            // The separately deployed bot may provide DISCORD_ANTICHEAT_CHANNEL_ID.
            channelId = snowflake(channelId, "channelId", false);
            Objects.requireNonNull(minimumSeverity, "minimumSeverity");
            mentionRoleId = snowflake(mentionRoleId, "mentionRoleId", mentionRoleEnabled);
            feedHost = Objects.requireNonNull(feedHost, "feedHost").trim();
            feedSecret = text(feedSecret, "feedSecret", 256);
            feedSecretFile = text(feedSecretFile, "feedSecretFile", 128);
            if (!"127.0.0.1".equals(feedHost)
                    || !Double.isFinite(movementMinimumScore)
                    || movementMinimumScore < 1.0D
                    || movementMinimumScore > 1_000.0D
                    || queueCapacity < 1 || queueCapacity > 100_000
                    || maximumPerMinute < 1 || maximumPerMinute > 300
                    || feedPort < 1_024 || feedPort > 65_535) {
                throw new IllegalArgumentException("invalid Discord feed settings");
            }
        }
    }

    record PreventionSettings(boolean reach, boolean fastBreak) {
        boolean enabled(DetectionFamily family) {
            return switch (family) {
                case MOVEMENT -> false;
                case REACH -> reach;
                case FAST_BREAK -> fastBreak;
            };
        }
    }

    record PermissionSettings(String alerts, String verbose, String inspect, String admin) {
        PermissionSettings {
            alerts = permission(alerts, "alerts");
            verbose = permission(verbose, "verbose");
            inspect = permission(inspect, "inspect");
            admin = permission(admin, "admin");
        }
    }

    private static void duration(Duration duration, String name) {
        Objects.requireNonNull(duration, name);
        if (duration.isNegative() || duration.compareTo(Duration.ofHours(1)) > 0) {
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
        if (!required && checked.isEmpty()) {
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
