package me.jadehypixel.annihilation.shop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

public final class ShopPersistence {
    private final NamespacedKey wandTypeKey;
    private final NamespacedKey signTypeKey;
    private final Consumer<Sign> signWaxer;

    public ShopPersistence(Plugin plugin) {
        this(plugin, sign -> sign.setWaxed(true));
    }

    ShopPersistence(Plugin plugin, Consumer<Sign> signWaxer) {
        Plugin checked = Objects.requireNonNull(plugin, "plugin");
        wandTypeKey = new NamespacedKey(checked, "shop_wand_type");
        signTypeKey = new NamespacedKey(checked, "shop_sign_type");
        this.signWaxer = Objects.requireNonNull(signWaxer, "signWaxer");
    }

    public ItemStack createWand(ShopType type) {
        ShopType checked = Objects.requireNonNull(type, "type");
        ItemStack wand = new ItemStack(Material.BLAZE_ROD);
        ItemMeta meta = wand.getItemMeta();
        meta.displayName(Component.text(
                        "Shop Wand: " + checked.displayName(), NamedTextColor.GOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("Right-click a sign to configure it.", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text(checked.shopDisplayName(), NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false)));
        meta.getPersistentDataContainer().set(
                wandTypeKey, PersistentDataType.STRING, checked.id());
        wand.setItemMeta(meta);
        return wand;
    }

    public Optional<ShopType> wandType(ItemStack item) {
        if (item == null || item.getType() != Material.BLAZE_ROD || !item.hasItemMeta()) {
            return Optional.empty();
        }
        String stored = item.getItemMeta().getPersistentDataContainer().get(
                wandTypeKey, PersistentDataType.STRING);
        return ShopType.parse(stored);
    }

    public Optional<ShopType> signType(Sign sign) {
        String stored = Objects.requireNonNull(sign, "sign")
                .getPersistentDataContainer()
                .get(signTypeKey, PersistentDataType.STRING);
        return ShopType.parse(stored);
    }

    public boolean configure(Sign sign, ShopType type) {
        Sign checkedSign = Objects.requireNonNull(sign, "sign");
        ShopType checkedType = Objects.requireNonNull(type, "type");
        checkedSign.getPersistentDataContainer().set(
                signTypeKey, PersistentDataType.STRING, checkedType.id());
        writeLines(checkedSign, Side.FRONT, checkedType);
        writeLines(checkedSign, Side.BACK, checkedType);
        signWaxer.accept(checkedSign);
        return checkedSign.update(true, false);
    }

    private static void writeLines(Sign sign, Side side, ShopType type) {
        sign.getSide(side).line(0, Component.text("[SHOP]", NamedTextColor.GOLD)
                .decorate(TextDecoration.BOLD));
        sign.getSide(side).line(1, Component.text(type.displayName(), NamedTextColor.YELLOW));
        sign.getSide(side).line(2, Component.text("Right Click", NamedTextColor.GRAY));
        sign.getSide(side).line(3, Component.empty());
    }
}
