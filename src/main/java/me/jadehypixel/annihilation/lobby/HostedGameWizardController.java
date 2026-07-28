package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.hosted.HostedGameDraftService;
import me.jadehypixel.annihilation.game.hosted.HostedGameService;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.map.MapTemplate;
import me.jadehypixel.annihilation.map.MapTemplateRegistry;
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

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Level;

/** Secure three-step Hosted map, visibility, and review wizard. */
public final class HostedGameWizardController implements Listener {
    private final JavaPlugin plugin;
    private final HostedGameDraftService drafts;
    private final HostedGameService hostedGames;
    private final MapTemplateRegistry maps;
    private final Predicate<Player> creationPermission;
    private final Supplier<MenuDefinition> mapMenu;
    private final Supplier<MenuDefinition> visibilityMenu;
    private final Supplier<MenuDefinition> reviewMenu;
    private final BiConsumer<Player, GameInstance> created;
    private final java.util.function.Consumer<Player> existingControls;
    private final NamespacedKey actionKey;
    private final NamespacedKey draftIdKey;
    private final NamespacedKey revisionKey;

    public HostedGameWizardController(
            JavaPlugin plugin,
            HostedGameDraftService drafts,
            HostedGameService hostedGames,
            MapTemplateRegistry maps,
            Predicate<Player> creationPermission,
            Supplier<MenuDefinition> mapMenu,
            Supplier<MenuDefinition> visibilityMenu,
            Supplier<MenuDefinition> reviewMenu,
            BiConsumer<Player, GameInstance> created,
            java.util.function.Consumer<Player> existingControls
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.drafts = Objects.requireNonNull(drafts, "drafts");
        this.hostedGames = Objects.requireNonNull(
                hostedGames, "hostedGames");
        this.maps = Objects.requireNonNull(maps, "maps");
        this.creationPermission = Objects.requireNonNull(
                creationPermission, "creationPermission");
        this.mapMenu = Objects.requireNonNull(mapMenu, "mapMenu");
        this.visibilityMenu = Objects.requireNonNull(
                visibilityMenu, "visibilityMenu");
        this.reviewMenu = Objects.requireNonNull(reviewMenu, "reviewMenu");
        this.created = Objects.requireNonNull(created, "created");
        this.existingControls = Objects.requireNonNull(
                existingControls, "existingControls");
        actionKey = new NamespacedKey(plugin, "hosted_wizard_action");
        draftIdKey = new NamespacedKey(plugin, "hosted_wizard_draft");
        revisionKey = new NamespacedKey(plugin, "hosted_wizard_revision");
    }

