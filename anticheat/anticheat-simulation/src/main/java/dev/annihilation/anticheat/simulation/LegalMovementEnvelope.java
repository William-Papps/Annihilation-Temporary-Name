package dev.annihilation.anticheat.simulation;

import dev.annihilation.anticheat.api.WorldPosition;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public record LegalMovementEnvelope(List<SimulatedMovement> candidates,
                                    double minX, double maxX, double minY, double maxY,
                                    double minZ, double maxZ) {
    public LegalMovementEnvelope {
        candidates = List.copyOf(Objects.requireNonNull(candidates, "candidates"));
        if (candidates.isEmpty()) {
            throw new IllegalArgumentException("legal envelope requires at least one candidate");
        }
    }

    public static LegalMovementEnvelope from(List<SimulatedMovement> candidates) {
        List<SimulatedMovement> copy = List.copyOf(candidates);
        double minX = copy.stream().mapToDouble(value -> value.state().position().x()).min().orElseThrow();
        double maxX = copy.stream().mapToDouble(value -> value.state().position().x()).max().orElseThrow();
        double minY = copy.stream().mapToDouble(value -> value.state().position().y()).min().orElseThrow();
        double maxY = copy.stream().mapToDouble(value -> value.state().position().y()).max().orElseThrow();
        double minZ = copy.stream().mapToDouble(value -> value.state().position().z()).min().orElseThrow();
        double maxZ = copy.stream().mapToDouble(value -> value.state().position().z()).max().orElseThrow();
        return new LegalMovementEnvelope(copy, minX, maxX, minY, maxY, minZ, maxZ);
    }

    public double residual(WorldPosition received) {
        return candidates.stream()
                .filter(candidate -> candidate.state().position().world().equals(received.world()))
                .map(candidate -> Math.sqrt(candidate.state().position().distanceSquared(received)))
                .min(Comparator.naturalOrder())
                .orElse(Double.POSITIVE_INFINITY);
    }
}
