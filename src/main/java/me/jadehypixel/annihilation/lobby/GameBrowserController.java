package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.presentation.MenuDefinition;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Secure dynamic GUI over the authoritative game registry. */
public final class GameBrowserController implements Listener {
    private final GameBrowserDirectory directory;
    private final Supplier<MenuDefinition> menuDefinition;
    private final Predicate<Player> visibilityBypass;
    private final Function<UUID, String> playerName;
    private final BiConsumer<Player, GameInstance> votingSelection;
    private final BiConsumer<Player, GameInstance> gameSelection;
    private final NamespacedKey actionKey;
    private final NamespacedKey gameIdKey;

    public GameBrowserController(
            JavaPlugin plugin,
            GameBrowserDirectory directory,
            Supplier<MenuDefinition> menuDefinition,
            Predicate<Player> visibilityBypass,
            Function<UUID, String> playerName,
            BiConsumer<Player, GameInstance> votingSelection,
            BiConsumer<Player, GameInstance> gameSelection
    ) {
        JavaPlugin checkedPlugin = Objects.requireNonNull(plugin, "plugin");
        this.directory = Objects.requireNonNull(directory, "directory");
        this.menuDefinition = Objects.requireNonNull(
                menuDefinition, "menuDefinition");
        this.visibilityBypass = Objects.requireNonNull(
                visibilityBypass, "visibilityBypass");
        this.playerName = Objects.requireNonNull(playerName, "playerName");
        this.votingSelection = Objects.requireNonNull(
                votingSelection, "votingSelection");
        this.gameSelection = Objects.requireNonNull(
                gameSelection, "gameSelection");
        actionKey = new NamespacedKey(checkedPlugin, "game_browser_action");
        gameIdKey = new NamespacedKey(checkedPlugin, "game_browser_game_id");
    }

    public void open(Player player) {
        Player checkedPlayer = Objects.requireNonNull(player, "player");
        MenuDefinition menu = menuDefinition.get();
        List<GameBrowserEntry> entries = directory.entriesFor(
                checkedPlayer.getUniqueId(),
                visibilityBypass.test(checkedPlayer));
        List<Integer> slots = menu.contentSlots();
        Map<Integer, GameBrowserEntry> visible = new LinkedHashMap<>();
        int maximum = Math.min(entries.size(), slots.size());
        for (int index = 0; index < maximum; index++) {
            int slot = slots.get(index);
            GameBrowserEntry entry = entries.get(index);
            visible.put(slot, entry);
        }
        BrowserHolder holder = new BrowserHolder(
                checkedPlayer.getUniqueId(), Map.copyOf(visible));
        Inventory inventory = Bukkit.createInventory(
                holder, menu.size(), menu.title());
        for (Map.Entry<Integer, GameBrowserEntry> displayed
                : visible.entrySet()) {
            GameBrowserEntry entry = displayed.getValue();
            inventory.setItem(displayed.getKey(), icon(entry));
        }
        if (entries.isEmpty() && !slots.isEmpty()) {
            inventory.setItem(slots.getFirst(), emptyIcon());
        }
        checkedPlayer.openInventory(inventory);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof BrowserHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || !holder.viewerId().equals(player.getUniqueId())
                || event.getRawSlot() < 0
                || event.getRawSlot()
                >= event.getView().getTopInventory().getSize()) {
            return;
        }
        GameBrowserEntry expected = holder.entries().get(event.getRawSlot());
        if (expected == null || !matches(event.getCurrentItem(), expected)) {
            return;
        }
        boolean bypass = visibilityBypass.test(player);
        if (!directory.isCurrent(
                expected, player.getUniqueId(), bypass)) {
            player.closeInventory();
            player.sendMessage(Component.text(
                    "That game is no longer available.",
                    NamedTextColor.RED));
            return;
        }
        Optional<GameInstance> current = directory.find(expected.gameId());
        if (current.isEmpty()) {
            player.closeInventory();
            return;
        }
        player.closeInventory();
        switch (expected.action()) {
            case JOIN_VOTING -> votingSelection.accept(player, current.get());
            case JOIN_GAME -> gameSelection.accept(player, current.get());
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder()
                instanceof BrowserHolder) {
            event.setCancelled(true);
        }
    }

    private ItemStack icon(GameBrowserEntry entry) {
        Material material = switch (entry.type()) {
            case PUBLIC_GAME -> Material.DIAMOND_SWORD;
            case VOTING -> Material.FILLED_MAP;
            case HOSTED_GAME -> Material.BLAZE_POWDER;
        };
        NamedTextColor color = switch (entry.type()) {
            case PUBLIC_GAME -> NamedTextColor.AQUA;
            case VOTING -> NamedTextColor.GREEN;
            case HOSTED_GAME -> NamedTextColor.LIGHT_PURPLE;
        };
        ItemStack icon = new ItemStack(material);
        ItemMeta meta = icon.getItemMeta();
        meta.displayName(Component.text(
                        entry.mapDisplayName(), color)
                .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(
                        typeName(entry), NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text(
                        entry.status(), NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text(
                        entry.playerCount() + " players",
                        NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false));
        if (entry.type() == GameBrowserEntry.Type.HOSTED_GAME) {
            entry.hostId().ifPresent(host -> lore.add(Component.text(
                            "Hosted by " + playerName.apply(host),
                            NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false)));
            lore.add(Component.text(
                            "Visibility: "
                                    + entry.visibility().name().toLowerCase(),
                            NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false));
        }
        lore.add(Component.empty());
        lore.add(Component.text(
                        "Click to select", NamedTextColor.YELLOW)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(
                actionKey,
                PersistentDataType.STRING,
                entry.action().name());
        meta.getPersistentDataContainer().set(
                gameIdKey,
                PersistentDataType.STRING,
                entry.gameId().toString());
        icon.setItemMeta(meta);
        return icon;
    }

    private boolean matches(ItemStack item, GameBrowserEntry expected) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return expected.action().name().equals(
                meta.getPersistentDataContainer().get(
                        actionKey, PersistentDataType.STRING))
                && expected.gameId().toString().equals(
                meta.getPersistentDataContainer().get(
                        gameIdKey, PersistentDataType.STRING));
    }

    private static ItemStack emptyIcon() {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(
                        "No games available", NamedTextColor.RED)
                .decoration(TextDecoration.ITALIC, false));
        item.setItemMeta(meta);
        return item;
    }

    private static String typeName(GameBrowserEntry entry) {
        return switch (entry.type()) {
            case PUBLIC_GAME -> "Public Game";
            case VOTING -> "Map Voting";
            case HOSTED_GAME -> "Hosted Game";
        };
    }

    private record BrowserHolder(
            UUID viewerId,
            Map<Integer, GameBrowserEntry> entries
    ) implements InventoryHolder {
        private BrowserHolder {
            Objects.requireNonNull(viewerId, "viewerId");
            entries = Objects.requireNonNull(entries, "entries");
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
