package me.jadehypixel.annihilation.stash;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.Set;
import java.util.stream.Collectors;

/** Secure owner-only /stash presentation and atomic claim bridge. */
public final class StashGuiController implements CommandExecutor, Listener {
    private static final int PAGE_SIZE = 45;
    private static final int PREVIOUS_SLOT = 45;
    private static final int NEXT_SLOT = 53;
    private final ItemStashService stash;
    private final NamespacedKey entryKey;
    private final Clock clock;
    private final BukkitTask expiryTask;

    public StashGuiController(Plugin plugin, ItemStashService stash) {
        this.stash = Objects.requireNonNull(stash, "stash");
        this.entryKey = new NamespacedKey(Objects.requireNonNull(plugin, "plugin"), "stash_entry_id");
        this.clock = Clock.systemUTC();
        this.expiryTask = Bukkit.getScheduler().runTaskTimer(
                plugin, this::refreshExpiredViews, 20L, 20L);
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players can open an item stash.",
                    NamedTextColor.RED));
            return true;
        }
        open(player);
        return true;
    }

    public void open(Player player) {
        open(player, 0);
    }

    private void open(Player player, int requestedPage) {
        List<StashEntry> entries = stash.entries(player.getUniqueId());
        int maximumPage = Math.max(0, (entries.size() - 1) / PAGE_SIZE);
        int page = Math.max(0, Math.min(requestedPage, maximumPage));
        int from = page * PAGE_SIZE;
        int to = Math.min(entries.size(), from + PAGE_SIZE);
        List<StashEntry> displayed = entries.subList(from, to);
        Inventory inventory = Bukkit.createInventory(
                new Holder(
                        player.getUniqueId(),
                        page,
                        entries.stream().map(StashEntry::id)
                                .collect(Collectors.toUnmodifiableSet())),
                54,
                Component.text("Temporary Item Stash", NamedTextColor.GOLD));
        Instant now = clock.instant();
        for (int index = 0; index < displayed.size(); index++) {
            StashEntry entry = displayed.get(index);
            ItemStack display = entry.item();
            ItemMeta meta = display.getItemMeta();
            List<Component> lore = meta.hasLore() && meta.lore() != null
                    ? new ArrayList<>(meta.lore()) : new ArrayList<>();
            long seconds = Math.max(0L, Duration.between(now, entry.expiresAt()).toSeconds());
            lore.add(Component.empty());
            lore.add(Component.text("Source: " + friendly(entry.sourceType())
                            + " (" + entry.sourceId() + ")",
                    NamedTextColor.GRAY));
            lore.add(Component.text("Expires in " + seconds + "s", NamedTextColor.YELLOW));
            lore.add(Component.text("Click to claim", NamedTextColor.GREEN));
            meta.lore(lore);
            meta.getPersistentDataContainer().set(
                    entryKey, PersistentDataType.STRING, entry.id().toString());
            display.setItemMeta(meta);
            inventory.setItem(index, display);
        }
        if (entries.isEmpty()) {
            ItemStack empty = new ItemStack(Material.CHEST);
            ItemMeta meta = empty.getItemMeta();
            meta.displayName(Component.text("Your stash is empty", NamedTextColor.GRAY));
            empty.setItemMeta(meta);
            inventory.setItem(4, empty);
        }
        if (page > 0) {
            inventory.setItem(PREVIOUS_SLOT, navigation("Previous page"));
        }
        if (page < maximumPage) {
            inventory.setItem(NEXT_SLOT, navigation("Next page"));
        }
        player.openInventory(inventory);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || !holder.owner().equals(player.getUniqueId())
                || event.getRawSlot() < 0
                || event.getRawSlot() >= event.getView().getTopInventory().getSize()) {
            return;
        }
        if (event.getRawSlot() == PREVIOUS_SLOT && holder.page() > 0) {
            open(player, holder.page() - 1);
            return;
        }
        if (event.getRawSlot() == NEXT_SLOT) {
            open(player, holder.page() + 1);
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) {
            return;
        }
        String id = clicked.getItemMeta().getPersistentDataContainer()
                .get(entryKey, PersistentDataType.STRING);
        if (id == null) {
            return;
        }
        ItemStashService.ClaimResult result;
        try {
            result = stash.claim(player.getUniqueId(), UUID.fromString(id), player.getInventory());
        } catch (IllegalArgumentException exception) {
            result = ItemStashService.ClaimResult.MISSING_OR_EXPIRED;
        }
        switch (result) {
            case CLAIMED -> player.sendMessage(Component.text(
                    "Stash item claimed.", NamedTextColor.GREEN));
            case INVENTORY_FULL -> player.sendMessage(Component.text(
                    "Free enough inventory space for the complete item first.",
                    NamedTextColor.RED));
            case MISSING_OR_EXPIRED -> player.sendMessage(Component.text(
                    "That stash item has expired or was already claimed.",
                    NamedTextColor.RED));
            case NOT_OWNER -> player.sendMessage(Component.text(
                    "That stash item does not belong to you.", NamedTextColor.RED));
            case PERSISTENCE_FAILED -> player.sendMessage(Component.text(
                    "The stash could not save that claim. Nothing was consumed; try again.",
                    NamedTextColor.RED));
        }
        open(player, holder.page());
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            stash.purgeExpired();
        }
    }

    private static String friendly(StashSourceType type) {
        return switch (type) {
            case BOSS_LEGENDARY -> "Boss Legendary";
            case BOSS_BUFF -> "Boss Buff";
            case SHOP_PURCHASE -> "Shop Purchase";
            case CLASS_ITEM -> "Class Item";
            case OTHER -> "Reward";
        };
    }

    public void close() {
        expiryTask.cancel();
    }

    private void refreshExpiredViews() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!(player.getOpenInventory().getTopInventory().getHolder()
                    instanceof Holder holder)
                    || !holder.owner().equals(player.getUniqueId())) {
                continue;
            }
            Set<UUID> current = stash.entries(player.getUniqueId()).stream()
                    .map(StashEntry::id)
                    .collect(Collectors.toUnmodifiableSet());
            if (!current.containsAll(holder.entryIds())) {
                player.sendMessage(Component.text(
                        "One or more stash items expired.", NamedTextColor.RED));
                open(player, holder.page());
            }
        }
    }

    private static ItemStack navigation(String name) {
        ItemStack item = new ItemStack(Material.ARROW);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.YELLOW));
        item.setItemMeta(meta);
        return item;
    }

    private record Holder(UUID owner, int page, Set<UUID> entryIds)
            implements InventoryHolder {
        private Holder {
            entryIds = Set.copyOf(entryIds);
        }

        @Override
        public Inventory getInventory() {
            throw new UnsupportedOperationException("GUI holder has no standalone inventory");
        }
    }
}
