package me.jadehypixel.annihilation.lobby;

import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;

import java.util.Objects;
import java.util.function.Predicate;

/** Prevents gameplay block breaking in protected lobby and voting worlds. */
public final class LobbyWorldProtectionListener implements Listener {
    private final Predicate<World> protectedWorld;

    public LobbyWorldProtectionListener(Predicate<World> protectedWorld) {
        this.protectedWorld = Objects.requireNonNull(protectedWorld, "protectedWorld");
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (protectedWorld.test(event.getBlock().getWorld())) {
            event.setCancelled(true);
        }
    }
}
