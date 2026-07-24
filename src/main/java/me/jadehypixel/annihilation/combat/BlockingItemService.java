package me.jadehypixel.annihilation.combat;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.BlocksAttacks;
import io.papermc.paper.datacomponent.item.blocksattacks.DamageReduction;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemTagger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Objects;

/**
 * Adds Annihilation 5.0's native held-use block action to swords and the
 * Lumberjack starter axe, including items acquired after spawning.
 */
public final class BlockingItemService implements Listener {
    public static final float DAMAGE_REDUCTION = 0.5F;
    public static final float HORIZONTAL_ANGLE = 90.0F;

    private static final ClassItemId LUMBERJACK_AXE =
            ClassItemId.of(OfficialClassIds.LUMBERJACK, "axe");

    private final Plugin plugin;
    private final ClassItemTagger tagger;

    public BlockingItemService(Plugin plugin, ClassItemTagger tagger) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.tagger = Objects.requireNonNull(tagger, "tagger");
        validateRuntimeComponentSupport();
    }

    public ItemStack decorate(ItemStack item) {
        ItemStack checked = Objects.requireNonNull(item, "item");
        if (!isEligible(checked)) {
            return checked;
        }

        DamageReduction reduction = DamageReduction.damageReduction()
                .horizontalBlockingAngle(HORIZONTAL_ANGLE)
                .base(0.0F)
                .factor(DAMAGE_REDUCTION)
                .build();
        checked.setData(
                DataComponentTypes.BLOCKS_ATTACKS,
                BlocksAttacks.blocksAttacks()
                        .blockDelaySeconds(0.0F)
                        .disableCooldownScale(1.0F)
                        .addDamageReduction(reduction));
        return checked;
    }

    public boolean isEligible(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        return item.getType().name().endsWith("_SWORD")
                || tagger.is(item, LUMBERJACK_AXE);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getItem() != null) {
            decorate(event.getItem());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            decorate(event.getItem().getItemStack());
            scheduleInventoryScan(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            scheduleInventoryScan(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            scheduleInventoryScan(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeldSlotChange(PlayerItemHeldEvent event) {
        scheduleInventoryScan(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (event.getMainHandItem() != null) {
            event.setMainHandItem(decorate(event.getMainHandItem()));
        }
        if (event.getOffHandItem() != null) {
            event.setOffHandItem(decorate(event.getOffHandItem()));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        scheduleInventoryScan(event.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        scheduleInventoryScan(event.getPlayer());
    }

    private void scheduleInventoryScan(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> decorateInventory(player));
    }

    private void decorateInventory(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null) {
                decorate(item);
            }
        }
    }

    private void validateRuntimeComponentSupport() {
        ItemStack probe = decorate(new ItemStack(org.bukkit.Material.WOODEN_SWORD));
        BlocksAttacks component = probe.getData(DataComponentTypes.BLOCKS_ATTACKS);
        if (component == null
                || component.damageReductions().size() != 1
                || component.damageReductions().getFirst().factor() != DAMAGE_REDUCTION) {
            throw new IllegalStateException("Paper blocks_attacks item component is unavailable");
        }
    }
}
