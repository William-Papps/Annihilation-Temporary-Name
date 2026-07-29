package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.game.hosted.HostedGameRuleService;
import me.jadehypixel.annihilation.game.hosted.HostedGameService;
import me.jadehypixel.annihilation.game.hosted.KitBanMode;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameStateChange;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameStateChangeType;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameUiUpdateService;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiScope;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiSession;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiType;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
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

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Live revision-safe kit-ban selection for hosts and team captains. */
public final class HostedKitBanController implements Listener {
    private static final int PAGE_SIZE = 45;
    private final HostedGameService hostedGames;
    private final HostedGameRuleService rules;
    private final Supplier<List<ClassMetadata>> classes;
    private final HostedGameUiUpdateService updates;
    private final Clock clock;
    private final NamespacedKey actionKey;
    private final NamespacedKey revisionKey;

    public HostedKitBanController(
            JavaPlugin plugin,
            HostedGameService hostedGames,
            HostedGameRuleService rules,
            Supplier<List<ClassMetadata>> classes,
            HostedGameUiUpdateService updates,
            Clock clock
    ) {
        JavaPlugin checkedPlugin = Objects.requireNonNull(
                plugin, "plugin");
        this.hostedGames = Objects.requireNonNull(
                hostedGames, "hostedGames");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.classes = Objects.requireNonNull(classes, "classes");
        this.updates = Objects.requireNonNull(updates, "updates");
        this.clock = Objects.requireNonNull(clock, "clock");
        actionKey = new NamespacedKey(
                checkedPlugin, "hosted_kit_ban_action");
        revisionKey = new NamespacedKey(
                checkedPlugin, "hosted_kit_ban_revision");
    }

