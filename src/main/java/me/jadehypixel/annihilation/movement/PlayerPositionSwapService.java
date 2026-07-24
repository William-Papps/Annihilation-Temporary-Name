package me.jadehypixel.annihilation.movement;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.Vector;

import java.util.Objects;

/**
 * Exchanges player coordinates while retaining each player's own view and momentum.
 */
public final class PlayerPositionSwapService {
    public SwapResult swap(Player first, Player second) {
        Player checkedFirst = Objects.requireNonNull(first, "first");
        Player checkedSecond = Objects.requireNonNull(second, "second");
        if (checkedFirst.equals(checkedSecond)) {
            throw new IllegalArgumentException("Cannot swap a player with themselves");
        }

        PlayerState firstState = PlayerState.capture(checkedFirst);
        PlayerState secondState = PlayerState.capture(checkedSecond);
        Location firstDestination = positionWithView(secondState.location, firstState.location);
        Location secondDestination = positionWithView(firstState.location, secondState.location);

        if (!teleportAndRestore(secondState, secondDestination)) {
            return SwapResult.CANCELLED;
        }
        if (teleportAndRestore(firstState, firstDestination)) {
            return SwapResult.SUCCESS;
        }
        return teleportAndRestore(secondState, secondState.location)
                ? SwapResult.CANCELLED
                : SwapResult.ROLLBACK_FAILED;
    }

    private static boolean teleportAndRestore(PlayerState state, Location destination) {
        if (!state.player.teleport(destination, PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            return false;
        }
        state.player.setVelocity(state.velocity.clone());
        state.player.setFallDistance(state.fallDistance);
        return true;
    }

    private static Location positionWithView(Location position, Location view) {
        Location destination = position.clone();
        destination.setYaw(view.getYaw());
        destination.setPitch(view.getPitch());
        return destination;
    }

    public enum SwapResult {
        SUCCESS,
        CANCELLED,
        ROLLBACK_FAILED
    }

    private record PlayerState(
            Player player,
            Location location,
            Vector velocity,
            float fallDistance
    ) {
        private static PlayerState capture(Player player) {
            return new PlayerState(
                    player,
                    player.getLocation().clone(),
                    player.getVelocity().clone(),
                    player.getFallDistance());
        }
    }
}
