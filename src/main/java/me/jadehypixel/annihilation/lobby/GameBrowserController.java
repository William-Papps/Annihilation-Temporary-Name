package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.lobby.hostedui.HostedGameUiUpdateService;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiScope;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiSession;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiType;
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
import java.util.UUID;
import java.time.Clock;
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
    private final BiConsumer<Player, GameBrowserEntry> votingSelection;
    private final BiConsumer<Player, GameBrowserEntry> gameSelection;
    private final HostedGameUiUpdateService updates;
    private final Clock clock;
    private final NamespacedKey actionKey;
    private final NamespacedKey gameIdKey;

    public GameBrowserController(
            JavaPlugin plugin,
            GameBrowserDirectory directory,
            Supplier<MenuDefinition> menuDefinition,
            Predicate<Player> visibilityBypass,
            Function<UUID, String> playerName,
            BiConsumer<Player, GameBrowserEntry> votingSelection,
            BiConsumer<Player, GameBrowserEntry> gameSelection,
            HostedGameUiUpdateService updates,
            Clock clock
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
        this.updates = Objects.requireNonNull(updates, "updates");
        this.clock = Objects.requireNonNull(clock, "clock");
        actionKey = new NamespacedKey(checkedPlugin, "game_browser_action");
        gameIdKey = new NamespacedKey(checkedPlugin, "game_browser_game_id");
    }

    public void open(Player player) {
        Player checkedPlayer = Objects.requireNonNull(player, "player");
        MenuDefinition menu = menuDefinition.get();
        BrowserHolder holder = new BrowserHolder(
                checkedPlayer.getUniqueId());
        Inventory inventory = Bukkit.createInventory(
                holder, menu.size(), menu.title());
        render(checkedPlayer, holder, inventory, 0);
        checkedPlayer.openInventory(inventory);
        updates.track(new HostedGuiSession(
                checkedPlayer.getUniqueId(),
                HostedGuiType.GAME_BROWSER,
                HostedGuiScope.browser(),
                inventory,
                holder.page(),
                null,
                "",
                0L,
                clock.instant(),
                (session, refresh) -> {
                    Player viewer = Bukkit.getPlayer(session.viewerId());
                    if (viewer != null) {
                        render(
                                viewer,
                                holder,
                                session.inventory(),
                                session.page());
                        session.page(holder.page());
                    }
                }));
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
        String navigation = holder.navigation().get(event.getRawSlot());
        if (navigation != null) {
            if (navigation.equals("previous")) {
                holder.page(Math.max(0, holder.page() - 1));
            } else if (navigation.equals("next")) {
                holder.page(holder.page() + 1);
            }
            updates.refreshNow(player.getUniqueId(), 0L);
            player.playSound(
                    player.getLocation(),
                    org.bukkit.Sound.UI_BUTTON_CLICK,
                    0.5F,
                    1.2F);
            return;
        }
        GameBrowserEntry expected = holder.entries().get(event.getRawSlot());
        if (expected == null || !matches(event.getCurrentItem(), expected)) {
            return;
        }
        boolean bypass = visibilityBypass.test(player);
        if (!directory.isCurrent(
                expected, player.getUniqueId(), bypass)) {
            updates.refreshNow(player.getUniqueId(), 0L);
            player.sendActionBar(Component.text(
                    "That game changed. The browser was refreshed.",
                    NamedTextColor.RED));
            player.playSound(
                    player.getLocation(),
                    org.bukkit.Sound.ENTITY_VILLAGER_NO,
                    0.5F,
                    1.0F);
            return;
        }
        player.closeInventory();
        switch (expected.action()) {
            case JOIN_VOTING -> votingSelection.accept(player, expected);
            case JOIN_GAME, REJOIN ->
                    gameSelection.accept(player, expected);
        }
    }

    private void render(
            Player player,
            BrowserHolder holder,
            Inventory inventory,
            int requestedPage
    ) {
        MenuDefinition menu = menuDefinition.get();
        List<GameBrowserEntry> entries = directory.entriesFor(
                player.getUniqueId(), visibilityBypass.test(player));
        List<Integer> slots = menu.contentSlots();
        int pageSize = Math.max(1, slots.size());
        int pageCount = Math.max(
                1, (entries.size() + pageSize - 1) / pageSize);
        int page = Math.min(
                Math.max(0, requestedPage), pageCount - 1);
        Map<Integer, GameBrowserEntry> visible =
                new LinkedHashMap<>();
        slots.forEach(slot -> inventory.setItem(slot, null));
        int start = page * pageSize;
        int maximum = Math.min(entries.size(), start + pageSize);
        for (int index = start; index < maximum; index++) {
            int slot = slots.get(index - start);
            GameBrowserEntry entry = entries.get(index);
            visible.put(slot, entry);
            inventory.setItem(slot, icon(entry));
        }
        if (entries.isEmpty() && !slots.isEmpty()) {
            inventory.setItem(slots.getFirst(), emptyIcon());
        }
        Map<Integer, String> navigation = new LinkedHashMap<>();
        int previousSlot = menu.size() - 9;
        int nextSlot = menu.size() - 1;
        inventory.setItem(previousSlot, null);
        inventory.setItem(nextSlot, null);
        if (page > 0) {
            navigation.put(previousSlot, "previous");
            inventory.setItem(previousSlot, navigationIcon(
                    Material.ARROW, "Previous Page"));
        }
        if (page + 1 < pageCount) {
            navigation.put(nextSlot, "next");
            inventory.setItem(nextSlot, navigationIcon(
                    Material.ARROW, "Next Page"));
        }
        holder.replace(page, visible, navigation);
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
            case REJOIN -> Material.ENDER_EYE;
            case PUBLIC_GAME -> Material.DIAMOND_SWORD;
            case VOTING -> Material.FILLED_MAP;
            case HOSTED_GAME -> Material.BLAZE_POWDER;
        };
        NamedTextColor color = switch (entry.type()) {
            case REJOIN -> NamedTextColor.GOLD;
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

    private static ItemStack navigationIcon(
            Material material,
            String name
    ) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(
                        name, NamedTextColor.YELLOW)
                .decoration(TextDecoration.ITALIC, false));
        item.setItemMeta(meta);
        return item;
    }

    private static String typeName(GameBrowserEntry entry) {
        return switch (entry.type()) {
            case REJOIN -> "Rejoin Game";
            case PUBLIC_GAME -> "Public Game";
            case VOTING -> "Map Voting";
            case HOSTED_GAME -> "Hosted Game";
        };
    }

    private static final class BrowserHolder
            implements InventoryHolder {
        private final UUID viewerId;
        private int page;
        private Map<Integer, GameBrowserEntry> entries = Map.of();
        private Map<Integer, String> navigation = Map.of();

        private BrowserHolder(UUID viewerId) {
            this.viewerId = Objects.requireNonNull(
                    viewerId, "viewerId");
        }

        private UUID viewerId() {
            return viewerId;
        }

        private int page() {
            return page;
        }

        private void page(int page) {
            this.page = Math.max(0, page);
        }

        private Map<Integer, GameBrowserEntry> entries() {
            return entries;
        }

        private Map<Integer, String> navigation() {
            return navigation;
        }

        private void replace(
                int page,
                Map<Integer, GameBrowserEntry> entries,
                Map<Integer, String> navigation
        ) {
            this.page = page;
            this.entries = Map.copyOf(entries);
            this.navigation = Map.copyOf(navigation);
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
