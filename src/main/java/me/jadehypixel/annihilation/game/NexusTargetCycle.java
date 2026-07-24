package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.List;
import java.util.Objects;

public final class NexusTargetCycle {
    public TeamId currentOrFirst(List<TeamId> available, TeamId current) {
        List<TeamId> checked = checked(available);
        return current != null && checked.contains(current) ? current : checked.getFirst();
    }

    public TeamId next(List<TeamId> available, TeamId current) {
        List<TeamId> checked = checked(available);
        TeamId selected = currentOrFirst(checked, current);
        return checked.get((checked.indexOf(selected) + 1) % checked.size());
    }

    private static List<TeamId> checked(List<TeamId> available) {
        List<TeamId> copy = List.copyOf(Objects.requireNonNull(available, "available"));
        if (copy.isEmpty()) {
            throw new IllegalArgumentException("At least one nexus target is required");
        }
        if (copy.stream().distinct().count() != copy.size()) {
            throw new IllegalArgumentException("Nexus target teams must be unique");
        }
        return copy;
    }
}
