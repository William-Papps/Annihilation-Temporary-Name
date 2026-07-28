package me.jadehypixel.annihilation.game.instance;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Per-team starting and current Nexus health for one game. */
public final class GameNexusState {
    private final EnumMap<TeamId, NexusHealth> health = new EnumMap<>(TeamId.class);

    public GameNexusState(Set<TeamId> teams, int startingHealth) {
        if (startingHealth <= 0) {
            throw new IllegalArgumentException("Starting Nexus health must be positive");
        }
        Set<TeamId> checkedTeams = Set.copyOf(Objects.requireNonNull(teams, "teams"));
        if (checkedTeams.isEmpty()) {
            throw new IllegalArgumentException("A game needs at least one Nexus");
        }
        checkedTeams.forEach(team ->
                health.put(team, new NexusHealth(startingHealth, startingHealth)));
    }

    public synchronized NexusHealth require(TeamId team) {
        NexusHealth nexus = health.get(Objects.requireNonNull(team, "team"));
        if (nexus == null) {
            throw new IllegalArgumentException(team + " has no Nexus in this game");
        }
        return nexus;
    }

    public synchronized int damage(TeamId team, int requestedDamage) {
        if (requestedDamage < 0) {
            throw new IllegalArgumentException("Nexus damage cannot be negative");
        }
        NexusHealth previous = require(team);
        int actual = Math.min(previous.currentHealth(), requestedDamage);
        health.put(team, new NexusHealth(
                previous.startingHealth(), previous.currentHealth() - actual));
        return actual;
    }

    public synchronized int repair(TeamId team, int requestedRepair) {
        if (requestedRepair < 0) {
            throw new IllegalArgumentException("Nexus repair cannot be negative");
        }
        NexusHealth previous = require(team);
        long repaired = Math.min(
                previous.startingHealth(),
                (long) previous.currentHealth() + requestedRepair);
        health.put(team, new NexusHealth(previous.startingHealth(), (int) repaired));
        return (int) repaired - previous.currentHealth();
    }

    public synchronized void setCurrentHealth(TeamId team, int currentHealth) {
        NexusHealth previous = require(team);
        if (currentHealth < 0 || currentHealth > previous.startingHealth()) {
            throw new IllegalArgumentException(
                    "Current Nexus health must be between zero and its starting health");
        }
        health.put(team, new NexusHealth(previous.startingHealth(), currentHealth));
    }

    public synchronized void reset() {
        health.replaceAll((team, nexus) ->
                new NexusHealth(nexus.startingHealth(), nexus.startingHealth()));
    }

    public synchronized void resetStartingHealth(int startingHealth) {
        if (startingHealth <= 0) {
            throw new IllegalArgumentException(
                    "Starting Nexus health must be positive");
        }
        health.replaceAll((team, nexus) ->
                new NexusHealth(startingHealth, startingHealth));
    }

    public synchronized Map<TeamId, NexusHealth> snapshot() {
        return Map.copyOf(health);
    }

    public record NexusHealth(int startingHealth, int currentHealth) {
        public NexusHealth {
            if (startingHealth <= 0) {
                throw new IllegalArgumentException("Starting Nexus health must be positive");
            }
            if (currentHealth < 0 || currentHealth > startingHealth) {
                throw new IllegalArgumentException(
                        "Current Nexus health must be between zero and starting health");
            }
        }

        public boolean destroyed() {
            return currentHealth == 0;
        }
    }
}
