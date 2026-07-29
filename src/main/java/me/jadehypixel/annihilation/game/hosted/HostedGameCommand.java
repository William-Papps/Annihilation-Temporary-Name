package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.game.modifier.GameModifierId;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

/** Player command surface for the sender's own Hosted instance only. */
public final class HostedGameCommand
        implements CommandExecutor, TabCompleter {
    private final HostedGameService hostedGames;
    private final HostedGameRuleService rules;
    private final Consumer<Player> defaultAction;
    private final Consumer<Player> creator;
    private final Consumer<Player> controls;
    private final Consumer<Player> kitBanMenu;
    private final Function<String, Optional<UUID>> playerResolver;
    private final Function<UUID, String> playerName;
    private final Function<String, Optional<ClassId>> classResolver;
    private final Consumer<GameInstance> changed;

    public HostedGameCommand(
            HostedGameService hostedGames,
            HostedGameRuleService rules,
            Consumer<Player> defaultAction,
            Consumer<Player> creator,
            Consumer<Player> controls,
            Consumer<Player> kitBanMenu,
            Function<String, Optional<UUID>> playerResolver,
            Function<UUID, String> playerName,
            Function<String, Optional<ClassId>> classResolver,
            Consumer<GameInstance> changed
    ) {
        this.hostedGames = Objects.requireNonNull(
                hostedGames, "hostedGames");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.defaultAction = Objects.requireNonNull(
                defaultAction, "defaultAction");
        this.creator = Objects.requireNonNull(creator, "creator");
        this.controls = Objects.requireNonNull(controls, "controls");
        this.kitBanMenu = Objects.requireNonNull(
                kitBanMenu, "kitBanMenu");
        this.playerResolver = Objects.requireNonNull(
                playerResolver, "playerResolver");
        this.playerName = Objects.requireNonNull(
                playerName, "playerName");
        this.classResolver = Objects.requireNonNull(
                classResolver, "classResolver");
        this.changed = Objects.requireNonNull(changed, "changed");
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text(
                    "This command can only be used by a player.",
                    NamedTextColor.RED));
            return true;
        }
        if (args.length == 0) {
            Optional<GameInstance> running = runningHostedGame(player);
            if (running.isPresent()) {
                sendRunningUsage(
                        player, running.orElseThrow());
                return true;
            }
            defaultAction.accept(player);
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        Optional<GameInstance> running = runningHostedGame(player);
        if (running.isPresent()) {
            GameInstance game = running.orElseThrow();
            boolean hostWhitelist = action.equals("whitelist")
                    && isHost(player, game);
            if (!hostWhitelist && !action.equals("rules")) {
                sendRunningUsage(player, game);
                return true;
            }
        }
        if (action.equals("create")) {
            creator.accept(player);
            return true;
        }
        if (action.equals("settings")
                || action.equals("cancel")) {
            controls.accept(player);
            return true;
        }
        if (action.equals("whitelist")) {
            return handleWhitelist(player, args);
        }
        if (action.equals("visibility")) {
            return handleVisibility(player, args);
        }
        if (action.equals("nexus")) {
            return handleNexus(player, args);
        }
        if (action.equals("kits")) {
            return handleKits(player, args);
        }
        if (action.equals("bans")) {
            return handleBanMode(player, args);
        }
        if (action.equals("ban")) {
            return handleBan(player, args);
        }
        if (action.equals("confirmbans")) {
            return handleConfirmBans(player);
        }
        if (action.equals("team")) {
            return handleTeam(player, args);
        }
        if (action.equals("captain")) {
            return handleCaptain(player, args);
        }
        if (action.equals("modifier")) {
            return handleModifier(player, args);
        }
        if (action.equals("latejoin")) {
            return handleLateJoin(player, args);
        }
        if (action.equals("rules")) {
            return showRules(player);
        }
        if (action.equals("start")) {
            return handleStart(player, args);
        }
        sendUsage(player);
        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (!(sender instanceof Player player)) {
            return List.of();
        }
        if (args.length == 1) {
            Optional<GameInstance> running = runningHostedGame(player);
            if (running.isPresent()) {
                return matching(
                        isHost(player, running.orElseThrow())
                                ? List.of("whitelist", "rules")
                                : List.of("rules"),
                        args[0]);
            }
            return matching(
                    List.of(
                            "create",
                            "settings",
                            "whitelist",
                            "visibility",
                            "nexus",
                            "kits",
                            "bans",
                            "ban",
                            "confirmbans",
                            "team",
                            "captain",
                            "modifier",
                            "latejoin",
                            "rules",
                            "start",
                            "cancel"),
                    args[0]);
        }
        if (args.length == 2
                && args[0].equalsIgnoreCase("whitelist")) {
            return matching(
                    List.of("add", "remove", "list"), args[1]);
        }
        if (args.length == 2
                && args[0].equalsIgnoreCase("visibility")) {
            return matching(
                    List.of("public", "whitelisted"), args[1]);
        }
        if (args.length == 2
                && args[0].equalsIgnoreCase("kits")) {
            return matching(List.of("all", "owned"), args[1]);
        }
        if (args.length == 2
                && args[0].equalsIgnoreCase("bans")) {
            return matching(
                    List.of("none", "host", "captains"), args[1]);
        }
        if (args.length == 2
                && args[0].equalsIgnoreCase("latejoin")) {
            return matching(List.of("yes", "no"), args[1]);
        }
        if (args.length == 2
                && args[0].equalsIgnoreCase("modifier")) {
            return matching(List.of("enable", "disable"), args[1]);
        }
        if (args.length == 2
                && args[0].equalsIgnoreCase("start")) {
            return matching(List.of("force"), args[1]);
        }
        return List.of();
    }

    private boolean handleNexus(Player host, String[] args) {
        GameInstance game = controlled(host).orElse(null);
        if (game == null) {
            return true;
        }
        if (args.length != 2) {
            host.sendMessage(Component.text(
                    "Use /hostgame nexus <health>.",
                    NamedTextColor.YELLOW));
            return true;
        }
        int health;
        try {
            health = Integer.parseInt(args[1]);
        } catch (NumberFormatException exception) {
            host.sendMessage(Component.text(
                    "Nexus health must be a whole number.",
                    NamedTextColor.RED));
            return true;
        }
        try {
            return report(host, rules.setNexusHealth(
                    host.getUniqueId(), game.id(), health),
                    "Starting Nexus health is now " + health + ".");
        } catch (IllegalArgumentException exception) {
            host.sendMessage(Component.text(
                    exception.getMessage(), NamedTextColor.RED));
            return true;
        }
    }

    private boolean handleKits(Player host, String[] args) {
        GameInstance game = controlled(host).orElse(null);
        if (game == null) {
            return true;
        }
        if (args.length != 2
                || (!args[1].equalsIgnoreCase("all")
                && !args[1].equalsIgnoreCase("owned"))) {
            host.sendMessage(Component.text(
                    "Use /hostgame kits <all|owned>.",
                    NamedTextColor.YELLOW));
            return true;
        }
        boolean all = args[1].equalsIgnoreCase("all");
        return report(host, rules.setAllKitsUnlocked(
                host.getUniqueId(), game.id(), all),
                all ? "All registered kits are temporarily available."
                        : "Players may use only their normal kit access.");
    }

    private boolean handleBanMode(Player host, String[] args) {
        GameInstance game = controlled(host).orElse(null);
        if (game == null) {
            return true;
        }
        if (args.length < 2 || args.length > 4) {
            host.sendMessage(Component.text(
                    "Use /hostgame bans <none|host|captains> "
                            + "[bans-per-team] [required|optional].",
                    NamedTextColor.YELLOW));
            return true;
        }
        KitBanMode mode = switch (args[1].toLowerCase(Locale.ROOT)) {
            case "none" -> KitBanMode.NONE;
            case "host" -> KitBanMode.HOST_SELECTED;
            case "captains" -> KitBanMode.TEAM_CAPTAINS;
            default -> null;
        };
        if (mode == null) {
            host.sendMessage(Component.text(
                    "Ban mode must be none, host, or captains.",
                    NamedTextColor.RED));
            return true;
        }
        HostedGameRuleService.ChangeResult result = rules.setBanMode(
                host.getUniqueId(), game.id(), mode);
        try {
            if (mode == KitBanMode.TEAM_CAPTAINS && args.length >= 3) {
                result = rules.setBansPerTeam(
                        host.getUniqueId(), game.id(),
                        Integer.parseInt(args[2]));
            }
            if (mode == KitBanMode.TEAM_CAPTAINS && args.length == 4) {
                boolean required;
                if (args[3].equalsIgnoreCase("required")) {
                    required = true;
                } else if (args[3].equalsIgnoreCase("optional")) {
                    required = false;
                } else {
                    throw new IllegalArgumentException(
                            "Captain confirmation must be required or optional.");
                }
                result = rules.setCaptainConfirmationRequired(
                        host.getUniqueId(), game.id(), required);
            }
        } catch (IllegalArgumentException exception) {
            host.sendMessage(Component.text(
                    exception.getMessage(), NamedTextColor.RED));
            return true;
        }
        return report(host, result, "Kit-ban mode is now " + mode + ".");
    }

    private boolean handleBan(Player player, String[] args) {
        if (args.length == 1) {
            kitBanMenu.accept(player);
            return true;
        }
        if (args.length != 2) {
            player.sendMessage(Component.text(
                    "Use /hostgame ban [kit].",
                    NamedTextColor.YELLOW));
            return true;
        }
        Optional<ClassId> classId = classResolver.apply(args[1]);
        if (classId.isEmpty()) {
            player.sendMessage(Component.text(
                    "That kit is not registered.", NamedTextColor.RED));
            return true;
        }
        GameInstance game = hostedGames.currentHosted(
                player.getUniqueId()).orElse(null);
        if (game == null) {
            player.sendMessage(Component.text(
                    "You are not in a Hosted lobby.", NamedTextColor.RED));
            return true;
        }
        HostedGameRuleService.ChangeResult result =
                game.hostId().filter(
                        player.getUniqueId()::equals).isPresent()
                        && game.kitBans().mode()
                        == KitBanMode.HOST_SELECTED
                        ? rules.toggleHostBan(
                        player.getUniqueId(), game.id(),
                        classId.orElseThrow())
                        : rules.toggleCaptainBan(
                        player.getUniqueId(), game.id(),
                        classId.orElseThrow());
        return report(player, result, "Updated the global kit-ban list.");
    }

    private boolean handleConfirmBans(Player player) {
        GameInstance game = hostedGames.currentHosted(
                player.getUniqueId()).orElse(null);
        if (game == null) {
            player.sendMessage(Component.text(
                    "You are not in a Hosted lobby.", NamedTextColor.RED));
            return true;
        }
        return report(player, rules.confirmCaptainBans(
                player.getUniqueId(), game.id()),
                "Your team's kit bans are confirmed.");
    }

    private boolean handleTeam(Player host, String[] args) {
        GameInstance game = hostedGames.currentHosted(
                        host.getUniqueId())
                .orElse(null);
        if (game == null) {
            host.sendMessage(Component.text(
                    "You are not in a Hosted Game.",
                    NamedTextColor.RED));
            return true;
        }
        if (game.lifecycle() != GameLifecycleState.LOBBY) {
            host.sendMessage(Component.text(
                    "Hosted team assignments are locked after start.",
                    NamedTextColor.RED));
            return true;
        }
        boolean administrative = host.hasPermission(
                "annihilation.hosted.admin.team");
        if (!isHost(host, game) && !administrative) {
            host.sendMessage(Component.text(
                    "You do not have permission to assign Hosted teams.",
                    NamedTextColor.RED));
            return true;
        }
        if (args.length != 3) {
            host.sendMessage(Component.text(
                    "Use /hostgame team <player> <team>.",
                    NamedTextColor.YELLOW));
            return true;
        }
        Optional<UUID> player = playerResolver.apply(args[1]);
        if (player.isEmpty()) {
            host.sendMessage(Component.text(
                    "Player not found: " + args[1] + ".",
                    NamedTextColor.RED));
            return true;
        }
        UUID targetId = player.orElseThrow();
        if (!game.participants().contains(targetId)) {
            host.sendMessage(Component.text(
                    playerName.apply(targetId)
                            + " is not in this Hosted Game.",
                    NamedTextColor.RED));
            return true;
        }
        TeamId team = parseTeam(args[2]);
        if (team == null
                || !game.teams().configuredTeams().contains(team)) {
            host.sendMessage(Component.text(
                    "Invalid team. Use red, blue, green, or yellow.",
                    NamedTextColor.RED));
            return true;
        }
        HostedGameRuleService.ChangeResult result = rules.assignTeam(
                host.getUniqueId(), game.id(),
                targetId, team, administrative);
        if (result == HostedGameRuleService.ChangeResult.UPDATED) {
            changed.accept(game);
            host.sendMessage(Component.text(
                    "Assigned " + playerName.apply(targetId)
                            + " to " + team.name().toLowerCase(Locale.ROOT)
                            + ".",
                    NamedTextColor.GREEN));
            return true;
        }
        String problem = switch (result) {
            case NO_CHANGE -> playerName.apply(targetId)
                    + " is already on that team.";
            case NOT_PARTICIPANT -> playerName.apply(targetId)
                    + " is not in this Hosted Game.";
            case INVALID_TEAM -> "That team is not configured for this game.";
            case TEAM_FULL -> "That team is full under the two-player team limit.";
            case SETTINGS_LOCKED -> "Hosted team assignments are locked after start.";
            case NOT_HOST -> "You do not have permission to assign Hosted teams.";
            case GAME_UNAVAILABLE -> "That Hosted Game is no longer available.";
            default -> "Hosted team assignment failed: "
                    + result.name().toLowerCase(Locale.ROOT)
                    .replace('_', ' ') + ".";
        };
        host.sendMessage(Component.text(
                problem,
                result == HostedGameRuleService.ChangeResult.NO_CHANGE
                        ? NamedTextColor.GRAY : NamedTextColor.RED));
        return true;
    }

    private boolean handleCaptain(Player host, String[] args) {
        GameInstance game = controlled(host).orElse(null);
        if (game == null) {
            return true;
        }
        if (args.length != 3) {
            host.sendMessage(Component.text(
                    "Use /hostgame captain <team> <player>.",
                    NamedTextColor.YELLOW));
            return true;
        }
        TeamId team = parseTeam(args[1]);
        Optional<UUID> player = playerResolver.apply(args[2]);
        if (team == null || player.isEmpty()) {
            host.sendMessage(Component.text(
                    "Choose a configured team and known player.",
                    NamedTextColor.RED));
            return true;
        }
        return report(host, rules.assignCaptain(
                host.getUniqueId(), game.id(), team,
                player.orElseThrow()),
                playerName.apply(player.orElseThrow())
                        + " is now the " + team + " captain.");
    }

    private boolean handleModifier(Player host, String[] args) {
        GameInstance game = controlled(host).orElse(null);
        if (game == null) {
            return true;
        }
        if (args.length != 3
                || (!args[1].equalsIgnoreCase("enable")
                && !args[1].equalsIgnoreCase("disable"))) {
            host.sendMessage(Component.text(
                    "Use /hostgame modifier <enable|disable> <id>.",
                    NamedTextColor.YELLOW));
            return true;
        }
        try {
            return report(host, rules.setModifier(
                    host.getUniqueId(), game.id(),
                    new GameModifierId(args[2]),
                    args[1].equalsIgnoreCase("enable")),
                    "Updated Hosted modifiers.");
        } catch (IllegalArgumentException exception) {
            host.sendMessage(Component.text(
                    exception.getMessage(), NamedTextColor.RED));
            return true;
        }
    }

    private boolean handleLateJoin(Player host, String[] args) {
        GameInstance game = controlled(host).orElse(null);
        if (game == null) {
            return true;
        }
        if (args.length != 2
                || (!args[1].equalsIgnoreCase("yes")
                && !args[1].equalsIgnoreCase("no"))) {
            host.sendMessage(Component.text(
                    "Use /hostgame latejoin <yes|no>.",
                    NamedTextColor.YELLOW));
            return true;
        }
        boolean enabled = args[1].equalsIgnoreCase("yes");
        return report(host, rules.setAllowLateJoining(
                host.getUniqueId(), game.id(), enabled),
                "Late joining is now " + (enabled ? "enabled." : "disabled."));
    }

    private boolean showRules(Player player) {
        GameInstance game = hostedGames.currentHosted(
                player.getUniqueId()).orElse(null);
        if (game == null) {
            player.sendMessage(Component.text(
                    "You are not in a Hosted game.", NamedTextColor.RED));
            return true;
        }
        int nexus = game.nexuses().snapshot().values().stream()
                .findFirst().orElseThrow().startingHealth();
        player.sendMessage(Component.text(
                "Hosted rules — Nexus " + nexus
                        + " HP; kits "
                        + (game.kitRules().allKitsUnlocked()
                        ? "all unlocked" : "owned only")
                        + "; bans " + game.kitBans().mode()
                        + " (" + game.kitRules().bannedKits().size() + ")"
                        + "; modifiers "
                        + (game.modifiers().enabled().isEmpty()
                        ? "none"
                        : String.join(", ", game.modifiers().enabled()))
                        + "; late join "
                        + (game.allowLateJoining() ? "yes" : "no"),
                NamedTextColor.AQUA));
        return true;
    }

    private boolean handleStart(Player host, String[] args) {
        GameInstance game = controlled(host).orElse(null);
        if (game == null) {
            return true;
        }
        boolean force = args.length == 2
                && args[1].equalsIgnoreCase("force");
        if (args.length > 2 || (args.length == 2 && !force)) {
            host.sendMessage(Component.text(
                    "Use /hostgame start [force].",
                    NamedTextColor.YELLOW));
            return true;
        }
        HostedGameRuleService.StartResult result = rules.start(
                host.getUniqueId(), game.id(), force);
        if (result.status()
                == HostedGameRuleService.StartStatus.STARTED) {
            changed.accept(game);
            host.sendMessage(Component.text(
                    "Hosted game started.", NamedTextColor.GREEN));
        } else if (result.status()
                == HostedGameRuleService.StartStatus.INVALID) {
            host.sendMessage(Component.text(
                    "Cannot start: " + result.validation().issues(),
                    NamedTextColor.RED));
        } else if (result.status()
                == HostedGameRuleService.StartStatus.RUNTIME_UNAVAILABLE) {
            host.sendMessage(Component.text(
                    "Rules are valid, but the isolated Hosted gameplay "
                            + "runtime is not enabled in this build.",
                    NamedTextColor.YELLOW));
        } else {
            host.sendMessage(Component.text(
                    "The Hosted runtime failed to start safely.",
                    NamedTextColor.RED));
        }
        return true;
    }

    private boolean report(
            Player player,
            HostedGameRuleService.ChangeResult result,
            String success
    ) {
        if (result == HostedGameRuleService.ChangeResult.UPDATED
                || result == HostedGameRuleService.ChangeResult.ADDED
                || result == HostedGameRuleService.ChangeResult.REMOVED
                || result == HostedGameRuleService.ChangeResult.CONFIRMED
                || result == HostedGameRuleService.ChangeResult.NO_CHANGE) {
            hostedGames.currentHosted(player.getUniqueId())
                    .ifPresent(changed);
            player.sendMessage(Component.text(
                    result == HostedGameRuleService.ChangeResult.NO_CHANGE
                            ? "That setting was already selected."
                            : success,
                    result == HostedGameRuleService.ChangeResult.NO_CHANGE
                            ? NamedTextColor.GRAY
                            : NamedTextColor.GREEN));
            return true;
        }
        player.sendMessage(Component.text(
                "Hosted rule change rejected: "
                        + result.name().toLowerCase(Locale.ROOT)
                        .replace('_', ' '),
                NamedTextColor.RED));
        return true;
    }

    private static TeamId parseTeam(String input) {
        try {
            return TeamId.valueOf(input.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private boolean handleWhitelist(Player host, String[] args) {
        GameInstance game = controlled(host).orElse(null);
        if (game == null) {
            return true;
        }
        if (args.length == 2
                && args[1].equalsIgnoreCase("list")) {
            List<String> names = hostedGames.whitelist(
                            host.getUniqueId(), game.id())
                    .stream()
                    .map(playerName)
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
            host.sendMessage(Component.text(
                    names.isEmpty()
                            ? "Instance whitelist: empty"
                            : "Instance whitelist: "
                            + String.join(", ", names),
                    NamedTextColor.GRAY));
            return true;
        }
        if (args.length != 3
                || (!args[1].equalsIgnoreCase("add")
                && !args[1].equalsIgnoreCase("remove"))) {
            host.sendMessage(Component.text(
                    "Use /hostgame whitelist "
                            + "<add|remove> <player> or "
                            + "/hostgame whitelist list.",
                    NamedTextColor.YELLOW));
            return true;
        }
        Optional<UUID> target = playerResolver.apply(args[2]);
        if (target.isEmpty()) {
            host.sendMessage(Component.text(
                    "That player is not online and has no known local profile.",
                    NamedTextColor.RED));
            return true;
        }
        HostedGameService.HostChangeStatus result =
                args[1].equalsIgnoreCase("add")
                        ? hostedGames.allow(
                        host.getUniqueId(),
                        game.id(),
                        target.orElseThrow())
                        : hostedGames.disallow(
                        host.getUniqueId(),
                        game.id(),
                        target.orElseThrow());
        if (result == HostedGameService.HostChangeStatus.UPDATED) {
            changed.accept(game);
            host.sendMessage(Component.text(
                    args[1].equalsIgnoreCase("add")
                            ? "Added "
                            + playerName.apply(target.orElseThrow())
                            + " to this Hosted game's whitelist."
                            : "Removed "
                            + playerName.apply(target.orElseThrow())
                            + " from this Hosted game's whitelist.",
                    NamedTextColor.GREEN));
            return true;
        }
        if (result == HostedGameService.HostChangeStatus.NO_CHANGE) {
            host.sendMessage(Component.text(
                    "That player was already in the requested whitelist state.",
                    NamedTextColor.GRAY));
            return true;
        }
        sendChangeFailure(host, result);
        return true;
    }

    private boolean handleVisibility(Player host, String[] args) {
        GameInstance game = controlled(host).orElse(null);
        if (game == null) {
            return true;
        }
        if (args.length != 2) {
            host.sendMessage(Component.text(
                    "Use /hostgame visibility <public|whitelisted>.",
                    NamedTextColor.YELLOW));
            return true;
        }
        GameVisibility visibility = switch (
                args[1].toLowerCase(Locale.ROOT)) {
            case "public" -> GameVisibility.PUBLIC;
            case "whitelisted" -> GameVisibility.WHITELISTED;
            default -> null;
        };
        if (visibility == null) {
            host.sendMessage(Component.text(
                    "Visibility must be public or whitelisted.",
                    NamedTextColor.RED));
            return true;
        }
        HostedGameService.HostChangeStatus result =
                hostedGames.setVisibility(
                        host.getUniqueId(), game.id(), visibility);
        if (result == HostedGameService.HostChangeStatus.UPDATED) {
            changed.accept(game);
            host.sendMessage(Component.text(
                    "Hosted visibility is now " + visibility.name() + ".",
                    NamedTextColor.GREEN));
        } else {
            sendChangeFailure(host, result);
        }
        return true;
    }

    private Optional<GameInstance> controlled(Player host) {
        Optional<GameInstance> game = hostedGames.controlledBy(
                host.getUniqueId());
        if (game.isEmpty()) {
            host.sendMessage(Component.text(
                    "You do not currently control one Hosted game.",
                    NamedTextColor.RED));
        }
        return game;
    }

    private Optional<GameInstance> runningHostedGame(Player player) {
        return hostedGames.currentHosted(player.getUniqueId())
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING);
    }

    private static boolean isHost(
            Player player,
            GameInstance game
    ) {
        return game.hostId().filter(
                player.getUniqueId()::equals).isPresent();
    }

    private static void sendRunningUsage(
            Player player,
            GameInstance game
    ) {
        String message = isHost(player, game)
                ? "Hosted setup is locked after start. You are now a normal "
                + "player; only /hostgame whitelist <add|remove|list> "
                + "can make host changes. /hostgame rules is read-only."
                : "Hosted setup is locked after start. "
                + "/hostgame rules is read-only.";
        player.sendMessage(Component.text(
                message, NamedTextColor.YELLOW));
    }

    private static void sendUsage(Player player) {
        player.sendMessage(Component.text(
                "Use /hostgame [create|settings|rules|nexus|kits|bans|"
                        + "ban|confirmbans|team|captain|modifier|latejoin|"
                        + "start|visibility|whitelist|cancel].",
                NamedTextColor.YELLOW));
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

    private static List<String> matching(
            List<String> values,
            String prefix
    ) {
        String normalized = prefix.toLowerCase(Locale.ROOT);
        return values.stream()
                .filter(value -> value.startsWith(normalized))
                .toList();
    }
}
