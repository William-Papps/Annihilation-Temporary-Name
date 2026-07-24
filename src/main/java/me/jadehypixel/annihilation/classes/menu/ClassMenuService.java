package me.jadehypixel.annihilation.classes.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * Boundary for class-owned menus whose concrete construction requires a live Paper server.
 */
@FunctionalInterface
public interface ClassMenuService {
    void openPortableCrafting(Player player);

    /**
     * Opens a class-owned chest menu while keeping live-server inventory construction behind
     * this boundary. Implementations used by tests that only exercise portable crafting do not
     * need to implement this optional operation.
     */
    default Inventory openChest(
            Player player,
            InventoryHolder holder,
            int size,
            Component title
    ) {
        throw new UnsupportedOperationException("Chest class menus are not supported");
    }
}
