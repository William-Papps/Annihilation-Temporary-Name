package me.jadehypixel.annihilation.shop;

import me.jadehypixel.annihilation.game.GamePhase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Function;

public final class PhysicalShopService {
    private static final ItemStack FILLER = createFiller();

    private final ShopCatalog catalog;
    private final ShopRewardFactory rewards;
    private final Function<Player, Optional<GamePhase>> currentPhase;
    private final Predicate<Player> validParticipant;

    public PhysicalShopService(
            ShopCatalog catalog,
            ShopRewardFactory rewards,
            Function<Player, Optional<GamePhase>> currentPhase,
            Predicate<Player> validParticipant
    ) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.rewards = Objects.requireNonNull(rewards, "rewards");
        this.currentPhase = Objects.requireNonNull(currentPhase, "currentPhase");
        this.validParticipant = Objects.requireNonNull(validParticipant, "validParticipant");
    }

    public boolean open(Player player, ShopType type) {
        Player checkedPlayer = Objects.requireNonNull(player, "player");
        Optional<GamePhase> phase = currentPhase.apply(checkedPlayer);
        if (!validParticipant.test(checkedPlayer) || phase.isEmpty()) {
            fail(checkedPlayer, "Shops are only available during a running match.");
            return false;
        }
        checkedPlayer.openInventory(createInventory(type, phase.orElseThrow()));
        return true;
    }

    public Inventory createInventory(ShopType type, GamePhase phase) {
        ShopType checkedType = Objects.requireNonNull(type, "type");
        Inventory inventory = Bukkit.createInventory(
                new ShopInventoryHolder(checkedType),
                checkedType.inventorySize(),
                checkedType.inventoryTitle());
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, FILLER.clone());
        }
        for (ShopEntry entry : catalog.entries(checkedType)) {
            if (entry.isAvailable(phase)) {
                inventory.setItem(entry.slot(), createDisplayItem(entry));
            }
        }
        return inventory;
    }

    public void purchase(Player player, ShopInventoryHolder holder, int rawSlot) {
        Player checkedPlayer = Objects.requireNonNull(player, "player");
        ShopInventoryHolder checkedHolder = Objects.requireNonNull(holder, "holder");
        ShopEntry entry = catalog.entryAt(checkedHolder.shopType(), rawSlot).orElse(null);
        if (entry == null) {
            return;
        }
        if (!validParticipant.test(checkedPlayer)) {
            fail(checkedPlayer, "This shop is no longer available.");
            checkedPlayer.closeInventory();
            return;
        }
        GamePhase phase = currentPhase.apply(checkedPlayer).orElse(null);
        if (phase == null) {
            fail(checkedPlayer, "This shop is no longer available.");
            checkedPlayer.closeInventory();
            return;
        }
        if (!entry.isAvailable(phase)) {
            fail(checkedPlayer, "This item unlocks in Phase "
                    + entry.requiredPhase().orElseThrow().number() + ".");
            return;
        }

        ItemStack reward = rewards.create(entry);
        ShopInventoryTransactions.PurchaseResult result = ShopInventoryTransactions.transact(
                checkedPlayer.getInventory(),
                entry.currencyMaterial(),
                entry.currencyAmount(),
                reward);
        switch (result) {
            case SUCCESS -> succeed(checkedPlayer, entry);
            case INSUFFICIENT_CURRENCY -> fail(checkedPlayer,
                    "You need " + entry.currencyAmount() + " " + entry.currencyName()
                            + " to purchase " + article(entry.singularName())
                            + entry.singularName() + ".");
            case INVENTORY_FULL -> fail(checkedPlayer,
                    "You do not have enough inventory space for this purchase.");
        }
    }

    public Optional<ShopEntry> entryAt(ShopType type, int slot) {
        return catalog.entryAt(type, slot);
    }

    private ItemStack createDisplayItem(ShopEntry entry) {
        ItemStack item = new ItemStack(entry.displayMaterial(), Math.min(
                entry.rewardAmount(), entry.displayMaterial().getMaxStackSize()));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(entry.singularName(), NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        if (entry.rewardAmount() > 1) {
            lore.add(line("Receive: ", NamedTextColor.GRAY,
                    Integer.toString(entry.rewardAmount()), NamedTextColor.YELLOW));
        }
        lore.add(line("Cost: ", NamedTextColor.GRAY,
                entry.currencyAmount() + " " + entry.currencyName(), NamedTextColor.GOLD));
        entry.requiredPhase().ifPresent(phase -> lore.add(line(
                "Required: ", NamedTextColor.GRAY,
                "Phase " + phase.number(), NamedTextColor.AQUA)));
        lore.add(Component.text("Click to purchase", NamedTextColor.GREEN)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private static Component line(
            String label,
            NamedTextColor labelColor,
            String value,
            NamedTextColor valueColor
    ) {
        return Component.text(label, labelColor)
                .append(Component.text(value, valueColor))
                .decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack createFiller() {
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = filler.getItemMeta();
        meta.displayName(Component.empty().decoration(TextDecoration.ITALIC, false));
        filler.setItemMeta(meta);
        return filler;
    }

    private static void succeed(Player player, ShopEntry entry) {
        player.sendActionBar(Component.text(
                "Purchased " + entry.rewardAmount() + " " + entry.rewardName()
                        + " for " + entry.currencyAmount() + " " + entry.currencyName() + ".",
                NamedTextColor.GREEN));
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.15f);
    }

    private static void fail(Player player, String message) {
        player.sendActionBar(Component.text(message, NamedTextColor.RED));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.8f);
    }

    private static String article(String name) {
        char first = Character.toLowerCase(name.charAt(0));
        return first == 'a' || first == 'e' || first == 'i' || first == 'o' || first == 'u'
                ? "an "
                : "a ";
    }
}
