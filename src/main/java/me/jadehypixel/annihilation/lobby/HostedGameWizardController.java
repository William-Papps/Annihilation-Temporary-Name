package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.hosted.HostedGameDraftService;
import me.jadehypixel.annihilation.game.hosted.HostedGameService;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameStateChange;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameStateChangeType;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameUiUpdateService;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiScope;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiSession;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiType;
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
import java.time.Clock;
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
    private final HostedGameUiUpdateService updates;
    private final Clock clock;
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
            java.util.function.Consumer<Player> existingControls,
            HostedGameUiUpdateService updates,
            Clock clock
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
        this.updates = Objects.requireNonNull(updates, "updates");
        this.clock = Objects.requireNonNull(clock, "clock");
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
            HostedGameDraftService.Snapshot authoritative =
                    drafts.current(holder.hostId())
                            .filter(snapshot -> snapshot.id().equals(
                                    holder.snapshot().id()))
                            .orElse(null);
            if (authoritative == null) {
                renderUnavailable(
                        event.getView().getTopInventory(),
                        holder);
            } else {
                holder.snapshot(authoritative);
                updates.refreshNow(
                        player.getUniqueId(),
                        authoritative.revision());
            }
            player.sendActionBar(Component.text(
                    "This setting changed. The menu was refreshed.",
                    NamedTextColor.YELLOW));
            player.playSound(
                    player.getLocation(),
                    org.bukkit.Sound.ENTITY_VILLAGER_NO,
                    0.5F,
                    1.0F);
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
                publishDraft(
                        updated, HostedGameStateChangeType.MAP_CHANGED);
                updates.refreshNow(
                        player.getUniqueId(), updated.revision());
                feedback(
                        player,
                        "Map selected: "
                                + maps.require(updated.mapId()
                                .orElseThrow()).displayName(),
                        true);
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
                publishDraft(
                        updated,
                        HostedGameStateChangeType.VISIBILITY_CHANGED);
                updates.refreshNow(
                        player.getUniqueId(), updated.revision());
                feedback(
                        player,
                        "Visibility: " + updated.visibility().name(),
                        true);
                return;
            }
            switch (action) {
                case "next:visibility" ->
                        openVisibility(player, draft);
                case "next:review" -> openReview(player, draft);
                case "back:map" -> openMap(player, draft);
                case "back:visibility" ->
                        openVisibility(player, draft);
                case "cancel" -> {
                    drafts.remove(
                            player.getUniqueId(),
                            draft.id(),
                            draft.revision());
                    updates.removeScope(
                            HostedGuiScope.draft(draft.id()));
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
            HostedGameDraftService.Snapshot authoritative =
                    drafts.current(player.getUniqueId())
                            .filter(snapshot -> snapshot.id().equals(
                                    draft.id()))
                            .orElse(null);
            if (authoritative != null) {
                updates.refreshNow(
                        player.getUniqueId(),
                        authoritative.revision());
            }
            player.sendActionBar(Component.text(
                    "This setting changed. The menu was refreshed.",
                    NamedTextColor.YELLOW));
        }
    }

    private void confirm(
            Player player,
            HostedGameDraftService.Snapshot draft
    ) {
        HostedGameService.CreationResult result = hostedGames.confirm(
                player.getUniqueId(), draft.id(), draft.revision());
        if (result.status() == HostedGameService.CreationStatus.CREATED) {
            updates.removeScope(HostedGuiScope.draft(draft.id()));
            updates.publish(HostedGameStateChange.browser(
                    HostedGameStateChangeType.GAME_CREATED));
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
        WizardHolder holder = new WizardHolder(
                player.getUniqueId(),
                draft,
                Screen.MAP,
                Map.of());
        Inventory inventory = Bukkit.createInventory(
                holder, menu.size(), menu.title());
        renderMap(holder, inventory, draft);
        player.openInventory(inventory);
        track(player, holder, inventory);
    }

    private void renderMap(
            WizardHolder holder,
            Inventory inventory,
            HostedGameDraftService.Snapshot draft
    ) {
        clear(inventory);
        MenuDefinition menu = mapMenu.get();
        Map<Integer, String> actions = new LinkedHashMap<>();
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
            boolean selected = draft.mapId().filter(
                    map.id()::equals).isPresent();
            inventory.setItem(slot, taggedItem(
                    Material.FILLED_MAP,
                    map.displayName(),
                    selected
                            ? NamedTextColor.GREEN
                            : NamedTextColor.WHITE,
                    List.of(
                            "Teams: " + map.definition().teams().size(),
                            "Recommended players: not configured",
                            selected
                                    ? "\u2714 Selected"
                                    : "Click to select"),
                    action,
                    draft,
                    selected));
        }
        int nextSlot = menu.size() - 2;
        if (draft.complete()) {
            actions.put(nextSlot, "next:visibility");
            inventory.setItem(nextSlot, taggedItem(
                    Material.LIME_DYE,
                    "Continue to Visibility",
                    NamedTextColor.GREEN,
                    List.of("\u2714 Map selected"),
                    "next:visibility",
                    draft,
                    true));
        }
        int cancelSlot = menu.size() - 1;
        actions.put(cancelSlot, "cancel");
        inventory.setItem(cancelSlot, taggedItem(
                Material.BARRIER,
                "Cancel Draft",
                NamedTextColor.RED,
                List.of("Discard this draft"),
                "cancel",
                draft,
                false));
        holder.snapshot(draft);
        holder.replaceActions(actions);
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
        WizardHolder holder = new WizardHolder(
                player.getUniqueId(),
                draft,
                Screen.VISIBILITY,
                Map.of());
        Inventory inventory = Bukkit.createInventory(
                holder, menu.size(), menu.title());
        renderVisibility(holder, inventory, draft);
        player.openInventory(inventory);
        track(player, holder, inventory);
    }

    private void renderVisibility(
            WizardHolder holder,
            Inventory inventory,
            HostedGameDraftService.Snapshot draft
    ) {
        clear(inventory);
        MenuDefinition menu = visibilityMenu.get();
        List<Integer> slots = menu.contentSlots();
        Map<Integer, String> actions = new LinkedHashMap<>();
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
                draft,
                false));
        int nextSlot = menu.size() - 2;
        actions.put(nextSlot, "next:review");
        inventory.setItem(nextSlot, taggedItem(
                Material.LIME_DYE,
                "Review Hosted Game",
                NamedTextColor.GREEN,
                List.of("\u2714 Visibility selected"),
                "next:review",
                draft,
                true));
        int cancelSlot = menu.size() - 1;
        actions.put(cancelSlot, "cancel");
        inventory.setItem(cancelSlot, taggedItem(
                Material.BARRIER,
                "Cancel Draft",
                NamedTextColor.RED,
                List.of(),
                "cancel",
                draft,
                false));
        holder.snapshot(draft);
        holder.replaceActions(actions);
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
        WizardHolder holder = new WizardHolder(
                player.getUniqueId(),
                draft,
                Screen.REVIEW,
                Map.of());
        Inventory inventory = Bukkit.createInventory(
                holder, menu.size(), menu.title());
        renderReview(holder, inventory, draft);
        player.openInventory(inventory);
        track(player, holder, inventory);
    }

    private void renderReview(
            WizardHolder holder,
            Inventory inventory,
            HostedGameDraftService.Snapshot draft
    ) {
        clear(inventory);
        MenuDefinition menu = reviewMenu.get();
        Map<Integer, String> actions = new LinkedHashMap<>();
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
                                "Nexus HP: server default",
                                "Kit rules: server default",
                                "Modifiers: server defaults",
                                "Late joining: server default",
                                "\u2714 Ready to create",
                                "World is created only after confirmation")));
        int confirmSlot = menu.contentSlots().getLast();
        actions.put(confirmSlot, "confirm");
        inventory.setItem(confirmSlot, taggedItem(
                Material.LIME_CONCRETE,
                "Create Hosted Lobby",
                NamedTextColor.GREEN,
                List.of("Clone an isolated map world"),
                "confirm",
                draft,
                true));
        int backSlot = menu.size() - 9;
        actions.put(backSlot, "back:visibility");
        inventory.setItem(backSlot, taggedItem(
                Material.ARROW,
                "Back to Visibility",
                NamedTextColor.YELLOW,
                List.of(),
                "back:visibility",
                draft,
                false));
        int cancelSlot = menu.size() - 1;
        actions.put(cancelSlot, "cancel");
        inventory.setItem(cancelSlot, taggedItem(
                Material.BARRIER,
                "Cancel Draft",
                NamedTextColor.RED,
                List.of(),
                "cancel",
                draft,
                false));
        holder.snapshot(draft);
        holder.replaceActions(actions);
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
        boolean selected = draft.visibility() == visibility;
        List<String> lore = visibility == GameVisibility.PUBLIC
                ? List.of(
                "Visible and joinable by everyone",
                selected
                        ? "\u2714 Selected"
                        : "Click to select")
                : List.of(
                "Visible only to host, invited players, and bypass staff",
                "Uses only this game's temporary whitelist",
                selected
                        ? "\u2714 Selected"
                        : "Click to select");
        inventory.setItem(slot, taggedItem(
                visibility == GameVisibility.PUBLIC
                        ? Material.ENDER_EYE : Material.IRON_DOOR,
                visibility == GameVisibility.PUBLIC
                        ? "Public Hosted Game"
                        : "Whitelisted Hosted Game",
                selected
                        ? NamedTextColor.GREEN
                        : NamedTextColor.WHITE,
                lore,
                action,
                draft,
                selected));
    }

    private ItemStack taggedItem(
            Material material,
            String name,
            NamedTextColor color,
            List<String> lore,
            String action,
            HostedGameDraftService.Snapshot draft
    ) {
        return taggedItem(
                material, name, color, lore, action, draft, false);
    }

    private ItemStack taggedItem(
            Material material,
            String name,
            NamedTextColor color,
            List<String> lore,
            String action,
            HostedGameDraftService.Snapshot draft,
            boolean glowing
    ) {
        ItemStack item = plainItem(material, name, color, lore);
        ItemMeta meta = item.getItemMeta();
        meta.setEnchantmentGlintOverride(glowing);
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

    private void track(
            Player player,
            WizardHolder holder,
            Inventory inventory
    ) {
        updates.track(new HostedGuiSession(
                player.getUniqueId(),
                guiType(holder.screen()),
                HostedGuiScope.draft(holder.snapshot().id()),
                inventory,
                0,
                null,
                "",
                holder.snapshot().revision(),
                clock.instant(),
                (session, refresh) -> {
                    HostedGameDraftService.Snapshot current =
                            drafts.current(holder.hostId())
                                    .filter(snapshot -> snapshot.id()
                                            .equals(holder.snapshot().id()))
                                    .orElse(null);
                    if (current == null) {
                        renderUnavailable(
                                session.inventory(), holder);
                        return;
                    }
                    holder.snapshot(current);
                    renderScreen(holder, session.inventory(), current);
                }));
    }

    private void renderScreen(
            WizardHolder holder,
            Inventory inventory,
            HostedGameDraftService.Snapshot draft
    ) {
        switch (holder.screen()) {
            case MAP -> renderMap(holder, inventory, draft);
            case VISIBILITY ->
                    renderVisibility(holder, inventory, draft);
            case REVIEW -> renderReview(holder, inventory, draft);
        }
    }

    private static HostedGuiType guiType(Screen screen) {
        return switch (screen) {
            case MAP -> HostedGuiType.WIZARD_MAP;
            case VISIBILITY ->
                    HostedGuiType.WIZARD_VISIBILITY;
            case REVIEW -> HostedGuiType.WIZARD_REVIEW;
        };
    }

    private static void clear(Inventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, null);
        }
    }

    private void renderUnavailable(
            Inventory inventory,
            WizardHolder holder
    ) {
        clear(inventory);
        holder.replaceActions(Map.of());
        int slot = inventory.getSize() / 2;
        inventory.setItem(slot, plainItem(
                Material.BARRIER,
                "Draft Unavailable",
                NamedTextColor.RED,
                List.of(
                        "This Hosted draft expired or was deleted.",
                        "Close this menu and start a new draft.")));
    }

    private void publishDraft(
            HostedGameDraftService.Snapshot draft,
            HostedGameStateChangeType type
    ) {
        updates.publish(HostedGameStateChange.draft(
                draft.id(), type, draft.revision()));
    }

    private static void feedback(
            Player player,
            String message,
            boolean positive
    ) {
        player.sendActionBar(Component.text(
                message,
                positive
                        ? NamedTextColor.GREEN
                        : NamedTextColor.RED));
        player.playSound(
                player.getLocation(),
                positive
                        ? org.bukkit.Sound.UI_BUTTON_CLICK
                        : org.bukkit.Sound.ENTITY_VILLAGER_NO,
                0.5F,
                positive ? 1.2F : 1.0F);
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
        private HostedGameDraftService.Snapshot snapshot;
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

        private void snapshot(
                HostedGameDraftService.Snapshot snapshot
        ) {
            this.snapshot = Objects.requireNonNull(snapshot, "snapshot");
        }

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
