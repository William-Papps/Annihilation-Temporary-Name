package me.jadehypixel.annihilation.classes.impl.riftwalker;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.Optional;

record RiftDestinationResult(Location location, Player playerTarget, Failure failure) {
    RiftDestinationResult {
        if ((location == null) == (failure == null)) {
            throw new IllegalArgumentException("A destination result must be success or failure");
        }
        location = location == null ? null : location.clone();
    }

    static RiftDestinationResult success(Location location, Player playerTarget) {
        return new RiftDestinationResult(
                Objects.requireNonNull(location, "location"), playerTarget, null);
    }

    static RiftDestinationResult failure(Failure failure) {
        return new RiftDestinationResult(null, null, Objects.requireNonNull(failure, "failure"));
    }

    boolean successful() {
        return location != null;
    }

    @Override
    public Location location() {
        return location == null ? null : location.clone();
    }

    Optional<Player> target() {
        return Optional.ofNullable(playerTarget);
    }

    enum Failure {
        NOT_ON_TEAM("Join a team before opening a rift."),
        TARGET_UNAVAILABLE("That teammate is no longer available."),
        TARGET_NOT_ALLY("That player is not on your team."),
        TARGET_OUTSIDE_MAP("That teammate is outside the playable map."),
        TARGET_HIDDEN("You cannot rift to an invisible or vanished teammate."),
        TARGET_NEAR_NEXUS("You cannot rift to a teammate near a Nexus."),
        BASE_UNAVAILABLE("Your base destination is unavailable."),
        ENEMY_LAND_UNAVAILABLE("That enemy territory has no safe rift destination."),
        ENEMY_LAND_DISABLED("Enemy-land rifts are disabled on Skylands."),
        NOT_ENEMY_TERRITORY("That is not an enemy territory.");

        private final String message;

        Failure(String message) {
            this.message = message;
        }

        String message() {
            return message;
        }
    }
}
