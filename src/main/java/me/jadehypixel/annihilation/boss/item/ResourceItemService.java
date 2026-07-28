package me.jadehypixel.annihilation.boss.item;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;

/** Drop-replacement abilities that must not duplicate vanilla resources or XP. */
public final class ResourceItemService implements Listener {
    private final SpecialItemContext context;

    public ResourceItemService(SpecialItemContext context) {
        this.context = context;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        ItemStack tool = event.getPlayer().getInventory().getItemInMainHand();
        if (!context.tagger().is(tool, SpecialItemId.MOLTENBREAKER)
                || tool.containsEnchantment(Enchantment.SILK_TOUCH)) {
            return;
        }
        Block block = event.getBlock();
        Collection<ItemStack> normalDrops = block.getDrops(tool, event.getPlayer());
        boolean convertedAny = normalDrops.stream()
                .anyMatch(drop -> smelted(drop.getType()) != null);
        if (!convertedAny) {
            return;
        }
        event.setDropItems(false);
        for (ItemStack drop : normalDrops) {
            Material converted = smelted(drop.getType());
            ItemStack result = converted == null
                    ? drop.clone() : new ItemStack(converted, drop.getAmount());
            block.getWorld().dropItemNaturally(block.getLocation(), result);
        }
    }

    private static Material smelted(Material type) {
        return switch (type) {
            case RAW_IRON -> Material.IRON_INGOT;
            case RAW_GOLD -> Material.GOLD_INGOT;
            case RAW_COPPER -> Material.COPPER_INGOT;
            case ANCIENT_DEBRIS -> Material.NETHERITE_SCRAP;
            default -> null;
        };
    }
}
