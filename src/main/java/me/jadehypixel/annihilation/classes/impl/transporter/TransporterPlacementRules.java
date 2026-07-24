package me.jadehypixel.annihilation.classes.impl.transporter;

import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.region.RegionService;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.inventory.InventoryHolder;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

/** Current and historical official placement restrictions for a Transporter endpoint. */
final class TransporterPlacementRules {
    private TransporterPlacementRules() {
    }

    static Failure validate(
            UUID playerId,
            Block target,
            RegionService regions,
            Predicate<BlockPosition> occupied
    ) {
        Objects.requireNonNull(playerId, "playerId");
        Block checkedTarget = Objects.requireNonNull(target, "target");
        RegionService checkedRegions = Objects.requireNonNull(regions, "regions");
        Predicate<BlockPosition> checkedOccupied = Objects.requireNonNull(occupied, "occupied");
        if (!checkedRegions.isInsidePlayableMap(checkedTarget.getLocation())) {
            return Failure.OUTSIDE_MAP;
        }
        if (checkedRegions.isProtectedFor(playerId, checkedTarget.getLocation())) {
            return Failure.PROTECTED;
        }
        if (checkedOccupied.test(BlockPosition.from(checkedTarget.getLocation()))) {
            return Failure.OCCUPIED;
        }
        if (checkedTarget.getType() == Material.SOUL_SAND) {
            return Failure.SOUL_SAND;
        }
        if (Tag.FENCES.isTagged(checkedTarget.getType())
                || Tag.WALLS.isTagged(checkedTarget.getType())) {
            return Failure.UNSUITABLE_SURFACE;
        }
        if (checkedTarget.getState() instanceof InventoryHolder) {
            return Failure.ITEM_STORAGE;
        }
        if (isWet(checkedTarget)) {
            return Failure.UNDERWATER;
        }
        Block oneAbove = checkedTarget.getRelative(BlockFace.UP);
        Block twoAbove = oneAbove.getRelative(BlockFace.UP);
        if (isWet(oneAbove) || isWet(twoAbove)) {
            return Failure.UNDERWATER;
        }
        if (!isAllowedClearance(oneAbove.getType())
                || !isAllowedClearance(twoAbove.getType())) {
            return Failure.BLOCKED_ABOVE;
        }
        return Failure.NONE;
    }

    static boolean isAllowedClearance(Material material) {
        return material.isAir() || material == Material.VINE;
    }

    private static boolean isWet(Block block) {
        return block.isLiquid()
                || block.getBlockData() instanceof Waterlogged waterlogged
                && waterlogged.isWaterlogged();
    }

    enum Failure {
        NONE,
        OUTSIDE_MAP,
        PROTECTED,
        OCCUPIED,
        SOUL_SAND,
        UNSUITABLE_SURFACE,
        ITEM_STORAGE,
        UNDERWATER,
        BLOCKED_ABOVE
    }
}
