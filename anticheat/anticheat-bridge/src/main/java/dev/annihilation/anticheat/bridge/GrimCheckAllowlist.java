package dev.annihilation.anticheat.bridge;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

final class GrimCheckAllowlist {
    private static final Set<String> EXACT = Set.of("simulation", "reach", "fastbreak");

    private GrimCheckAllowlist() {
    }

    static Optional<DetectionFamily> family(String checkName) {
        if (checkName == null) {
            return Optional.empty();
        }
        return switch (checkName.trim().toLowerCase(Locale.ROOT)) {
            case "simulation" -> Optional.of(DetectionFamily.MOVEMENT);
            case "reach" -> Optional.of(DetectionFamily.REACH);
            case "fastbreak" -> Optional.of(DetectionFamily.FAST_BREAK);
            default -> Optional.empty();
        };
    }

    static Set<String> exactNames() {
        return EXACT;
    }
}
