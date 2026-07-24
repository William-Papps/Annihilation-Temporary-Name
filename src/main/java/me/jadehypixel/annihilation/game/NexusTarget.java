package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;

import java.util.Objects;

public record NexusTarget(TeamId teamId, Location location) {
    public NexusTarget {
        teamId = Objects.requireNonNull(teamId, "teamId");
        location = Objects.requireNonNull(location, "location").clone();
        if (location.getWorld() == null) {
            throw new IllegalArgumentException("Nexus target location has no world");
        }
    }

    @Override
    public Location location() {
        return location.clone();
    }
}
