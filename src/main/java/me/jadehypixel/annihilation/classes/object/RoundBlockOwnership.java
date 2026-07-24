package me.jadehypixel.annihilation.classes.object;

import me.jadehypixel.annihilation.team.TeamId;
import me.jadehypixel.annihilation.team.TeamService;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Round-scoped ownership for blocks placed through Bukkit's ordinary placement event.
 *
 * <p>The index deliberately records a placement-time team rather than querying the owner later.
 * Natural map blocks have no entry. Destruction events remove entries at monitor priority, while
 * piston movement is conservatively forgotten instead of leaving a false owner at the old cell.</p>
 */
public final class RoundBlockOwnership implements Listener {
    private final TeamService teams;
    private final Map<BlockPosition, Placement> placements = new HashMap<>();

    public RoundBlockOwnership(TeamService teams) {
        this.teams = Objects.requireNonNull(teams, "teams");
    }

    public int size() {
        return placements.size();
    }

    public Optional<TeamId> teamAt(Block block) {
        Objects.requireNonNull(block, "block");
        Placement placement = placements.get(BlockPosition.from(block.getLocation()));
        if (placement == null || block.getType().isAir()) {
            if (placement != null) {
                placements.remove(placement.position(), placement);
            }
            return Optional.empty();
        }
        return Optional.of(placement.team());
    }

    public List<Block> enemyBlocksWithin(Location origin, TeamId sourceTeam, double radius) {
        Location checkedOrigin = Objects.requireNonNull(origin, "origin").clone();
        TeamId checkedTeam = Objects.requireNonNull(sourceTeam, "sourceTeam");
        if (!Double.isFinite(radius) || radius < 0.0D) {
            throw new IllegalArgumentException("radius must be finite and non-negative");
        }
        if (checkedOrigin.getWorld() == null) {
            return List.of();
        }
        double radiusSquared = radius * radius;
        List<Block> result = new ArrayList<>();
        for (Placement placement : List.copyOf(placements.values())) {
            if (placement.team() == checkedTeam
                    || !placement.position().worldId().equals(
                    checkedOrigin.getWorld().getUID())) {
                continue;
            }
            Block block = checkedOrigin.getWorld().getBlockAt(
                    placement.position().x(), placement.position().y(), placement.position().z());
            if (block.getType().isAir()) {
                placements.remove(placement.position(), placement);
                continue;
            }
            if (block.getLocation().add(0.5D, 0.5D, 0.5D)
                    .distanceSquared(checkedOrigin) <= radiusSquared) {
                result.add(block);
            }
        }
        result.sort(Comparator
                .comparingInt(Block::getX)
                .thenComparingInt(Block::getY)
                .thenComparingInt(Block::getZ));
        return List.copyOf(result);
    }

    public void remove(Location location) {
        placements.remove(BlockPosition.from(Objects.requireNonNull(location, "location")));
    }

    public void clear() {
        placements.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        teams.teamOf(event.getPlayer().getUniqueId()).ifPresent(team -> {
            BlockPosition position = BlockPosition.from(event.getBlockPlaced().getLocation());
            placements.put(position, new Placement(position, team));
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        remove(event.getBlock().getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        remove(event.getBlock().getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        remove(event.getBlock().getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().forEach(block -> remove(block.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().forEach(block -> remove(block.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        event.getBlocks().forEach(block -> remove(block.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        event.getBlocks().forEach(block -> remove(block.getLocation()));
    }

    private record Placement(BlockPosition position, TeamId team) {
        private Placement {
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(team, "team");
        }
    }
}
