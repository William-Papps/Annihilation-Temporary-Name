package me.jadehypixel.annihilation.game.instance;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.game.hosted.KitBanMode;
import me.jadehypixel.annihilation.team.TeamId;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Instance-owned authority and confirmation state for global Hosted kit bans.
 */
public final class GameKitBanState {
    private KitBanMode mode;
    private int bansPerTeam;
    private boolean captainConfirmationRequired = true;
    private final EnumMap<TeamId, UUID> captains =
            new EnumMap<>(TeamId.class);
    private final EnumMap<TeamId, LinkedHashSet<ClassId>> captainBans =
            new EnumMap<>(TeamId.class);
    private final Set<TeamId> confirmedTeams = new LinkedHashSet<>();

    public GameKitBanState(KitBanMode mode, int bansPerTeam) {
        this.mode = Objects.requireNonNull(mode, "mode");
        setBansPerTeam(bansPerTeam);
    }

    public synchronized KitBanMode mode() {
        return mode;
    }

    public synchronized void setMode(KitBanMode mode) {
        this.mode = Objects.requireNonNull(mode, "mode");
        clearCaptainProgress();
    }

    public synchronized int bansPerTeam() {
        return bansPerTeam;
    }

    public synchronized void setBansPerTeam(int bansPerTeam) {
        if (bansPerTeam < 1) {
            throw new IllegalArgumentException(
                    "Captain bans per team must be positive");
        }
        this.bansPerTeam = bansPerTeam;
        clearCaptainProgress();
    }

    public synchronized boolean captainConfirmationRequired() {
        return captainConfirmationRequired;
    }

    public synchronized void setCaptainConfirmationRequired(
            boolean required
    ) {
        captainConfirmationRequired = required;
        if (!required) {
            confirmedTeams.clear();
        }
    }

    public synchronized void assignCaptain(TeamId team, UUID playerId) {
        captains.put(
                Objects.requireNonNull(team, "team"),
                Objects.requireNonNull(playerId, "playerId"));
        captainBans.remove(team);
        confirmedTeams.remove(team);
    }

    public synchronized void removeCaptain(TeamId team) {
        TeamId checked = Objects.requireNonNull(team, "team");
        captains.remove(checked);
        captainBans.remove(checked);
        confirmedTeams.remove(checked);
    }

    public synchronized Optional<UUID> captain(TeamId team) {
        return Optional.ofNullable(captains.get(
                Objects.requireNonNull(team, "team")));
    }

    public synchronized Optional<TeamId> captainTeam(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        return captains.entrySet().stream()
                .filter(entry -> entry.getValue().equals(checked))
                .map(Map.Entry::getKey)
                .findFirst();
    }

    public synchronized ToggleResult toggleCaptainBan(
            TeamId team,
            ClassId classId
    ) {
        TeamId checkedTeam = Objects.requireNonNull(team, "team");
        ClassId checkedClass = Objects.requireNonNull(classId, "classId");
        if (!captains.containsKey(checkedTeam)) {
            return ToggleResult.NO_CAPTAIN;
        }
        if (confirmedTeams.contains(checkedTeam)) {
            return ToggleResult.CONFIRMED;
        }
        LinkedHashSet<ClassId> selections = captainBans.computeIfAbsent(
                checkedTeam, ignored -> new LinkedHashSet<>());
        if (selections.remove(checkedClass)) {
            return ToggleResult.REMOVED;
        }
        boolean duplicate = captainBans.entrySet().stream()
                .filter(entry -> entry.getKey() != checkedTeam)
                .anyMatch(entry -> entry.getValue().contains(checkedClass));
        if (duplicate) {
            return ToggleResult.DUPLICATE;
        }
        if (selections.size() >= bansPerTeam) {
            return ToggleResult.LIMIT_REACHED;
        }
        selections.add(checkedClass);
        return ToggleResult.ADDED;
    }

    public synchronized ConfirmResult confirm(TeamId team) {
        TeamId checked = Objects.requireNonNull(team, "team");
        if (!captains.containsKey(checked)) {
            return ConfirmResult.NO_CAPTAIN;
        }
        if (captainBans.getOrDefault(
                checked, new LinkedHashSet<>()).size() != bansPerTeam) {
            return ConfirmResult.INCOMPLETE;
        }
        confirmedTeams.add(checked);
        return ConfirmResult.CONFIRMED;
    }

    public synchronized boolean ready(Set<TeamId> participatingTeams) {
        if (mode != KitBanMode.TEAM_CAPTAINS
                || !captainConfirmationRequired) {
            return true;
        }
        Set<TeamId> checked = Set.copyOf(Objects.requireNonNull(
                participatingTeams, "participatingTeams"));
        return checked.stream().allMatch(team ->
                captains.containsKey(team)
                        && confirmedTeams.contains(team)
                        && captainBans.getOrDefault(
                        team, new LinkedHashSet<>()).size() == bansPerTeam);
    }

    public synchronized Set<ClassId> captainSelections() {
        LinkedHashSet<ClassId> result = new LinkedHashSet<>();
        captainBans.values().forEach(result::addAll);
        return Set.copyOf(result);
    }

    public synchronized Map<TeamId, UUID> captains() {
        return Map.copyOf(captains);
    }

    public synchronized Map<TeamId, Set<ClassId>> selectionsByTeam() {
        Map<TeamId, Set<ClassId>> copy = new LinkedHashMap<>();
        captainBans.forEach((team, selections) ->
                copy.put(team, Set.copyOf(selections)));
        return Map.copyOf(copy);
    }

    public synchronized Set<TeamId> confirmedTeams() {
        return Set.copyOf(confirmedTeams);
    }

    private void clearCaptainProgress() {
        captains.clear();
        captainBans.clear();
        confirmedTeams.clear();
    }

    public enum ToggleResult {
        ADDED,
        REMOVED,
        DUPLICATE,
        LIMIT_REACHED,
        NO_CAPTAIN,
        CONFIRMED
    }

    public enum ConfirmResult {
        CONFIRMED,
        INCOMPLETE,
        NO_CAPTAIN
    }
}
