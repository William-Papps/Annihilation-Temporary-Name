package dev.annihilation.anticheat.checks.mining;

import java.util.List;
import java.util.Objects;

/** Immutable main-thread block/tool snapshot supplied to the neutral mining state machine. */
public record MiningContext(boolean available, String material, String blockFingerprint,
                            String toolFingerprint, double breakProgressPerTick,
                            boolean creative, boolean authorizedInstantBreak,
                            boolean resourceRegenerationExpected, double distanceToBlock,
                            double maximumInteractionRange, boolean occlusionKnown,
                            boolean occluded, boolean onGround, String effects,
                            String attributes, List<String> relevantModifiers) {
    public MiningContext {
        material = bounded(material, "material", 128);
        blockFingerprint = bounded(blockFingerprint, "blockFingerprint", 512);
        toolFingerprint = bounded(toolFingerprint, "toolFingerprint", 512);
        effects = bounded(effects, "effects", 512);
        attributes = bounded(attributes, "attributes", 512);
        relevantModifiers = List.copyOf(Objects.requireNonNull(relevantModifiers, "relevantModifiers"));
        if (!Double.isFinite(breakProgressPerTick) || breakProgressPerTick < 0.0D
                || !Double.isFinite(distanceToBlock) || distanceToBlock < 0.0D
                || !Double.isFinite(maximumInteractionRange) || maximumInteractionRange <= 0.0D
                || maximumInteractionRange > 16.0D) {
            throw new IllegalArgumentException("invalid mining context values");
        }
    }

    private static String bounded(String value, String name, int maximum) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty() || checked.length() > maximum) {
            throw new IllegalArgumentException(name + " must contain 1-" + maximum + " characters");
        }
        return checked;
    }
}
