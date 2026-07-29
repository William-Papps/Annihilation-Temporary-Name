package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.Objects;

/** Keeps provisioned Hosted arenas immutable and non-combat before start. */
public final class HostedLobbyProtectionListener implements Listener {
    private final GameInstanceManager games;

    public HostedLobbyProtectionListener(GameInstanceManager games) {
        this.games = Objects.requireNonNull(games, "games");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent event) {
        if (protectedLobby(event.getBlock().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(BlockPlaceEvent event) {
        if (protectedLobby(event.getBlock().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() != null
                && protectedLobby(event.getClickedBlock().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (protectedLobby(event.getBlock().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (protectedLobby(event.getBlock().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player
                && protectedLobby(player.getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onFood(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player
                && protectedLobby(player.getWorld())) {
            event.setCancelled(true);
        }
    }

    public boolean protectedLobby(World world) {
        return games.findByWorld(
                        Objects.requireNonNull(world, "world").getName())
                .filter(game -> game.category() == GameCategory.HOSTED)
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.LOBBY)
                .isPresent();
    }
}
