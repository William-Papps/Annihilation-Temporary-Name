package me.jadehypixel.annihilation.boss.item;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

import java.util.concurrent.ThreadLocalRandom;

/** Applies custom durability through the Bukkit event boundary with Unbreaking. */
public final class ItemDurability {
    public boolean canPay(ItemStack item, int rawCost) {
        if (!(item != null && item.getItemMeta() instanceof Damageable damageable)) {
            return false;
        }
        return item.getType().getMaxDurability() - damageable.getDamage() >= rawCost;
    }

    public boolean damage(
            Player player,
            EquipmentSlot slot,
            ItemStack expected,
            int rawCost
    ) {
        ItemStack actual = item(player, slot);
        if (actual == null || !actual.isSimilar(expected) || rawCost <= 0
                || !(actual.getItemMeta() instanceof Damageable damageable)) {
            return false;
        }
        int applied = afterUnbreaking(actual, rawCost);
        PlayerItemDamageEvent event = new PlayerItemDamageEvent(
                player, actual, applied, rawCost);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }
        int finalDamage = Math.max(0, event.getDamage());
        int next = damageable.getDamage() + finalDamage;
        if (next >= actual.getType().getMaxDurability()) {
            setItem(player, slot, null);
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.8F, 1.0F);
        } else {
            damageable.setDamage(next);
            actual.setItemMeta(damageable);
            setItem(player, slot, actual);
        }
        return true;
    }

    private static int afterUnbreaking(ItemStack item, int rawCost) {
        int level = item.getEnchantmentLevel(Enchantment.UNBREAKING);
        if (level <= 0) {
            return rawCost;
        }
        int damage = 0;
        for (int count = 0; count < rawCost; count++) {
            if (ThreadLocalRandom.current().nextInt(level + 1) == 0) {
                damage++;
            }
        }
        return damage;
    }

    private static ItemStack item(Player player, EquipmentSlot slot) {
        return switch (slot) {
            case HAND -> player.getInventory().getItemInMainHand();
            case OFF_HAND -> player.getInventory().getItemInOffHand();
            case HEAD -> player.getInventory().getHelmet();
            case CHEST -> player.getInventory().getChestplate();
            case LEGS -> player.getInventory().getLeggings();
            case FEET -> player.getInventory().getBoots();
            default -> null;
        };
    }

    private static void setItem(Player player, EquipmentSlot slot, ItemStack item) {
        switch (slot) {
            case HAND -> player.getInventory().setItemInMainHand(item);
            case OFF_HAND -> player.getInventory().setItemInOffHand(item);
            case HEAD -> player.getInventory().setHelmet(item);
            case CHEST -> player.getInventory().setChestplate(item);
            case LEGS -> player.getInventory().setLeggings(item);
            case FEET -> player.getInventory().setBoots(item);
            default -> {
            }
        }
    }
}
