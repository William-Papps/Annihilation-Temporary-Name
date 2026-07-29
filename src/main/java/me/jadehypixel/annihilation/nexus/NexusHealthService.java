package me.jadehypixel.annihilation.nexus;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.entity.Player;

import java.util.Optional;
import java.util.UUID;

/**
 * Controlled bridge from class mechanics into plugin-owned Nexus health.
 */
@FunctionalInterface
public interface NexusHealthService {
    NexusRepairResult repair(Player source, TeamId team, int amount);

    default Optional<NexusSnapshot> snapshot(TeamId team) {
        return Optional.empty();
    }

    default Optional<NexusSnapshot> snapshot(
            UUID playerId,
            TeamId team
    ) {
        return snapshot(team);
    }

    static NexusHealthService empty() {
        return (source, team, amount) -> new NexusRepairResult(0, 0);
    }
}
