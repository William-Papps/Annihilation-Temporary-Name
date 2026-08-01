package me.jadehypixel.annihilation.classes.event;

import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemTagger;
import me.jadehypixel.annihilation.classes.item.DropDestroyableClassItems;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Enforces source-backed policies for framework-tagged items only.
 */
public final class ClassItemPolicyListener implements Listener {
    private final ClassRegistry registry;
    private final ClassItemTagger tagger;

    public ClassItemPolicyListener(ClassRegistry registry, ClassItemTagger tagger) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.tagger = Objects.requireNonNull(tagger, "tagger");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        ClassItemId id = tagger.identify(event.getItemDrop().getItemStack()).orElse(null);
        if (id != null && DropDestroyableClassItems.contains(
                id, event.getItemDrop().getItemStack().getType())) {
            return;
        }
        if (isSoulbound(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        event.getDrops().removeIf(this::isSoulbound);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        int topSize = event.getView().getTopInventory().getSize();
        boolean container = event.getView().getTopInventory().getType()
                != InventoryType.CRAFTING
                && event.getView().getTopInventory().getType()
                != InventoryType.PLAYER;
        if (!container) {
            return;
        }
        if (event.getRawSlot() < topSize
                && (isSoulbound(event.getCursor())
                || event.getHotbarButton() >= 0
                && isSoulbound(event.getWhoClicked().getInventory()
                .getItem(event.getHotbarButton())))) {
            event.setCancelled(true);
            return;
        }
        if (event.isShiftClick()
                && event.getRawSlot() >= topSize
                && isSoulbound(event.getCurrentItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        int topSize = event.getView().getTopInventory().getSize();
        boolean intoTop = event.getRawSlots().stream()
                .anyMatch(slot -> slot < topSize);
        if (intoTop && isSoulbound(event.getOldCursor())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        if (java.util.Arrays.stream(event.getInventory().getMatrix())
                .anyMatch(this::isSoulbound)) {
            event.getInventory().setResult(null);
        }
    }

    private boolean isSoulbound(ItemStack item) {
        ClassItemId id = tagger.identify(item).orElse(null);
        return id != null && registry.find(id.classId())
                .flatMap(annihilationClass -> annihilationClass.loadout().find(id))
                .map(entry -> entry.item().policy().soulbound())
                .orElse(false);
    }
}
