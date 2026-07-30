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
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameStateChange;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameStateChangeType;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameUiUpdateService;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiScope;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiSession;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiType;
import me.jadehypixel.annihilation.map.MapTemplateRegistry;
import me.jadehypixel.annihilation.presentation.MenuDefinition;
import me.jadehypixel.annihilation.team.TeamId;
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
import org.bukkit.event.inventory.ClickType;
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
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.time.Clock;

/** Host-only controls for one pregame Hosted instance. */
public final class HostedGameControlController implements Listener {
    private final JavaPlugin plugin;
    private final HostedGameService hostedGames;
    private final HostedGameRuleService rules;
    private final MapTemplateRegistry maps;
    private final Supplier<MenuDefinition> menuDefinition;
    private final Function<UUID, String> playerName;
    private final Runnable changed;
    private final Consumer<Player> kitBanMenu;
    private final HostedGameUiUpdateService updates;
    private final Clock clock;
    private final NamespacedKey actionKey;
    private final NamespacedKey gameIdKey;
    private final NamespacedKey revisionKey;

    public HostedGameControlController(
            JavaPlugin plugin,
            HostedGameService hostedGames,
            HostedGameRuleService rules,
            MapTemplateRegistry maps,
            Supplier<MenuDefinition> menuDefinition,
            Function<UUID, String> playerName,
            Runnable changed,
            Consumer<Player> kitBanMenu,
            HostedGameUiUpdateService updates,
            Clock clock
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
        this.kitBanMenu = Objects.requireNonNull(
                kitBanMenu, "kitBanMenu");
        this.updates = Objects.requireNonNull(updates, "updates");
        this.clock = Objects.requireNonNull(clock, "clock");
        actionKey = new NamespacedKey(plugin, "hosted_control_action");
        gameIdKey = new NamespacedKey(plugin, "hosted_control_game");
        revisionKey = new NamespacedKey(
                plugin, "hosted_control_revision");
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
                event.getCurrentItem(),
                action,
                holder.gameId(),
                holder.revision())) {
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
        if (holder.revision() != game.uiRevision()) {
            updates.refreshNow(
                    player.getUniqueId(), game.uiRevision());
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
        dispatch(player, game, action, event.getClick());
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
            String action,
            ClickType click
    ) {
        if (action.startsWith("open-team:")) {
            openTeamPlayers(
                    host,
                    game,
                    TeamId.valueOf(action.substring(
                            "open-team:".length())));
            return;
        }
        if (action.startsWith("team-player:")) {
            String[] parts = action.split(":", 3);
            if (parts.length == 3) {
                changeTeamPlayer(
                        host,
                        game,
                        TeamId.valueOf(parts[1]),
                        UUID.fromString(parts[2]),
                        click.isRightClick());
            }
            return;
        }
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
                    publish(
                            game,
                            HostedGameStateChangeType
                                    .VISIBILITY_CHANGED,
                            host);
                } else {
                    host.closeInventory();
                    sendChangeFailure(host, result);
                }
            }
            case "whitelist" -> {
                openWhitelist(host, game);
            }
            case "teams" -> {
                openTeams(host, game);
            }
            case "rules" -> {
                openRules(host, game);
            }
            case "start" -> start(host, game);
            case "rule-nexus" ->
                    changeNexusHealth(host, game, click);
            case "rule-kits" -> apply(host, game,
                    rules.setAllKitsUnlocked(
                            host.getUniqueId(),
                            game.id(),
                            !game.kitRules().allKitsUnlocked()));
            case "rule-ban-mode" -> {
                if (click.isShiftClick()
                        && game.kitBans().mode()
                        != KitBanMode.NONE) {
                    kitBanMenu.accept(host);
                } else {
                    apply(host, game,
                            rules.setBanMode(
                                    host.getUniqueId(),
                                    game.id(),
                                    nextBanMode(
                                            game.kitBans().mode())));
                }
            }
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
            case "back-controls" -> openControls(host, game);
            default -> {
            }
        }
    }

    private void openRules(Player host, GameInstance game) {
        openScreen(host, game, Screen.RULES);
    }

    private void renderRules(
            Inventory inventory,
            ControlHolder holder,
            GameInstance game
    ) {
        MenuDefinition menu = menuDefinition.get();
        List<Integer> slots = menu.contentSlots();
        if (slots.size() < 7) {
            throw new IllegalStateException(
                    "Hosted rules menu requires seven content slots");
        }
        Map<Integer, String> actions = new LinkedHashMap<>();
        clear(inventory);
        int nexus = game.nexuses().snapshot().values().stream()
                .findFirst().orElseThrow().startingHealth();
        addAction(inventory, actions, slots.get(0),
                Material.BEACON, "Nexus Health: " + nexus,
                NamedTextColor.LIGHT_PURPLE,
                List.of(
                        "Left-click: +5",
                        "Right-click: -5",
                        "Shift-left: +25",
                        "Shift-right: -25",
                        "Range: " + hostedGames.settings()
                                .minimumNexusHealth()
                                + "-" + hostedGames.settings()
                                .maximumNexusHealth()),
                "rule-nexus", game);
        boolean allKits = game.kitRules().allKitsUnlocked();
        addAction(inventory, actions, slots.get(1),
                allKits ? Material.LIME_DYE : Material.GRAY_DYE,
                "Kit Access",
                allKits ? NamedTextColor.GREEN : NamedTextColor.GRAY,
                List.of(stateLine(allKits),
                        allKits
                                ? "Every registered kit is available."
                                : "Players use their normal kit access."),
                "rule-kits", game, allKits);
        addAction(inventory, actions, slots.get(2),
                Material.BARRIER, "Ban Mode",
                NamedTextColor.RED,
                List.of(game.kitBans().mode().name(),
                        "Click: cycle none / host / captains",
                        "Shift-click: manage active bans"),
                "rule-ban-mode", game);
        addAction(inventory, actions, slots.get(3),
                Material.PAPER, "Captain Bans Per Team",
                NamedTextColor.YELLOW,
                List.of(Integer.toString(game.kitBans().bansPerTeam()),
                        "Captains use /hostgame ban <kit>"),
                "rule-ban-count", game);
        boolean doubleDamage = game.modifiers().contains(
                GameModifierRegistry.DOUBLE_NEXUS_DAMAGE_PHASE_5.value());
        addAction(inventory, actions, slots.get(4),
                doubleDamage ? Material.DIAMOND_PICKAXE
                        : Material.STONE_PICKAXE,
                "Double Phase-5 Nexus Damage",
                doubleDamage ? NamedTextColor.GREEN
                        : NamedTextColor.GRAY,
                List.of(stateLine(doubleDamage),
                        "Nexus attacks deal 2x damage in Phase 5."),
                "rule-double", game, doubleDamage);
        boolean bleed = game.modifiers().contains(
                GameModifierRegistry.PHASE_5_NEXUS_BLEED.value());
        addAction(inventory, actions, slots.get(5),
                Material.REDSTONE, "Phase-5 Nexus Bleed",
                bleed ? NamedTextColor.GREEN : NamedTextColor.GRAY,
                List.of(stateLine(bleed),
                        "Living Nexuses lose 1 HP every 2 minutes",
                        "from Phase 5."),
                "rule-bleed", game, bleed);
        boolean lateJoin = game.allowLateJoining();
        addAction(inventory, actions, slots.get(6),
                lateJoin ? Material.ENDER_PEARL : Material.ENDER_EYE,
                "Late Joining",
                lateJoin ? NamedTextColor.GREEN : NamedTextColor.GRAY,
                List.of(stateLine(lateJoin),
                        lateJoin
                                ? "Players may join after the match starts."
                                : "The roster locks when the match starts."),
                "rule-latejoin", game, lateJoin);
        holder.replaceActions(actions);
        holder.revision(game.uiRevision());
    }

    private void changeNexusHealth(
            Player host,
            GameInstance game,
            ClickType click
    ) {
        int current = game.nexuses().snapshot().values().stream()
                .findFirst().orElseThrow().startingHealth();
        int delta = switch (click) {
            case SHIFT_LEFT -> 25;
            case SHIFT_RIGHT -> -25;
            case RIGHT -> -5;
            default -> 5;
        };
        int next = Math.max(
                hostedGames.settings().minimumNexusHealth(),
                Math.min(
                        hostedGames.settings().maximumNexusHealth(),
                        current + delta));
        if (next == current) {
            host.sendActionBar(Component.text(
                    "Starting Nexus Health is already at its limit.",
                    NamedTextColor.RED));
            feedback(host, false);
            return;
        }
        try {
            apply(host, game, rules.setNexusHealth(
                    host.getUniqueId(), game.id(), next));
            host.sendActionBar(Component.text(
                    "Starting Nexus Health: " + next + " HP",
                    NamedTextColor.GREEN));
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
                || result == HostedGameRuleService.ChangeResult.NO_CHANGE
                || result == HostedGameRuleService.ChangeResult.ADDED
                || result == HostedGameRuleService.ChangeResult.REMOVED
                || result == HostedGameRuleService.ChangeResult.CONFIRMED) {
            publish(game, HostedGameStateChangeType.FULL_REFRESH, host);
            changed.run();
            return;
        }
        host.sendActionBar(Component.text(
                "Hosted rule change rejected: "
                        + result.name().toLowerCase()
                        .replace('_', ' '),
                NamedTextColor.RED));
        feedback(host, false);
    }

    private static KitBanMode nextBanMode(KitBanMode current) {
        return switch (current) {
            case NONE -> KitBanMode.HOST_SELECTED;
            case HOST_SELECTED -> KitBanMode.TEAM_CAPTAINS;
            case TEAM_CAPTAINS -> KitBanMode.NONE;
        };
    }

    private void openControls(Player host, GameInstance game) {
        openScreen(host, game, Screen.CONTROLS);
    }

    private void renderControls(
            Inventory inventory,
            ControlHolder holder,
            GameInstance game
    ) {
        MenuDefinition menu = menuDefinition.get();
        if (menu.contentSlots().size() < 7) {
            throw new IllegalStateException(
                    "Hosted controls menu requires seven content slots");
        }
        List<Integer> slots = menu.contentSlots();
        Map<Integer, String> actions = new LinkedHashMap<>();
        clear(inventory);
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
                game);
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
                game);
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
                game);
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
                game);
        HostedGameRuleService.StartValidation validation =
                rules.validateStart(
                        holder.hostId(), game.id(), false);
        List<String> startLore = new ArrayList<>();
        if (validation.ready()) {
            startLore.add("✓ Ready to start");
            startLore.add("All Hosted rules are valid.");
        } else {
            startLore.add("✗ Cannot start yet");
            validation.issues().stream()
                    .map(HostedGameControlController::issueText)
                    .forEach(startLore::add);
        }
        addAction(
                inventory,
                actions,
                slots.get(5),
                validation.ready()
                        ? Material.LIME_CONCRETE
                        : Material.RED_CONCRETE,
                validation.ready() ? "Start Game" : "Cannot Start",
                validation.ready()
                        ? NamedTextColor.GREEN : NamedTextColor.RED,
                startLore,
                "start",
                game,
                validation.ready());
        addAction(
                inventory,
                actions,
                slots.get(6),
                Material.BARRIER,
                "Cancel Hosted Lobby",
                NamedTextColor.RED,
                List.of("Requires confirmation"),
                "cancel",
                game);
        holder.replaceActions(actions);
        holder.revision(game.uiRevision());
    }

    private void start(Player host, GameInstance game) {
        HostedGameRuleService.StartResult result = rules.start(
                host.getUniqueId(), game.id(), false);
        if (result.status()
                == HostedGameRuleService.StartStatus.INVALID) {
            host.sendActionBar(Component.text(
                    "Cannot start yet. Review the red checklist.",
                    NamedTextColor.RED));
            updates.refreshNow(
                    host.getUniqueId(), game.uiRevision());
            feedback(host, false);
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
            updates.publish(HostedGameStateChange.game(
                    game.id(),
                    HostedGameStateChangeType.GAME_STATE_CHANGED,
                    game.uiRevision()));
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
        openScreen(host, game, Screen.CANCEL_CONFIRMATION);
    }

    private void renderCancelConfirmation(
            Inventory inventory,
            ControlHolder holder,
            GameInstance game
    ) {
        MenuDefinition menu = menuDefinition.get();
        Map<Integer, String> actions = new LinkedHashMap<>();
        clear(inventory);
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
                game);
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
                game);
        holder.replaceActions(actions);
        holder.revision(game.uiRevision());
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
                updates.publish(HostedGameStateChange.game(
                        game.id(),
                        HostedGameStateChangeType.GAME_DELETED,
                        game.uiRevision()));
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

    private void openWhitelist(Player host, GameInstance game) {
        openScreen(host, game, Screen.WHITELIST);
    }

    private void renderWhitelist(
            Inventory inventory,
            ControlHolder holder,
            GameInstance game
    ) {
        MenuDefinition menu = menuDefinition.get();
        clear(inventory);
        Map<Integer, String> actions = new LinkedHashMap<>();
        List<String> names = game.whitelist().stream()
                .map(playerName)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
        List<String> lore = new ArrayList<>();
        lore.add(game.whitelist().size() + " invited player(s)");
        if (names.isEmpty()) {
            lore.add("No players are currently invited.");
        } else {
            names.stream().limit(12).forEach(lore::add);
            if (names.size() > 12) {
                lore.add("...and " + (names.size() - 12) + " more");
            }
        }
        lore.add("");
        lore.add("/hostgame whitelist add <player>");
        lore.add("/hostgame whitelist remove <player>");
        inventory.setItem(menu.contentSlots().get(2), plainItem(
                Material.NAME_TAG,
                "Instance Whitelist",
                NamedTextColor.GREEN,
                lore));
        addAction(
                inventory,
                actions,
                menu.contentSlots().get(6),
                Material.ARROW,
                "Back to Controls",
                NamedTextColor.YELLOW,
                List.of(),
                "back-controls",
                game);
        holder.replaceActions(actions);
        holder.revision(game.uiRevision());
    }

    private void openTeams(Player host, GameInstance game) {
        openScreen(host, game, Screen.TEAMS);
    }

    private void openTeamPlayers(
            Player host,
            GameInstance game,
            TeamId team
    ) {
        openScreen(host, game, Screen.TEAM_PLAYERS, team);
    }

    private void renderTeams(
            Inventory inventory,
            ControlHolder holder,
            GameInstance game
    ) {
        MenuDefinition menu = menuDefinition.get();
        clear(inventory);
        Map<Integer, String> actions = new LinkedHashMap<>();
        List<Integer> slots = menu.contentSlots();
        int index = 0;
        for (var team : game.teams().configuredTeams()) {
            if (index >= Math.max(0, slots.size() - 1)) {
                break;
            }
            List<String> lore = new ArrayList<>();
            lore.add("Players: "
                    + game.teams().teamSizes().getOrDefault(team, 0));
            UUID captain = game.kitBans().captains().get(team);
            lore.add("Captain: " + (captain == null
                    ? "not assigned" : playerName.apply(captain)));
            game.teams().assignments().entrySet().stream()
                    .filter(entry -> entry.getValue().equals(team))
                    .map(Map.Entry::getKey)
                    .map(playerName)
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .limit(8)
                    .forEach(lore::add);
            lore.add("");
            lore.add("Click to assign players or choose a captain.");
            addAction(
                    inventory,
                    actions,
                    slots.get(index++),
                    teamMaterial(team),
                    displayTeam(team) + " Team",
                    teamColor(team),
                    lore,
                    "open-team:" + team.name(),
                    game);
        }
        if (slots.size() > index) {
            inventory.setItem(slots.get(index), plainItem(
                    Material.PAPER,
                    "Team Management",
                    NamedTextColor.YELLOW,
                    List.of(
                            "Choose a team, then click a player.",
                            "Left-click: assign to that team",
                            "Right-click: make team captain")));
        }
        addAction(
                inventory,
                actions,
                slots.get(slots.size() - 1),
                Material.ARROW,
                "Back to Controls",
                NamedTextColor.YELLOW,
                List.of(),
                "back-controls",
                game);
        holder.replaceActions(actions);
        holder.revision(game.uiRevision());
    }

    private void renderTeamPlayers(
            Inventory inventory,
            ControlHolder holder,
            GameInstance game
    ) {
        TeamId team = Objects.requireNonNull(
                holder.selectedTeam(),
                "Team player screen is missing a team");
        clear(inventory);
        Map<Integer, String> actions = new LinkedHashMap<>();
        List<UUID> participants = game.participants().stream()
                .sorted(java.util.Comparator.comparing(
                        playerName,
                        String.CASE_INSENSITIVE_ORDER))
                .toList();
        int backSlot = inventory.getSize() - 1;
        int slot = 0;
        UUID currentCaptain = game.kitBans().captains().get(team);
        for (UUID playerId : participants) {
            if (slot >= backSlot) {
                break;
            }
            TeamId assigned = game.teams().teamOf(playerId)
                    .orElse(null);
            boolean captain = playerId.equals(currentCaptain);
            List<String> lore = new ArrayList<>();
            lore.add("Current team: "
                    + (assigned == null
                    ? "unassigned" : displayTeam(assigned)));
            if (captain) {
                lore.add("Current " + displayTeam(team)
                        + " captain");
            }
            lore.add("");
            lore.add("Left-click: assign to "
                    + displayTeam(team));
            lore.add("Right-click: make captain");
            addAction(
                    inventory,
                    actions,
                    slot++,
                    captain ? Material.GOLDEN_HELMET
                            : Material.PLAYER_HEAD,
                    playerName.apply(playerId),
                    captain ? NamedTextColor.GOLD
                            : assigned == team
                            ? teamColor(team)
                            : NamedTextColor.WHITE,
                    lore,
                    "team-player:" + team.name()
                            + ":" + playerId,
                    game,
                    captain);
        }
        addAction(
                inventory,
                actions,
                backSlot,
                Material.ARROW,
                "Back to Teams",
                NamedTextColor.YELLOW,
                List.of(),
                "teams",
                game);
        holder.replaceActions(actions);
        holder.revision(game.uiRevision());
    }

    private void changeTeamPlayer(
            Player host,
            GameInstance game,
            TeamId team,
            UUID playerId,
            boolean captain
    ) {
        HostedGameRuleService.ChangeResult assigned =
                rules.assignTeam(
                        host.getUniqueId(),
                        game.id(),
                        playerId,
                        team);
        if (!successful(assigned)) {
            apply(host, game, assigned);
            return;
        }
        if (captain) {
            HostedGameRuleService.ChangeResult captainResult =
                    rules.assignCaptain(
                            host.getUniqueId(),
                            game.id(),
                            team,
                            playerId);
            if (!successful(captainResult)) {
                apply(host, game, captainResult);
                return;
            }
        }
        publish(
                game,
                HostedGameStateChangeType.FULL_REFRESH,
                host);
        changed.run();
        host.sendActionBar(Component.text(
                playerName.apply(playerId)
                        + (captain
                        ? " is now " + displayTeam(team)
                        + " captain."
                        : " joined " + displayTeam(team) + "."),
                NamedTextColor.GREEN));
    }

    private static boolean successful(
            HostedGameRuleService.ChangeResult result
    ) {
        return result == HostedGameRuleService.ChangeResult.UPDATED
                || result == HostedGameRuleService.ChangeResult.NO_CHANGE
                || result == HostedGameRuleService.ChangeResult.ADDED
                || result == HostedGameRuleService.ChangeResult.REMOVED
                || result == HostedGameRuleService.ChangeResult.CONFIRMED;
    }

    private void openScreen(
            Player host,
            GameInstance game,
            Screen screen
    ) {
        openScreen(host, game, screen, null);
    }

    private void openScreen(
            Player host,
            GameInstance game,
            Screen screen,
            TeamId selectedTeam
    ) {
        MenuDefinition menu = menuDefinition.get();
        ControlHolder holder = new ControlHolder(
                host.getUniqueId(),
                game.id(),
                screen,
                selectedTeam,
                game.uiRevision(),
                Map.of());
        Inventory inventory = Bukkit.createInventory(
                holder, menu.size(), screen.title(menu));
        render(inventory, holder, game);
        host.openInventory(inventory);
        updates.track(new HostedGuiSession(
                host.getUniqueId(),
                screen.guiType(),
                HostedGuiScope.game(game.id()),
                inventory,
                0,
                null,
                "",
                game.uiRevision(),
                clock.instant(),
                (session, refresh) -> {
                    GameInstance current = hostedGames.controlledBy(
                                    session.viewerId())
                            .filter(candidate ->
                                    candidate.id().equals(game.id()))
                            .filter(candidate -> candidate.lifecycle()
                                    == GameLifecycleState.LOBBY)
                            .orElse(null);
                    if (current == null) {
                        renderUnavailable(
                                session.inventory(), holder);
                        return;
                    }
                    render(session.inventory(), holder, current);
                }));
    }

    private void render(
            Inventory inventory,
            ControlHolder holder,
            GameInstance game
    ) {
        switch (holder.screen()) {
            case CONTROLS ->
                    renderControls(inventory, holder, game);
            case RULES -> renderRules(inventory, holder, game);
            case WHITELIST ->
                    renderWhitelist(inventory, holder, game);
            case TEAMS -> renderTeams(inventory, holder, game);
            case TEAM_PLAYERS ->
                    renderTeamPlayers(inventory, holder, game);
            case CANCEL_CONFIRMATION ->
                    renderCancelConfirmation(inventory, holder, game);
        }
    }

    private void renderUnavailable(
            Inventory inventory,
            ControlHolder holder
    ) {
        clear(inventory);
        holder.replaceActions(Map.of());
        inventory.setItem(inventory.getSize() / 2, plainItem(
                Material.BARRIER,
                "Hosted Lobby Unavailable",
                NamedTextColor.RED,
                List.of("This game started, ended, or was cancelled.")));
    }

    private void publish(
            GameInstance game,
            HostedGameStateChangeType type,
            Player actor
    ) {
        updates.publish(HostedGameStateChange.game(
                game.id(), type, game.uiRevision()));
        updates.refreshNow(actor.getUniqueId(), game.uiRevision());
        actor.sendActionBar(Component.text(
                "Hosted setting updated.", NamedTextColor.GREEN));
        feedback(actor, true);
    }

    private static void feedback(Player player, boolean success) {
        player.playSound(
                player.getLocation(),
                success
                        ? org.bukkit.Sound.UI_BUTTON_CLICK
                        : org.bukkit.Sound.ENTITY_VILLAGER_NO,
                0.5F,
                success ? 1.25F : 0.9F);
    }

    private static String stateLine(boolean value) {
        return value ? "✓ Enabled" : "✗ Disabled";
    }

    private static String issueText(
            HostedGameRuleService.StartIssue issue
    ) {
        return switch (issue) {
            case NOT_EDITABLE -> "Hosted settings are locked.";
            case MAP_UNAVAILABLE -> "The selected map is unavailable.";
            case WORLD_UNAVAILABLE -> "The game world is not ready.";
            case INVALID_NEXUS_CONFIGURATION ->
                    "The map's team/Nexus setup is incomplete.";
            case MINIMUM_PLAYERS ->
                    "Every configured team needs a player.";
            case CAPTAIN_BANS ->
                    "Team captains must finish their bans.";
            case INVALID_KIT_SELECTION ->
                    "One or more selected kits are unavailable.";
            case INVALID_NEXUS_HEALTH ->
                    "Nexus health is outside the allowed range.";
        };
    }

    private static void clear(Inventory inventory) {
        inventory.clear();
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
            GameInstance game
    ) {
        addAction(
                inventory, actions, slot, material, name, color,
                lore, action, game, false);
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
            GameInstance game,
            boolean glowing
    ) {
        actions.put(slot, action);
        ItemStack item = plainItem(material, name, color, lore);
        ItemMeta meta = item.getItemMeta();
        meta.setEnchantmentGlintOverride(glowing);
        meta.getPersistentDataContainer().set(
                actionKey, PersistentDataType.STRING, action);
        meta.getPersistentDataContainer().set(
                gameIdKey,
                PersistentDataType.STRING,
                game.id().toString());
        meta.getPersistentDataContainer().set(
                revisionKey,
                PersistentDataType.LONG,
                game.uiRevision());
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
            UUID gameId,
            long revision
    ) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return action.equals(meta.getPersistentDataContainer().get(
                actionKey, PersistentDataType.STRING))
                && gameId.toString().equals(
                meta.getPersistentDataContainer().get(
                        gameIdKey, PersistentDataType.STRING))
                && Objects.equals(
                revision,
                meta.getPersistentDataContainer().get(
                        revisionKey, PersistentDataType.LONG));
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

    private static Material teamMaterial(TeamId team) {
        return switch (team) {
            case RED -> Material.RED_WOOL;
            case BLUE -> Material.BLUE_WOOL;
            case GREEN -> Material.GREEN_WOOL;
            case YELLOW -> Material.YELLOW_WOOL;
        };
    }

    private static NamedTextColor teamColor(TeamId team) {
        return switch (team) {
            case RED -> NamedTextColor.RED;
            case BLUE -> NamedTextColor.BLUE;
            case GREEN -> NamedTextColor.GREEN;
            case YELLOW -> NamedTextColor.YELLOW;
        };
    }

    private static String displayTeam(TeamId team) {
        String value = team.name().toLowerCase(
                java.util.Locale.ROOT);
        return Character.toUpperCase(value.charAt(0))
                + value.substring(1);
    }

    private static final class ControlHolder
            implements InventoryHolder {
        private final UUID hostId;
        private final UUID gameId;
        private final Screen screen;
        private final TeamId selectedTeam;
        private long revision;
        private Map<Integer, String> actions;

        private ControlHolder(
                UUID hostId,
                UUID gameId,
                Screen screen,
                TeamId selectedTeam,
                long revision,
                Map<Integer, String> actions
        ) {
            this.hostId = Objects.requireNonNull(hostId, "hostId");
            this.gameId = Objects.requireNonNull(gameId, "gameId");
            this.screen = Objects.requireNonNull(screen, "screen");
            this.selectedTeam = selectedTeam;
            this.revision = revision;
            this.actions = Map.copyOf(Objects.requireNonNull(
                    actions, "actions"));
        }

        private UUID hostId() {
            return hostId;
        }

        private UUID gameId() {
            return gameId;
        }

        private Screen screen() {
            return screen;
        }

        private TeamId selectedTeam() {
            return selectedTeam;
        }

        private long revision() {
            return revision;
        }

        private void revision(long revision) {
            this.revision = revision;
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

    private enum Screen {
        CONTROLS,
        RULES,
        WHITELIST,
        TEAMS,
        TEAM_PLAYERS,
        CANCEL_CONFIRMATION;

        private HostedGuiType guiType() {
            return switch (this) {
                case CONTROLS -> HostedGuiType.HOST_CONTROLS;
                case RULES -> HostedGuiType.HOST_RULES;
                case WHITELIST -> HostedGuiType.HOST_WHITELIST;
                case TEAMS, TEAM_PLAYERS ->
                        HostedGuiType.HOST_TEAMS;
                case CANCEL_CONFIRMATION ->
                        HostedGuiType.HOST_CANCEL_CONFIRMATION;
            };
        }

        private Component title(MenuDefinition menu) {
            return switch (this) {
                case CONTROLS -> menu.title();
                case RULES -> Component.text("Hosted Game Rules");
                case WHITELIST ->
                        Component.text("Hosted Whitelist");
                case TEAMS -> Component.text("Hosted Teams");
                case TEAM_PLAYERS ->
                        Component.text("Assign Team Players");
                case CANCEL_CONFIRMATION ->
                        Component.text("Cancel Hosted Lobby?");
            };
        }
    }
}
