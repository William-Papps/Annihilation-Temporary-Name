package me.jadehypixel.annihilation.game.routing;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Deterministic capacity, elimination and chosen-team size-window policy.
 *
 * <p>A team-window denial is a queue decision, never an instruction to join
 * another team.</p>
 */
public final class TeamAdmissionPolicy {
    private final boolean balanceEnabled;
    private final int maximumSizeDifference;

    public TeamAdmissionPolicy(
            boolean balanceEnabled,
            int maximumSizeDifference
    ) {
        if (maximumSizeDifference < 0) {
            throw new IllegalArgumentException(
                    "maximumSizeDifference cannot be negative");
        }
        this.balanceEnabled = balanceEnabled;
        this.maximumSizeDifference = maximumSizeDifference;
    }

    public Decision evaluate(
            TeamId requested,
            Optional<TeamId> current,
            Map<TeamId, Integer> teamSizes,
            Set<TeamId> eligibleTeams,
            int totalParticipants,
            int maximumParticipants
    ) {
        TeamId checkedRequested = Objects.requireNonNull(
                requested, "requested");
        Optional<TeamId> checkedCurrent = Objects.requireNonNull(
                current, "current");
        Map<TeamId, Integer> checkedSizes = Objects.requireNonNull(
                teamSizes, "teamSizes");
        Set<TeamId> checkedEligible = Set.copyOf(Objects.requireNonNull(
                eligibleTeams, "eligibleTeams"));
        if (totalParticipants < 0 || maximumParticipants < 1) {
            throw new IllegalArgumentException(
                    "Participant counts must be non-negative with positive capacity");
        }
        if (!checkedEligible.contains(checkedRequested)) {
            return Decision.denied(Denial.TEAM_ELIMINATED);
        }
        if (checkedCurrent.filter(checkedRequested::equals).isPresent()) {
            return Decision.allow();
        }
        if (checkedCurrent.isEmpty()
                && totalParticipants >= maximumParticipants) {
            return Decision.denied(Denial.GAME_FULL);
        }
        if (!balanceEnabled || checkedEligible.size() < 2) {
            return Decision.allow();
        }

        EnumMap<TeamId, Integer> projected = new EnumMap<>(TeamId.class);
        for (TeamId team : checkedEligible) {
            int size = checkedSizes.getOrDefault(team, 0);
            if (size < 0) {
                throw new IllegalArgumentException(
                        "Team sizes cannot be negative");
            }
            projected.put(team, size);
        }
        checkedCurrent.filter(checkedEligible::contains).ifPresent(team ->
                projected.compute(team, (ignored, size) -> Math.max(0, size - 1)));
        projected.merge(checkedRequested, 1, Integer::sum);
        int minimum = projected.values().stream()
                .mapToInt(Integer::intValue).min().orElse(0);
        int maximum = projected.values().stream()
                .mapToInt(Integer::intValue).max().orElse(0);
        if (maximum - minimum > maximumSizeDifference) {
            return Decision.denied(Denial.TEAM_QUEUE_REQUIRED);
        }
        return Decision.allow();
    }

    public enum Denial {
        NONE,
        GAME_FULL,
        TEAM_ELIMINATED,
        TEAM_QUEUE_REQUIRED
    }

    public record Decision(boolean accepted, Denial denial) {
        public Decision {
            Objects.requireNonNull(denial, "denial");
            if (accepted != (denial == Denial.NONE)) {
                throw new IllegalArgumentException(
                        "Accepted decisions must use NONE and denials must not");
            }
        }

        public static Decision allow() {
            return new Decision(true, Denial.NONE);
        }

        public static Decision denied(Denial denial) {
            if (Objects.requireNonNull(denial, "denial") == Denial.NONE) {
                throw new IllegalArgumentException("NONE is not a denial");
            }
            return new Decision(false, denial);
        }
    }
}
