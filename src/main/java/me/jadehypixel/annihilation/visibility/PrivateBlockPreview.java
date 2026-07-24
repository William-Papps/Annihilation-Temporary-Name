package me.jadehypixel.annihilation.visibility;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Objects;

/** Owns one viewer-specific fake block and restores the current server block when moved or closed. */
public final class PrivateBlockPreview implements AutoCloseable {
    private final Player viewer;
    private final Presenter presenter;
    private Location location;
    private Material material;
    private boolean closed;

    public PrivateBlockPreview(Player viewer) {
        this(viewer, Presenter.paper());
    }

    public PrivateBlockPreview(Player viewer, Presenter presenter) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.presenter = Objects.requireNonNull(presenter, "presenter");
    }

    public void show(Location nextLocation, Material nextMaterial) {
        if (closed) {
            throw new IllegalStateException("Preview is closed");
        }
        Location checkedLocation = blockLocation(nextLocation);
        Material checkedMaterial = Objects.requireNonNull(nextMaterial, "material");
        if (!checkedMaterial.isBlock()) {
            throw new IllegalArgumentException("Preview material must be a block");
        }
        if (sameBlock(location, checkedLocation) && checkedMaterial == material) {
            return;
        }
        restoreCurrent();
        presenter.show(viewer, checkedLocation, checkedMaterial);
        location = checkedLocation;
        material = checkedMaterial;
    }

    public void hide() {
        if (!closed) {
            restoreCurrent();
        }
    }

    public boolean isVisible() {
        return location != null;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        restoreCurrent();
        closed = true;
    }

    private void restoreCurrent() {
        if (location == null) {
            return;
        }
        presenter.restore(viewer, location);
        location = null;
        material = null;
    }

    private static Location blockLocation(Location supplied) {
        Location checked = Objects.requireNonNull(supplied, "location");
        if (checked.getWorld() == null) {
            throw new IllegalArgumentException("Preview location must have a world");
        }
        return checked.getBlock().getLocation();
    }

    private static boolean sameBlock(Location first, Location second) {
        return first != null
                && first.getWorld().equals(second.getWorld())
                && first.getBlockX() == second.getBlockX()
                && first.getBlockY() == second.getBlockY()
                && first.getBlockZ() == second.getBlockZ();
    }

    public interface Presenter {
        void show(Player viewer, Location location, Material material);

        void restore(Player viewer, Location location);

        static Presenter paper() {
            return new Presenter() {
                @Override
                public void show(Player viewer, Location location, Material material) {
                    viewer.sendBlockChange(location, material.createBlockData());
                }

                @Override
                public void restore(Player viewer, Location location) {
                    viewer.sendBlockChange(location, location.getBlock().getBlockData());
                }
            };
        }
    }
}