    public void open(Player player) {
        Player viewer = Objects.requireNonNull(player, "player");
        GameInstance game = editableGame(viewer).orElse(null);
        if (game == null || !canSelect(viewer, game)) {
            viewer.sendMessage(Component.text(
                    "You cannot select kit bans for this Hosted lobby.",
                    NamedTextColor.RED));
            return;
        }
        BanHolder holder = new BanHolder(
                viewer.getUniqueId(), game.id(), 0, game.uiRevision());
        Inventory inventory = Bukkit.createInventory(
                holder, 54, Component.text("Hosted Kit Bans"));
        render(inventory, holder, game);
        viewer.openInventory(inventory);
        updates.track(new HostedGuiSession(
                viewer.getUniqueId(),
                HostedGuiType.HOST_KIT_BANS,
                HostedGuiScope.game(game.id()),
                inventory,
                0,
                null,
                "",
                game.uiRevision(),
                clock.instant(),
                (session, refresh) -> {
                    GameInstance current = editableGame(viewer)
                            .filter(candidate -> candidate.id()
                                    .equals(holder.gameId()))
                            .orElse(null);
                    if (current == null || !canSelect(viewer, current)) {
                        renderUnavailable(session.inventory(), holder);
                    } else {
                        holder.page(session.page());
                        render(session.inventory(), holder, current);
                        session.page(holder.page());
                    }
                }));
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof BanHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || !holder.viewerId().equals(player.getUniqueId())
                || event.getRawSlot() < 0
                || event.getRawSlot() >= 54) {
            return;
        }
        String action = action(event.getCurrentItem());
        if (action == null) {
            return;
        }
        GameInstance game = editableGame(player)
                .filter(candidate ->
                        candidate.id().equals(holder.gameId()))
                .orElse(null);
        Long itemRevision = event.getCurrentItem().getItemMeta()
                .getPersistentDataContainer().get(
                        revisionKey, PersistentDataType.LONG);
        if (game == null
                || !canSelect(player, game)
                || itemRevision == null
                || itemRevision != game.uiRevision()
                || holder.revision() != game.uiRevision()) {
            if (game != null) {
                updates.refreshNow(
                        player.getUniqueId(), game.uiRevision());
            }
            reject(player, "Kit bans changed. The menu was refreshed.");
            return;
        }
        if (action.equals("previous") || action.equals("next")) {
            int delta = action.equals("previous") ? -1 : 1;
            holder.page(Math.max(0, holder.page() + delta));
            updates.refreshNow(
                    player.getUniqueId(), game.uiRevision());
            click(player);
            return;
        }
        HostedGameRuleService.ChangeResult result;
        if (action.equals("confirm")) {
            result = rules.confirmCaptainBans(
                    player.getUniqueId(), game.id());
        } else if (action.startsWith("kit:")) {
            ClassId classId = ClassId.of(
                    action.substring("kit:".length()));
            result = isHost(player, game)
                    && game.kitBans().mode()
                    == KitBanMode.HOST_SELECTED
                    ? rules.toggleHostBan(
                    player.getUniqueId(), game.id(), classId)
                    : rules.toggleCaptainBan(
                    player.getUniqueId(), game.id(), classId);
        } else {
            return;
        }
        if (!successful(result)) {
            reject(player, rejection(result));
            updates.refreshNow(
                    player.getUniqueId(), game.uiRevision());
            return;
        }
        updates.publish(HostedGameStateChange.game(
                game.id(),
                action.equals("confirm")
                        ? HostedGameStateChangeType
                        .CAPTAIN_BAN_PROGRESS_CHANGED
                        : HostedGameStateChangeType.KIT_BAN_CHANGED,
                game.uiRevision()));
        updates.refreshNow(
                player.getUniqueId(), game.uiRevision());
        player.sendActionBar(Component.text(
                action.equals("confirm")
                        ? "Your team's kit bans are confirmed."
                        : "Kit-ban selection updated.",
                NamedTextColor.GREEN));
        click(player);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder()
                instanceof BanHolder) {
            event.setCancelled(true);
        }
    }

    private void render(
            Inventory inventory,
            BanHolder holder,
            GameInstance game
    ) {
        inventory.clear();
        List<ClassMetadata> available = classes.get().stream()
                .sorted(Comparator.comparing(
                        ClassMetadata::displayName,
                        String.CASE_INSENSITIVE_ORDER))
                .toList();
        int pages = Math.max(
                1, (available.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = Math.min(holder.page(), pages - 1);
        holder.page(page);
        int from = page * PAGE_SIZE;
        int to = Math.min(available.size(), from + PAGE_SIZE);
        for (int index = from; index < to; index++) {
            ClassMetadata metadata = available.get(index);
            inventory.setItem(
                    index - from,
                    kitIcon(metadata, game));
        }
        if (page > 0) {
            inventory.setItem(45, actionItem(
                    Material.ARROW,
                    "Previous Page",
                    NamedTextColor.YELLOW,
                    List.of(),
                    "previous",
                    game.uiRevision()));
        }
        if (page + 1 < pages) {
            inventory.setItem(53, actionItem(
                    Material.ARROW,
                    "Next Page",
                    NamedTextColor.YELLOW,
                    List.of(),
                    "next",
                    game.uiRevision()));
        }
        inventory.setItem(49, progressIcon(game));
        if (game.kitBans().mode() == KitBanMode.TEAM_CAPTAINS
                && game.kitBans().captainTeam(
                holder.viewerId()).isPresent()) {
            TeamId team = game.kitBans().captainTeam(
                    holder.viewerId()).orElseThrow();
            boolean confirmed = game.kitBans()
                    .confirmedTeams().contains(team);
            inventory.setItem(50, actionItem(
                    confirmed ? Material.LIME_CONCRETE
                            : Material.YELLOW_CONCRETE,
                    confirmed ? "\u2714 Bans Confirmed"
                            : "Confirm Team Bans",
                    confirmed ? NamedTextColor.GREEN
                            : NamedTextColor.YELLOW,
                    List.of(confirmed
                            ? "This team's selection is locked."
                            : "Confirm after selecting "
                            + game.kitBans().bansPerTeam()
                            + " kit(s)."),
                    "confirm",
                    game.uiRevision()));
        }
        holder.revision(game.uiRevision());
    }

    private ItemStack kitIcon(
            ClassMetadata metadata,
            GameInstance game
    ) {
        ClassId id = metadata.id();
        Optional<TeamId> banningTeam =
                game.kitBans().selectionsByTeam().entrySet()
                        .stream()
                        .filter(entry -> entry.getValue().contains(id))
                        .map(Map.Entry::getKey)
                        .findFirst();
        boolean banned = game.kitRules().isBanned(id);
        List<String> lore = new ArrayList<>();
        lore.add(metadata.shortDescription());
        if (banned) {
            lore.add("\u2716 BANNED");
            lore.add(banningTeam
                    .map(team -> "Banned by " + team.name()
                            + " Captain")
                    .orElse("Banned by Host"));
            lore.add("Click to remove when you own this selection.");
        } else {
            lore.add("Click to ban");
        }
        Material material = Material.matchMaterial(
                metadata.iconKey());
        return actionItem(
                material == null ? Material.BARRIER : material,
                metadata.displayName(),
                banned ? NamedTextColor.RED : NamedTextColor.WHITE,
                lore,
                "kit:" + id.value(),
                game.uiRevision());
    }

    private ItemStack progressIcon(GameInstance game) {
        List<String> lore = new ArrayList<>();
        if (game.kitBans().mode() == KitBanMode.HOST_SELECTED) {
            lore.add(game.kitRules().bannedKits().size()
                    + " kit(s) banned by host");
        } else {
            for (TeamId team : game.teams().configuredTeams()) {
                int count = game.kitBans().selectionsByTeam()
                        .getOrDefault(team, Set.of()).size();
                boolean confirmed = game.kitBans()
                        .confirmedTeams().contains(team);
                lore.add(team.name() + ": " + count + "/"
                        + game.kitBans().bansPerTeam()
                        + (confirmed ? " confirmed" : " pending"));
            }
        }
        boolean ready = game.kitBans().ready(
                game.teams().configuredTeams());
        lore.add(ready
                ? "\u2714 Kit bans complete"
                : "\u2716 Kit bans incomplete");
        return namedItem(
                ready ? Material.LIME_STAINED_GLASS_PANE
                        : Material.YELLOW_STAINED_GLASS_PANE,
                "Kit Ban Progress",
                ready ? NamedTextColor.GREEN : NamedTextColor.GOLD,
                lore);
    }

    private ItemStack actionItem(
            Material material,
            String name,
            NamedTextColor color,
            List<String> lore,
            String action,
            long revision
    ) {
        ItemStack item = namedItem(material, name, color, lore);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(
                actionKey, PersistentDataType.STRING, action);
        meta.getPersistentDataContainer().set(
                revisionKey, PersistentDataType.LONG, revision);
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack namedItem(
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
                .map(line -> Component.text(
                                line, NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false))
                .toList());
        item.setItemMeta(meta);
        return item;
    }

    private void renderUnavailable(
            Inventory inventory,
            BanHolder holder
    ) {
        inventory.clear();
        holder.revision(-1L);
        inventory.setItem(22, namedItem(
                Material.BARRIER,
                "Kit Bans Unavailable",
                NamedTextColor.RED,
                List.of("This game or your selection authority changed.")));
    }

    private Optional<GameInstance> editableGame(Player player) {
        return hostedGames.currentHosted(player.getUniqueId())
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.LOBBY);
    }

    private static boolean canSelect(
            Player player,
            GameInstance game
    ) {
        return switch (game.kitBans().mode()) {
            case NONE -> false;
            case HOST_SELECTED -> isHost(player, game);
            case TEAM_CAPTAINS -> game.kitBans().captainTeam(
                    player.getUniqueId()).isPresent();
        };
    }

    private static boolean isHost(
            Player player,
            GameInstance game
    ) {
        return game.hostId().filter(
                player.getUniqueId()::equals).isPresent();
    }

    private String action(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(
                actionKey, PersistentDataType.STRING);
    }

    private static boolean successful(
            HostedGameRuleService.ChangeResult result
    ) {
        return result == HostedGameRuleService.ChangeResult.UPDATED
                || result == HostedGameRuleService.ChangeResult.ADDED
                || result == HostedGameRuleService.ChangeResult.REMOVED
                || result == HostedGameRuleService.ChangeResult.CONFIRMED;
    }

    private static String rejection(
            HostedGameRuleService.ChangeResult result
    ) {
        return switch (result) {
            case DUPLICATE_BAN ->
                    "Another team already banned that kit.";
            case BAN_LIMIT ->
                    "Your team has reached its kit-ban limit.";
            case ALREADY_CONFIRMED ->
                    "Your team's bans are already confirmed.";
            case INCOMPLETE_BANS ->
                    "Select every required ban before confirming.";
            case WRONG_MODE ->
                    "Kit-ban selection is not enabled in this mode.";
            default -> "That kit-ban action is no longer valid.";
        };
    }

    private static void reject(Player player, String message) {
        player.sendActionBar(Component.text(
                message, NamedTextColor.RED));
        player.playSound(
                player.getLocation(),
                Sound.ENTITY_VILLAGER_NO,
                0.5F,
                1.0F);
    }

    private static void click(Player player) {
        player.playSound(
                player.getLocation(),
                Sound.UI_BUTTON_CLICK,
                0.5F,
                1.2F);
    }

    private static final class BanHolder
            implements InventoryHolder {
        private final UUID viewerId;
        private final UUID gameId;
        private int page;
        private long revision;

        private BanHolder(
                UUID viewerId,
                UUID gameId,
                int page,
                long revision
        ) {
            this.viewerId = Objects.requireNonNull(
                    viewerId, "viewerId");
            this.gameId = Objects.requireNonNull(gameId, "gameId");
            this.page = page;
            this.revision = revision;
        }

        private UUID viewerId() {
            return viewerId;
        }

        private UUID gameId() {
            return gameId;
        }

        private int page() {
            return page;
        }

        private void page(int page) {
            this.page = Math.max(0, page);
        }

        private long revision() {
            return revision;
        }

        private void revision(long revision) {
            this.revision = revision;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
