package me.jadehypixel.annihilation.shop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.block.Sign;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Objects;

public final class ShopSignListener implements Listener {
    private final ShopPersistence persistence;
    private final PhysicalShopService shops;

    public ShopSignListener(ShopPersistence persistence, PhysicalShopService shops) {
        this.persistence = Objects.requireNonNull(persistence, "persistence");
        this.shops = Objects.requireNonNull(shops, "shops");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSignInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null
                || !(event.getClickedBlock().getState() instanceof Sign sign)) {
            return;
        }

        Player player = event.getPlayer();
        ShopType wandType = persistence.wandType(event.getItem()).orElse(null);
        if (wandType != null) {
            event.setCancelled(true);
            if (!player.hasPermission(ShopWandCommand.PERMISSION)) {
                player.sendActionBar(Component.text(
                        "You do not have permission to configure shops.", NamedTextColor.RED));
                return;
            }
            if (!persistence.configure(sign, wandType)) {
                player.sendActionBar(Component.text(
                        "That shop sign could not be saved.", NamedTextColor.RED));
                return;
            }
            player.sendActionBar(Component.text(
                    "Configured this sign as a " + wandType.shopDisplayName() + ".",
                    NamedTextColor.GREEN));
            return;
        }

        ShopType signType = persistence.signType(sign).orElse(null);
        if (signType == null) {
            return;
        }
        event.setCancelled(true);
        shops.open(player, signType);
    }
}
