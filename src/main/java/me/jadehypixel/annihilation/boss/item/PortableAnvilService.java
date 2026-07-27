package me.jadehypixel.annihilation.boss.item;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Half-cost virtual anvil with explicit input/result ownership. */
public final class PortableAnvilService implements Listener {
    private final SpecialItemContext context;
    private final Set<UUID> completedClose = new HashSet<>();

    public PortableAnvilService(SpecialItemContext context) {
        this.context = context;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || !event.getAction().isRightClick()
                || !context.tagger().is(
                event.getItem(), SpecialItemId.ANCESTRAL_KEYSTONE)) {
            return;
        }
        event.setCancelled(true);
        PortableAnvilHolder holder = new PortableAnvilHolder(
                event.getPlayer().getUniqueId());
        Inventory inventory = Bukkit.createInventory(
                holder, InventoryType.ANVIL,
                Component.text("Ancestral Anvil", NamedTextColor.GOLD));
        event.getPlayer().openInventory(inventory);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepare(PrepareAnvilEvent event) {
        if (!(event.getInventory().getHolder() instanceof PortableAnvilHolder holder)
                || event.getResult() == null
                || event.getResult().getType().isAir()) {
            return;
        }
        int current = event.getView().getRepairCost();
        int signature = java.util.Objects.hash(
                event.getInventory().getFirstItem(),
                event.getInventory().getSecondItem(),
                event.getResult(),
                event.getView().getRenameText());
        if (current <= 0 || current == holder.lastDiscountedCost
                && signature == holder.lastSignature) {
            return;
        }
        int discounted = Math.max(1, (current + 1) / 2);
        holder.lastDiscountedCost = discounted;
        holder.lastSignature = signature;
        event.getView().setMaximumRepairCost(Integer.MAX_VALUE);
        event.getView().setRepairCost(discounted);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof PortableAnvilHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)
                || !holder.owner.equals(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        if (event.getClick() == ClickType.NUMBER_KEY
                || event.getClick() == ClickType.SWAP_OFFHAND
                || event.getClick() == ClickType.DOUBLE_CLICK
                || event.isShiftClick()
                || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
            return;
        }
        if (event.getRawSlot() == 2) {
            event.setCancelled(true);
            takeResult(player, (org.bukkit.inventory.view.AnvilView) event.getView());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof PortableAnvilHolder)) {
            return;
        }
        if (event.getRawSlots().stream().anyMatch(slot -> slot < 3)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof PortableAnvilHolder holder)
                || !(event.getPlayer() instanceof Player player)
                || !completedClose.add(holder.session)) {
            return;
        }
        returnInput(player, event.getInventory().getItem(0));
        returnInput(player, event.getInventory().getItem(1));
        event.getInventory().clear();
        Bukkit.getScheduler().runTaskLater(
                context.plugin(), () -> completedClose.remove(holder.session), 1L);
    }

    private void takeResult(
            Player player,
            org.bukkit.inventory.view.AnvilView view
    ) {
        AnvilInventory inventory = view.getTopInventory();
        ItemStack result = inventory.getResult();
        ItemStack first = inventory.getFirstItem();
        if (result == null || result.getType().isAir()
                || first == null || first.getType().isAir()) {
            return;
        }
        int cost = Math.max(0, view.getRepairCost());
        if (cost > 0 && player.getLevel() < cost) {
            player.sendActionBar(Component.text(
                    "You need " + cost + " levels.", NamedTextColor.RED));
            return;
        }
        if (!BossBuffTokenService.fits(
                player.getInventory().getStorageContents(), result)) {
            player.sendActionBar(Component.text(
                    "Free inventory space for the anvil result.", NamedTextColor.RED));
            return;
        }
        ItemStack[] before = cloneContents(player.getInventory().getStorageContents());
        if (!player.getInventory().addItem(result.clone()).isEmpty()) {
            player.getInventory().setStorageContents(before);
            return;
        }
        player.setLevel(Math.max(0, player.getLevel() - cost));
        inventory.setFirstItem(null);
        ItemStack second = inventory.getSecondItem();
        if (second != null && !second.getType().isAir()) {
            int amount = view.getRepairItemCountCost();
            amount = amount <= 0 ? 1 : Math.min(amount, second.getAmount());
            second.setAmount(second.getAmount() - amount);
            inventory.setSecondItem(second.getAmount() <= 0 ? null : second);
        }
        inventory.setResult(null);
        view.setRepairCost(0);
    }

    private static void returnInput(Player player, ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return;
        }
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item.clone());
        leftovers.values().forEach(leftover ->
                player.getWorld().dropItem(player.getLocation(), leftover)
                        .setOwner(player.getUniqueId()));
    }

    private static ItemStack[] cloneContents(ItemStack[] contents) {
        ItemStack[] result = new ItemStack[contents.length];
        for (int index = 0; index < contents.length; index++) {
            result[index] = contents[index] == null ? null : contents[index].clone();
        }
        return result;
    }

    static final class PortableAnvilHolder implements InventoryHolder {
        private final UUID owner;
        private final UUID session = UUID.randomUUID();
        private int lastDiscountedCost = -1;
        private int lastSignature;

        PortableAnvilHolder(UUID owner) {
            this.owner = owner;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
