package me.jadehypixel.annihilation.classes.impl.spider;

import org.bukkit.block.BlockFace;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Surface-oriented cobweb pyramid rasterization. */
final class SpiderWebGeometry {
    private static final Set<BlockFace> CARDINAL_FACES = Set.of(
            BlockFace.UP,
            BlockFace.DOWN,
            BlockFace.NORTH,
            BlockFace.SOUTH,
            BlockFace.EAST,
            BlockFace.WEST);

    private SpiderWebGeometry() {
    }

    static List<Offset> pyramid(BlockFace surfaceNormal, int radius) {
        if (!CARDINAL_FACES.contains(surfaceNormal)) {
            throw new IllegalArgumentException("A cardinal surface normal is required");
        }
        if (radius <= 0) {
            throw new IllegalArgumentException("Pyramid radius must be positive");
        }

        Basis basis = basis(surfaceNormal);
        LinkedHashSet<Offset> result = new LinkedHashSet<>();
        result.add(new Offset(0, 0, 0));
        for (int first = -radius; first <= radius; first++) {
            for (int second = -radius; second <= radius; second++) {
                result.add(new Offset(
                        basis.first().x() * first + basis.second().x() * second,
                        basis.first().y() * first + basis.second().y() * second,
                        basis.first().z() * first + basis.second().z() * second));
            }
        }
        result.add(new Offset(
                surfaceNormal.getModX(),
                surfaceNormal.getModY(),
                surfaceNormal.getModZ()));
        return List.copyOf(result);
    }

    static Offset behind(float yaw, int distance) {
        if (distance <= 0) {
            throw new IllegalArgumentException("Behind distance must be positive");
        }
        double radians = Math.toRadians(yaw);
        return new Offset(
                (int) Math.round(Math.sin(radians) * distance),
                0,
                (int) Math.round(-Math.cos(radians) * distance));
    }

    static BlockFace impactFaceFromVelocity(double x, double y, double z) {
        double absoluteX = Math.abs(x);
        double absoluteY = Math.abs(y);
        double absoluteZ = Math.abs(z);
        if (absoluteY >= absoluteX && absoluteY >= absoluteZ) {
            return y >= 0.0D ? BlockFace.DOWN : BlockFace.UP;
        }
        if (absoluteX >= absoluteZ) {
            return x >= 0.0D ? BlockFace.WEST : BlockFace.EAST;
        }
        return z >= 0.0D ? BlockFace.NORTH : BlockFace.SOUTH;
    }

    static boolean isCardinal(BlockFace face) {
        return CARDINAL_FACES.contains(face);
    }

    private static Basis basis(BlockFace normal) {
        return switch (normal) {
            case UP, DOWN -> new Basis(new Offset(1, 0, 0), new Offset(0, 0, 1));
            case EAST, WEST -> new Basis(new Offset(0, 1, 0), new Offset(0, 0, 1));
            case NORTH, SOUTH -> new Basis(new Offset(1, 0, 0), new Offset(0, 1, 0));
            default -> throw new IllegalArgumentException("A cardinal surface normal is required");
        };
    }

    record Offset(int x, int y, int z) {
    }

    private record Basis(Offset first, Offset second) {
    }
}
