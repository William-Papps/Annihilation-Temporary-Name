package dev.annihilation.anticheat.bridge;

import java.util.Locale;

final class GrimPreventionPolicy {
    private GrimPreventionPolicy() {
    }

    static boolean allowsNativeFlag(
            DetectionFamily family,
            BridgeConfiguration.PreventionSettings settings) {
        return settings.enabled(family);
    }

    static boolean allowsPacketModification(
            String checkName,
            BridgeConfiguration.PreventionSettings settings) {
        String normalized = checkName.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "reach" -> settings.reach();
            case "fastbreak" -> settings.fastBreak();
            default -> false;
        };
    }

    static String permissionId(String checkName) {
        return switch (checkName.trim().toLowerCase(Locale.ROOT)) {
            case "antikb", "antiknockback" -> "knockback";
            case "antiexplosion" -> "explosion";
            case "timer" -> "timera";
            default -> checkName.trim().toLowerCase(Locale.ROOT);
        };
    }
}