    public void open(Player player) {
        Player checked = Objects.requireNonNull(player, "player");
        if (!creationPermission.test(checked)) {
            checked.sendMessage(Component.text(
                    "You do not have permission to host a game.",
                    NamedTextColor.RED));
            return;
        }
        HostedGameService.DraftStart result = hostedGames.beginDraft(
                checked.getUniqueId());
        if (result.status()
                == HostedGameService.DraftStartStatus.STARTED) {
            openMap(checked, result.draft().orElseThrow());
            return;
        }
        if (result.status()
                == HostedGameService.DraftStartStatus.PLAYER_LIMIT
                || result.status()
                == HostedGameService.DraftStartStatus.ALREADY_IN_GAME
                && hostedGames.controlledBy(
                checked.getUniqueId()).isPresent()) {
            existingControls.accept(checked);
            return;
        }
        checked.sendMessage(Component.text(
                draftBlockedMessage(result.status()),
                NamedTextColor.RED));
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof WizardHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || !holder.hostId().equals(player.getUniqueId())
                || event.getRawSlot() < 0
                || event.getRawSlot()
                >= event.getView().getTopInventory().getSize()) {
            return;
        }
        String action = holder.actions().get(event.getRawSlot());
        if (action == null
                || !matches(
                event.getCurrentItem(), action, holder.snapshot())) {
            return;
        }
        HostedGameDraftService.Snapshot current;
        try {
            current = drafts.requireCurrent(
                    holder.hostId(),
                    holder.snapshot().id(),
                    holder.snapshot().revision());
        } catch (HostedGameDraftService.StaleDraftException exception) {
            player.closeInventory();
            player.sendMessage(Component.text(
                    "That Hosted game draft expired or changed.",
                    NamedTextColor.RED));
            return;
        }
        dispatch(player, current, action);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder()
                instanceof WizardHolder) {
            event.setCancelled(true);
        }
    }

    private void dispatch(
            Player player,
            HostedGameDraftService.Snapshot draft,
            String action
    ) {
        try {
            if (action.startsWith("map:")) {
                HostedGameDraftService.Snapshot updated =
                        drafts.selectMap(
                                player.getUniqueId(),
                                draft.id(),
                                draft.revision(),
                                action.substring("map:".length()));
                openVisibility(player, updated);
                return;
            }
            if (action.startsWith("visibility:")) {
                HostedGameDraftService.Snapshot updated =
                        drafts.selectVisibility(
                                player.getUniqueId(),
                                draft.id(),
                                draft.revision(),
                                GameVisibility.valueOf(action.substring(
                                        "visibility:".length())));
                openReview(player, updated);
                return;
            }
            switch (action) {
                case "back:map" -> openMap(player, draft);
                case "back:visibility" ->
                        openVisibility(player, draft);
                case "cancel" -> {
                    drafts.remove(
                            player.getUniqueId(),
                            draft.id(),
                            draft.revision());
                    player.closeInventory();
                    player.sendMessage(Component.text(
                            "Hosted game draft cancelled.",
                            NamedTextColor.GRAY));
                }
                case "confirm" -> confirm(player, draft);
                default -> {
                }
            }
        } catch (HostedGameDraftService.StaleDraftException exception) {
            player.closeInventory();
            player.sendMessage(Component.text(
                    "That Hosted game draft expired or changed.",
                    NamedTextColor.RED));
        }
    }

    private void confirm(
            Player player,
            HostedGameDraftService.Snapshot draft
    ) {
        HostedGameService.CreationResult result = hostedGames.confirm(
                player.getUniqueId(), draft.id(), draft.revision());
        if (result.status() == HostedGameService.CreationStatus.CREATED) {
            player.closeInventory();
            created.accept(player, result.game().orElseThrow());
            return;
        }
        result.failure().ifPresent(failure -> plugin.getLogger().log(
                Level.SEVERE,
                "Could not create Hosted game for "
                        + player.getUniqueId(),
                failure));
        player.sendMessage(Component.text(
                creationFailureMessage(result),
                NamedTextColor.RED));
    }

    private void openMap(
            Player player,
            HostedGameDraftService.Snapshot draft
    ) {
        MenuDefinition menu = mapMenu.get();
        Map<Integer, String> actions = new LinkedHashMap<>();
        WizardHolder holder = new WizardHolder(
                player.getUniqueId(),
                draft,
                Screen.MAP,
                actions);
        Inventory inventory = Bukkit.createInventory(
                holder, menu.size(), menu.title());
        List<Integer> slots = menu.contentSlots();
        int index = 0;
        for (MapTemplate map : maps.all()) {
            if (index >= slots.size()) {
                break;
            }
            int slot = slots.get(index++);
            if (!map.enabled()) {
                inventory.setItem(slot, plainItem(
                        Material.BARRIER,
                        map.displayName(),
                        NamedTextColor.RED,
                        List.of("Unavailable")));
                continue;
            }
            String action = "map:" + map.id();
            actions.put(slot, action);
            inventory.setItem(slot, taggedItem(
                    Material.FILLED_MAP,
                    map.displayName(),
                    NamedTextColor.GREEN,
                    List.of(
                            "Teams: " + map.definition().teams().size(),
                            "Recommended players: not configured",
                            draft.mapId().filter(map.id()::equals)
                                    .map(ignored -> "Currently selected")
                                    .orElse("Click to select")),
                    action,
                    draft));
        }
        int cancelSlot = menu.size() - 1;
        actions.put(cancelSlot, "cancel");
        inventory.setItem(cancelSlot, taggedItem(
                Material.BARRIER,
                "Cancel Draft",
                NamedTextColor.RED,
                List.of("Discard this draft"),
                "cancel",
                draft));
        holder.replaceActions(actions);
        player.openInventory(inventory);
    }

    private void openVisibility(
            Player player,
            HostedGameDraftService.Snapshot draft
    ) {
        if (!draft.complete()) {
            openMap(player, draft);
            return;
        }
        MenuDefinition menu = visibilityMenu.get();
        List<Integer> slots = menu.contentSlots();
        Map<Integer, String> actions = new LinkedHashMap<>();
        WizardHolder holder = new WizardHolder(
                player.getUniqueId(),
                draft,
                Screen.VISIBILITY,
                actions);
        Inventory inventory = Bukkit.createInventory(
                holder, menu.size(), menu.title());
        int publicSlot = slots.getFirst();
        int privateSlot = slots.getLast();
        addVisibility(
                inventory, actions, publicSlot, GameVisibility.PUBLIC, draft);
        addVisibility(
                inventory,
                actions,
                privateSlot,
                GameVisibility.WHITELISTED,
                draft);
        int backSlot = menu.size() - 9;
        actions.put(backSlot, "back:map");
        inventory.setItem(backSlot, taggedItem(
                Material.ARROW,
                "Back to Maps",
                NamedTextColor.YELLOW,
                List.of(),
                "back:map",
                draft));
        int cancelSlot = menu.size() - 1;
        actions.put(cancelSlot, "cancel");
        inventory.setItem(cancelSlot, taggedItem(
                Material.BARRIER,
                "Cancel Draft",
                NamedTextColor.RED,
                List.of(),
                "cancel",
                draft));
        holder.replaceActions(actions);
        player.openInventory(inventory);
    }

    private void openReview(
            Player player,
            HostedGameDraftService.Snapshot draft
    ) {
        if (!draft.complete()) {
            openMap(player, draft);
            return;
        }
        MenuDefinition menu = reviewMenu.get();
        Map<Integer, String> actions = new LinkedHashMap<>();
        WizardHolder holder = new WizardHolder(
                player.getUniqueId(),
                draft,
                Screen.REVIEW,
                actions);
        Inventory inventory = Bukkit.createInventory(
                holder, menu.size(), menu.title());
        String mapName = maps.require(
                draft.mapId().orElseThrow()).displayName();
        inventory.setItem(
                menu.contentSlots().getFirst(),
                plainItem(
                        Material.WRITABLE_BOOK,
                        "Hosted Game Review",
                        NamedTextColor.GOLD,
                        List.of(
                                "Map: " + mapName,
                                "Visibility: " + draft.visibility().name(),
                                "Nexus/rules: default (Milestone 7)",
                                "World is created only after confirmation")));
        int confirmSlot = menu.contentSlots().getLast();
        actions.put(confirmSlot, "confirm");
        inventory.setItem(confirmSlot, taggedItem(
                Material.LIME_CONCRETE,
                "Create Hosted Lobby",
                NamedTextColor.GREEN,
                List.of("Clone an isolated map world"),
                "confirm",
                draft));
        int backSlot = menu.size() - 9;
        actions.put(backSlot, "back:visibility");
        inventory.setItem(backSlot, taggedItem(
                Material.ARROW,
                "Back to Visibility",
                NamedTextColor.YELLOW,
                List.of(),
                "back:visibility",
                draft));
        int cancelSlot = menu.size() - 1;
        actions.put(cancelSlot, "cancel");
        inventory.setItem(cancelSlot, taggedItem(
                Material.BARRIER,
                "Cancel Draft",
                NamedTextColor.RED,
                List.of(),
                "cancel",
                draft));
        holder.replaceActions(actions);
        player.openInventory(inventory);
    }

    private void addVisibility(
            Inventory inventory,
            Map<Integer, String> actions,
            int slot,
            GameVisibility visibility,
            HostedGameDraftService.Snapshot draft
    ) {
        String action = "visibility:" + visibility.name();
        actions.put(slot, action);
        List<String> lore = visibility == GameVisibility.PUBLIC
                ? List.of(
                "Visible and joinable by everyone",
                selectedLine(draft, visibility))
                : List.of(
                "Visible only to host, invited players, and bypass staff",
                "Uses only this game's temporary whitelist",
                selectedLine(draft, visibility));
        inventory.setItem(slot, taggedItem(
                visibility == GameVisibility.PUBLIC
                        ? Material.ENDER_EYE : Material.IRON_DOOR,
                visibility == GameVisibility.PUBLIC
                        ? "Public Hosted Game"
                        : "Whitelisted Hosted Game",
                visibility == GameVisibility.PUBLIC
                        ? NamedTextColor.GREEN : NamedTextColor.AQUA,
                lore,
                action,
                draft));
    }

    private ItemStack taggedItem(
            Material material,
            String name,
            NamedTextColor color,
            List<String> lore,
            String action,
            HostedGameDraftService.Snapshot draft
    ) {
        ItemStack item = plainItem(material, name, color, lore);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(
                actionKey, PersistentDataType.STRING, action);
        meta.getPersistentDataContainer().set(
                draftIdKey,
                PersistentDataType.STRING,
                draft.id().toString());
        meta.getPersistentDataContainer().set(
                revisionKey,
                PersistentDataType.LONG,
                draft.revision());
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack plainItem(
            Material material,
            String name,
            NamedTextColor color,
            List<String> lore
    ) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, color)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(lore.stream()
                .map(line -> Component.text(line, NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false))
                .toList());
        item.setItemMeta(meta);
        return item;
    }

    private boolean matches(
            ItemStack item,
            String action,
            HostedGameDraftService.Snapshot draft
    ) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return action.equals(meta.getPersistentDataContainer().get(
                actionKey, PersistentDataType.STRING))
                && draft.id().toString().equals(
                meta.getPersistentDataContainer().get(
                        draftIdKey, PersistentDataType.STRING))
                && Long.valueOf(draft.revision()).equals(
                meta.getPersistentDataContainer().get(
                        revisionKey, PersistentDataType.LONG));
    }

    private static String selectedLine(
            HostedGameDraftService.Snapshot draft,
            GameVisibility visibility
    ) {
        return draft.visibility() == visibility
                ? "Currently selected"
                : "Click to select";
    }

    private static String draftBlockedMessage(
            HostedGameService.DraftStartStatus status
    ) {
        return switch (status) {
            case DISABLED -> "Hosted games are currently disabled.";
            case GLOBAL_LIMIT ->
                    "The server has reached its Hosted game limit.";
            case PLAYER_LIMIT ->
                    "You already host the maximum number of games.";
            case ALREADY_IN_GAME ->
                    "Leave your current game before creating another.";
            case CREATION_COOLDOWN ->
                    "Hosted game creation is still on cooldown.";
            case STARTED -> throw new IllegalStateException(
                    "STARTED is not a blocked status");
        };
    }

    private static String creationFailureMessage(
            HostedGameService.CreationResult result
    ) {
        return switch (result.status()) {
            case DISABLED -> "Hosted games are currently disabled.";
            case STALE_DRAFT ->
                    "That Hosted game draft expired or changed.";
            case INCOMPLETE_DRAFT ->
                    "Select a map before creating the Hosted game.";
            case GLOBAL_LIMIT ->
                    "The server has reached its Hosted game limit.";
            case PLAYER_LIMIT ->
                    "You already host the maximum number of games.";
            case ALREADY_IN_GAME ->
                    "Leave your current game before creating another.";
            case CREATION_COOLDOWN ->
                    "Create another Hosted game in "
                            + wholeSeconds(result.retryAfter()) + " seconds.";
            case PROVISION_FAILED ->
                    "The isolated Hosted world could not be created. "
                            + "No game was registered.";
            case CREATED -> throw new IllegalStateException(
                    "CREATED is not a failure");
        };
    }

    private static long wholeSeconds(Duration duration) {
        return Math.max(
                1L,
                (long) Math.ceil(duration.toMillis() / 1000.0D));
    }

    private enum Screen {
        MAP,
        VISIBILITY,
        REVIEW
    }

    private static final class WizardHolder implements InventoryHolder {
        private final UUID hostId;
        private final HostedGameDraftService.Snapshot snapshot;
        private final Screen screen;
        private Map<Integer, String> actions;

        private WizardHolder(
                UUID hostId,
                HostedGameDraftService.Snapshot snapshot,
                Screen screen,
                Map<Integer, String> actions
        ) {
            this.hostId = Objects.requireNonNull(hostId, "hostId");
            this.snapshot = Objects.requireNonNull(snapshot, "snapshot");
            this.screen = Objects.requireNonNull(screen, "screen");
            this.actions = Map.copyOf(Objects.requireNonNull(
                    actions, "actions"));
        }

        private UUID hostId() {
            return hostId;
        }

        private HostedGameDraftService.Snapshot snapshot() {
            return snapshot;
        }

        @SuppressWarnings("unused")
        private Screen screen() {
            return screen;
        }

        private Map<Integer, String> actions() {
            return actions;
        }

        private void replaceActions(Map<Integer, String> actions) {
            this.actions = Map.copyOf(Objects.requireNonNull(
                    actions, "actions"));
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
