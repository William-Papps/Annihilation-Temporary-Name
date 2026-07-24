package me.jadehypixel.annihilation.classes.impl.dasher;

import me.jadehypixel.annihilation.region.RegionService;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

import java.util.Objects;
import java.util.Optional;

/** Resolves the first visible support block into a safe Blink destination. */
final class DasherDestinationResolver {
    private final HitBlockResolver hitBlocks;
    private final Passability passability;

    private DasherDestinationResolver(HitBlockResolver hitBlocks, Passability passability) {
        this.hitBlocks = Objects.requireNonNull(hitBlocks, "hitBlocks");
        this.passability = Objects.requireNonNull(passability, "passability");
    }

    static DasherDestinationResolver paper() {
        return new DasherDestinationResolver(
                (player, maximumRange) -> {
                    RayTraceResult result = player.rayTraceBlocks(
                            maximumRange, FluidCollisionMode.NEVER);
                    return result == null
                            ? Optional.empty()
                            : Optional.ofNullable(result.getHitBlock());
                },
                Block::isPassable);
    }

    static DasherDestinationResolver withHitBlocks(HitBlockResolver hitBlocks) {
        return new DasherDestinationResolver(
                hitBlocks,
                block -> !block.getType().isSolid());
    }

    Optional<DasherDestination> resolve(
            Player player,
            DasherSettings settings,
            RegionService regions
    ) {
        Player checkedPlayer = Objects.requireNonNull(player, "player");
        DasherSettings checkedSettings = Objects.requireNonNull(settings, "settings");
        RegionService checkedRegions = Objects.requireNonNull(regions, "regions");
        Optional<Block> selected = hitBlocks.find(
                checkedPlayer, checkedSettings.maximumDistance());
        if (selected.isEmpty()) {
            return Optional.empty();
        }

        Block support = selected.orElseThrow();
        Location origin = checkedPlayer.getLocation();
        if (!support.getWorld().equals(origin.getWorld())
                || passability.isPassable(support)
                || DasherRules.isForbiddenLanding(support.getType())) {
            return Optional.empty();
        }

        Location previewBlock = support.getLocation().clone();
        Location landing = previewBlock.clone().add(0.5D, 1.0D, 0.5D);
        landing.setYaw(origin.getYaw());
        landing.setPitch(origin.getPitch());
        if (!passability.isPassable(landing.getBlock())
                || !passability.isPassable(
                landing.clone().add(0.0D, 1.0D, 0.0D).getBlock())
                || !checkedRegions.isInsidePlayableMap(landing)
                || checkedRegions.isProtectedFor(checkedPlayer.getUniqueId(), landing)) {
            return Optional.empty();
        }

        double distance = origin.distance(landing);
        if (!DasherRules.isDistanceAllowed(distance, checkedSettings)) {
            return Optional.empty();
        }
        return Optional.of(new DasherDestination(
                previewBlock, landing, distance));
    }

    @FunctionalInterface
    interface HitBlockResolver {
        Optional<Block> find(Player player, double maximumRange);
    }

    @FunctionalInterface
    private interface Passability {
        boolean isPassable(Block block);
    }
}
