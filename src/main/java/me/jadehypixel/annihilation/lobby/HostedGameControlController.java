package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.hosted.HostedGameService;
import me.jadehypixel.annihilation.game.hosted.HostedGameRuleService;
import me.jadehypixel.annihilation.game.hosted.KitBanMode;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.game.modifier.GameModifierId;
import me.jadehypixel.annihilation.game.modifier.GameModifierRegistry;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;

/** Host-only controls for one pregame Hosted instance. */
public final class HostedGameControlController implements Listener {
    private final JavaPlugin plugin;
    private final HostedGameService hostedGames;
    private final HostedGameRuleService rules;
    private final MapTemplateRegistry maps;
    private final Supplier<MenuDefinition> menuDefinition;
    private final Function<UUID, String> playerName;
    private final Runnable changed;
    private final NamespacedKey actionKey;
    private final NamespacedKey gameIdKey;

    public HostedGameControlController(
            JavaPlugin plugin,
            HostedGameService hostedGames,
            HostedGameRuleService rules,
            MapTemplateRegistry maps,
            Supplier<MenuDefinition> menuDefinition,
            Function<UUID, String> playerName,
            Runnable changed
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.hostedGames = Objects.requireNonNull(
                hostedGames, "hostedGames");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.maps = Objects.requireNonNull(maps, "maps");
        this.menuDefinition = Objects.requireNonNull(
                menuDefinition, "menuDefinition");
        this.playerName = Objects.requireNonNull(
                playerName, "playerName");
        this.changed = Objects.requireNonNull(changed, "changed");
        actionKey = new NamespacedKey(plugin, "hosted_control_action");
        gameIdKey = new NamespacedKey(plugin, "hosted_control_game");
    }

    public void open(Player host) {
        Optional<GameInstance> game = hostedGames.controlledBy(
                Objects.requireNonNull(host, "host").getUniqueId());
        if (game.isEmpty()) {
            host.sendMessage(Component.text(
                    "You do not currently control one Hosted game.",
                    NamedTextColor.RED));
            return;
        }
        open(host, game.orElseThrow());
    }

    public void open(Player host, GameInstance game) {
        Player checkedHost = Objects.requireNonNull(host, "host");
        GameInstance checkedGame = Objects.requireNonNull(game, "game");
        if (!validHost(checkedHost, checkedGame)
                || checkedGame.lifecycle() != GameLifecycleState.LOBBY) {
            checkedHost.sendMessage(Component.text(
                    "Those Hosted controls are no longer available.",
                    NamedTextColor.RED));
            return;
        }
        openControls(checkedHost, checkedGame);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof ControlHolder holder)) {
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
                event.getCurrentItem(), action, holder.gameId())) {
            return;
        }
        GameInstance game = hostedGames.controlledBy(
                        player.getUniqueId())
                .filter(candidate ->
                        candidate.id().equals(holder.gameId()))
                .orElse(null);
        if (game == null
                || game.lifecycle() != GameLifecycleState.LOBBY) {
            player.closeInventory();
            player.sendMessage(Component.text(
                    "Those Hosted controls are no longer available.",
                    NamedTextColor.RED));
            return;
        }
        dispatch(player, game, action);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder()
                instanceof ControlHolder) {
            event.setCancelled(true);
        }
    }

    private void dispatch(
            Player host,
            GameInstance game,
            String action
    ) {
        switch (action) {
            case "toggle-visibility" -> {
                GameVisibility next =
                        game.visibility() == GameVisibility.PUBLIC
                                ? GameVisibility.WHITELISTED
                                : GameVisibility.PUBLIC;
                HostedGameService.HostChangeStatus result =
                        hostedGames.setVisibility(
                                host.getUniqueId(), game.id(), next);
                if (result
                        == HostedGameService.HostChangeStatus.UPDATED) {
                    changed.run();
                    openControls(host, game);
                } else {
                    host.closeInventory();
                    sendChangeFailure(host, result);
                }
            }
            case "whitelist" -> {
                host.closeInventory();
                sendWhitelist(host, game);
            }
            case "teams" -> {
                host.closeInventory();
                host.sendMessage(Component.text(
                        "Team assignments: " + game.teams().assignments(),
                        NamedTextColor.AQUA));
                host.sendMessage(Component.text(
                        "Captains: " + game.kitBans().captains(),
                        NamedTextColor.AQUA));
                host.sendMessage(Component.text(
                        "Use /hostgame team <player> <team> and "
                                + "/hostgame captain <team> <player>.",
                        NamedTextColor.YELLOW));
            }
            case "rules" -> {
                openRules(host, game);
            }
            case "start" -> start(host, game);
            case "rule-nexus" -> changeNexusPreset(host, game);
            case "rule-kits" -> apply(host, game,
                    rules.setAllKitsUnlocked(
                            host.getUniqueId(),
                            game.id(),
                            !game.kitRules().allKitsUnlocked()));
            case "rule-ban-mode" -> apply(host, game,
                    rules.setBanMode(
                            host.getUniqueId(),
                            game.id(),
                            nextBanMode(game.kitBans().mode())));
            case "rule-ban-count" -> changeBanCount(host, game);
            case "rule-double" -> toggleModifier(
                    host, game,
                    GameModifierRegistry.DOUBLE_NEXUS_DAMAGE_PHASE_5);
            case "rule-bleed" -> toggleModifier(
                    host, game,
                    GameModifierRegistry.PHASE_5_NEXUS_BLEED);
            case "rule-latejoin" -> apply(host, game,
                    rules.setAllowLateJoining(
                            host.getUniqueId(),
                            game.id(),
                            !game.allowLateJoining()));
            case "cancel" -> openCancelConfirmation(host, game);
            case "cancel-confirm" -> cancel(host, game);
            case "cancel-back" -> openControls(host, game);
            default -> {
            }
        }
    }

    private void openRules(Player host, GameInstance game) {
        MenuDefinition menu = menuDefinition.get();
        List<Integer> slots = menu.contentSlots();
        if (slots.size() < 7) {
            throw new IllegalStateException(
                    "Hosted rules menu requires seven content slots");
        }
        Map<Integer, String> actions = new LinkedHashMap<>();
        ControlHolder holder = new ControlHolder(
                host.getUniqueId(), game.id(), actions);
        Inventory inventory = Bukkit.createInventory(
                holder, menu.size(), Component.text("Hosted Game Rules"));
        int nexus = game.nexuses().snapshot().values().stream()
                .findFirst().orElseThrow().startingHealth();
        addAction(inventory, actions, slots.get(0),
                Material.BEACON, "Nexus Health: " + nexus,
                NamedTextColor.LIGHT_PURPLE,
                List.of("Cycle 25 / 50 / 75 / 100 / 150",
                        "Custom: /hostgame nexus <health>"),
                "rule-nexus", game.id());
        addAction(inventory, actions, slots.get(1),
                Material.CHEST, "Kit Access",
                NamedTextColor.AQUA,
                List.of(game.kitRules().allKitsUnlocked()
                        ? "All registered kits unlocked"
                        : "Normal owned/access rules"),
                "rule-kits", game.id());
        addAction(inventory, actions, slots.get(2),
                Material.BARRIER, "Ban Mode",
                NamedTextColor.RED,
                List.of(game.kitBans().mode().name(),
                        "Cycle none / host / captains"),
                "rule-ban-mode", game.id());
        addAction(inventory, actions, slots.get(3),
                Material.PAPER, "Captain Bans Per Team",
                NamedTextColor.YELLOW,
                List.of(Integer.toString(game.kitBans().bansPerTeam()),
                        "Captains use /hostgame ban <kit>"),
                "rule-ban-count", game.id());
        addAction(inventory, actions, slots.get(4),
                Material.DIAMOND_PICKAXE, "Double Phase-5 Nexus Damage",
                NamedTextColor.GOLD,
                List.of(enabled(game,
                        GameModifierRegistry.DOUBLE_NEXUS_DAMAGE_PHASE_5)),
                "rule-double", game.id());
        addAction(inventory, actions, slots.get(5),
                Material.REDSTONE, "Phase-5 Nexus Bleed",
                NamedTextColor.DARK_RED,
                List.of(enabled(game,
                        GameModifierRegistry.PHASE_5_NEXUS_BLEED)),
                "rule-bleed", game.id());
        addAction(inventory, actions, slots.get(6),
                Material.ENDER_PEARL, "Late Joining",
                NamedTextColor.GREEN,
                List.of(game.allowLateJoining() ? "Enabled" : "Disabled"),
                "rule-latejoin", game.id());
        holder.replaceActions(actions);
        host.openInventory(inventory);
    }

    private void changeNexusPreset(Player host, GameInstance game) {
        int current = game.nexuses().snapshot().values().stream()
                .findFirst().orElseThrow().startingHealth();
        int[] presets = {25, 50, 75, 100, 150};
        int next = presets[0];
        for (int preset : presets) {
            if (preset > current) {
                next = preset;
                break;
            }
        }
        try {
            apply(host, game, rules.setNexusHealth(
                    host.getUniqueId(), game.id(), next));
        } catch (IllegalArgumentException exception) {
            host.sendMessage(Component.text(
                    exception.getMessage(), NamedTextColor.RED));
        }
    }

    private void changeBanCount(Player host, GameInstance game) {
        int maximum = hostedGames.settings().maximumBansPerTeam();
        int next = game.kitBans().bansPerTeam() >= maximum
                ? 1 : game.kitBans().bansPerTeam() + 1;
        apply(host, game, rules.setBansPerTeam(
                host.getUniqueId(), game.id(), next));
    }

    private void toggleModifier(
            Player host,
            GameInstance game,
            GameModifierId id
    ) {
        apply(host, game, rules.setModifier(
                host.getUniqueId(),
                game.id(),
                id,
                !game.modifiers().contains(id.value())));
    }

    private void apply(
            Player host,
            GameInstance game,
            HostedGameRuleService.ChangeResult result
    ) {
        if (result == HostedGameRuleService.ChangeResult.UPDATED
                || result == HostedGameRuleService.ChangeResult.NO_CHANGE) {
            changed.run();
            openRules(host, game);
            return;
        }
        host.closeInventory();
        host.sendMessage(Component.text(
                "Hosted rule change rejected: "
                        + result.name().toLowerCase()
                        .replace('_', ' '),
                NamedTextColor.RED));
    }

    private static KitBanMode nextBanMode(KitBanMode current) {
        return switch (current) {
            case NONE -> KitBanMode.HOST_SELECTED;
            case HOST_SELECTED -> KitBanMode.TEAM_CAPTAINS;
            case TEAM_CAPTAINS -> KitBanMode.NONE;
        };
    }

    private static String enabled(
            GameInstance game,
            GameModifierId id
    ) {
        return game.modifiers().contains(id.value())
                ? "Enabled" : "Disabled";
    }

    private void openControls(Player host, GameInstance game) {
        MenuDefinition menu = menuDefinition.get();
        if (menu.contentSlots().size() < 7) {
            throw new IllegalStateException(
                    "Hosted controls menu requires seven content slots");
        }
        List<Integer> slots = menu.contentSlots();
        Map<Integer, String> actions = new LinkedHashMap<>();
        ControlHolder holder = new ControlHolder(
                host.getUniqueId(), game.id(), actions);
        Inventory inventory = Bukkit.createInventory(
                holder, menu.size(), menu.title());
        String mapName = maps.require(
                game.mapTemplateId()).displayName();
        inventory.setItem(slots.get(0), plainItem(
                Material.WRITABLE_BOOK,
                "Hosted Lobby",
                NamedTextColor.GOLD,
                List.of(
                        "Map: " + mapName,
                        "Players: " + game.participants().size(),
                        "Visibility: " + game.visibility().name(),
                        "ID: " + game.displayId())));
        addAction(
                inventory,
                actions,
                slots.get(1),
                Material.ENDER_EYE,
                "Toggle Visibility",
                NamedTextColor.AQUA,
                List.of(
                        "Current: " + game.visibility().name(),
                        "Public uses no server whitelist",
                        "Whitelisted access is instance-only"),
                "toggle-visibility",
                game.id());
        addAction(
                inventory,
                actions,
                slots.get(2),
                Material.NAME_TAG,
                "Manage Whitelist",
                NamedTextColor.GREEN,
                List.of(
                        game.whitelist().size() + " invited players",
                        "Click for command help and current list"),
                "whitelist",
                game.id());
        addAction(
                inventory,
                actions,
                slots.get(3),
                Material.PLAYER_HEAD,
                "Manage Teams and Captains",
                NamedTextColor.AQUA,
                List.of(
                        game.teams().assignments().size()
                                + " team assignments",
                        game.kitBans().captains().size()
                                + " captains assigned"),
                "teams",
                game.id());
        addAction(
                inventory,
                actions,
                slots.get(4),
                Material.IRON_SWORD,
                "Kit Rules and Modifiers",
                NamedTextColor.AQUA,
                List.of(
                        "Kit access: "
                                + (game.kitRules().allKitsUnlocked()
                                ? "ALL" : "OWNED"),
                        "Ban mode: " + game.kitBans().mode(),
                        "Modifiers: "
                                + game.modifiers().enabled().size()),
                "rules",
                game.id());
        addAction(
                inventory,
                actions,
                slots.get(5),
                Material.LIME_CONCRETE,
                "Start Game",
                NamedTextColor.YELLOW,
                List.of("Validate every instance-owned rule"),
                "start",
                game.id());
        addAction(
                inventory,
                actions,
                slots.get(6),
                Material.BARRIER,
                "Cancel Hosted Lobby",
                NamedTextColor.RED,
                List.of("Requires confirmation"),
                "cancel",
                game.id());
        holder.replaceActions(actions);
        host.openInventory(inventory);
    }

    private void start(Player host, GameInstance game) {
        HostedGameRuleService.StartResult result = rules.start(
                host.getUniqueId(), game.id(), false);
        if (result.status()
                == HostedGameRuleService.StartStatus.INVALID) {
            host.sendMessage(Component.text(
                    "Cannot start: " + result.validation().issues(),
                    NamedTextColor.RED));
            return;
        }
        if (result.status()
                == HostedGameRuleService.StartStatus.RUNTIME_UNAVAILABLE) {
            host.sendMessage(Component.text(
                    "Rules are valid, but the isolated Hosted gameplay "
                            + "runtime is not enabled in this build.",
                    NamedTextColor.YELLOW));
            return;
        }
        if (result.status()
                == HostedGameRuleService.StartStatus.STARTED) {
            host.closeInventory();
            changed.run();
            return;
        }
        host.sendMessage(Component.text(
                "The Hosted game could not start safely.",
                NamedTextColor.RED));
    }

    private void openCancelConfirmation(
            Player host,
            GameInstance game
    ) {
        MenuDefinition menu = menuDefinition.get();
        Map<Integer, String> actions = new LinkedHashMap<>();
        ControlHolder holder = new ControlHolder(
                host.getUniqueId(), game.id(), actions);
        Inventory inventory = Bukkit.createInventory(
                holder,
                menu.size(),
                Component.text("Cancel Hosted Lobby?"));
        int backSlot = menu.contentSlots().get(2);
        int confirmSlot = menu.contentSlots().get(4);
        addAction(
                inventory,
                actions,
                backSlot,
                Material.ARROW,
                "Keep Hosted Lobby",
                NamedTextColor.GREEN,
                List.of(),
                "cancel-back",
                game.id());
        addAction(
                inventory,
                actions,
                confirmSlot,
                Material.RED_CONCRETE,
                "Confirm Cancellation",
                NamedTextColor.RED,
                List.of(
                        "Returns all online members to lobby",
                        "Unloads and deletes the isolated world"),
                "cancel-confirm",
                game.id());
        holder.replaceActions(actions);
        host.openInventory(inventory);
    }

    private void cancel(Player host, GameInstance game) {
        try {
            HostedGameService.CancelStatus result = hostedGames.cancel(
                    host.getUniqueId(), game.id());
            if (result == HostedGameService.CancelStatus.CANCELLED) {
                host.closeInventory();
                host.sendMessage(Component.text(
                        "Hosted lobby cancelled and cleaned up.",
                        NamedTextColor.GREEN));
                changed.run();
                return;
            }
            host.closeInventory();
            host.sendMessage(Component.text(
                    result == HostedGameService.CancelStatus.NOT_HOST
                            ? "You no longer control that Hosted game."
                            : "Hosted settings are locked after the game starts.",
                    NamedTextColor.RED));
        } catch (RuntimeException failure) {
            plugin.getLogger().log(
                    Level.SEVERE,
                    "Could not cleanly cancel Hosted game " + game.id(),
                    failure);
            host.closeInventory();
            host.sendMessage(Component.text(
                    "The Hosted lobby could not be cleaned safely. "
                            + "An administrator should inspect the instance.",
                    NamedTextColor.RED));
        }
    }

    private void sendWhitelist(Player host, GameInstance game) {
        host.sendMessage(Component.text(
                "Use /hostgame whitelist add <player> or "
                        + "/hostgame whitelist remove <player>.",
                NamedTextColor.YELLOW));
        List<String> names = game.whitelist().stream()
                .map(playerName)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
        host.sendMessage(Component.text(
                names.isEmpty()
                        ? "Instance whitelist: empty"
                        : "Instance whitelist: " + String.join(", ", names),
                NamedTextColor.GRAY));
    }

    private void addAction(
            Inventory inventory,
            Map<Integer, String> actions,
            int slot,
            Material material,
            String name,
            NamedTextColor color,
            List<String> lore,
            String action,
            UUID gameId
    ) {
        actions.put(slot, action);
        ItemStack item = plainItem(material, name, color, lore);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(
                actionKey, PersistentDataType.STRING, action);
        meta.getPersistentDataContainer().set(
                gameIdKey, PersistentDataType.STRING, gameId.toString());
        item.setItemMeta(meta);
        inventory.setItem(slot, item);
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
            UUID gameId
    ) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return action.equals(meta.getPersistentDataContainer().get(
                actionKey, PersistentDataType.STRING))
                && gameId.toString().equals(
                meta.getPersistentDataContainer().get(
                        gameIdKey, PersistentDataType.STRING));
    }

    private static boolean validHost(Player host, GameInstance game) {
        return game.category() == GameCategory.HOSTED
                && game.hostId().filter(
                host.getUniqueId()::equals).isPresent();
    }

    private static void sendChangeFailure(
            Player host,
            HostedGameService.HostChangeStatus result
    ) {
        String message = switch (result) {
            case UPDATED, NO_CHANGE -> "No Hosted setting changed.";
            case GAME_UNAVAILABLE ->
                    "That Hosted game is no longer available.";
            case NOT_HOST ->
                    "You do not control that Hosted game.";
            case SETTINGS_LOCKED ->
                    "Hosted settings are locked after start.";
        };
        host.sendMessage(Component.text(message, NamedTextColor.RED));
    }

    private static final class ControlHolder
            implements InventoryHolder {
        private final UUID hostId;
        private final UUID gameId;
        private Map<Integer, String> actions;

        private ControlHolder(
                UUID hostId,
                UUID gameId,
                Map<Integer, String> actions
        ) {
            this.hostId = Objects.requireNonNull(hostId, "hostId");
            this.gameId = Objects.requireNonNull(gameId, "gameId");
            this.actions = Map.copyOf(Objects.requireNonNull(
                    actions, "actions"));
        }

        private UUID hostId() {
            return hostId;
        }

        private UUID gameId() {
            return gameId;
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
