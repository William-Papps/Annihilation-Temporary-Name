package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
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
    private final Consumer<Player> defaultAction;
    private final Consumer<Player> creator;
    private final Consumer<Player> controls;
    private final Function<String, Optional<UUID>> playerResolver;
    private final Function<UUID, String> playerName;
    private final Runnable changed;

    public HostedGameCommand(
            HostedGameService hostedGames,
            Consumer<Player> defaultAction,
            Consumer<Player> creator,
            Consumer<Player> controls,
            Function<String, Optional<UUID>> playerResolver,
            Function<UUID, String> playerName,
            Runnable changed
    ) {
        this.hostedGames = Objects.requireNonNull(
                hostedGames, "hostedGames");
        this.defaultAction = Objects.requireNonNull(
                defaultAction, "defaultAction");
        this.creator = Objects.requireNonNull(creator, "creator");
        this.controls = Objects.requireNonNull(controls, "controls");
        this.playerResolver = Objects.requireNonNull(
                playerResolver, "playerResolver");
        this.playerName = Objects.requireNonNull(
                playerName, "playerName");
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
            defaultAction.accept(player);
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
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
        if (!(sender instanceof Player)) {
            return List.of();
        }
        if (args.length == 1) {
            return matching(
                    List.of(
                            "create",
                            "settings",
                            "whitelist",
                            "visibility",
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
        return List.of();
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
            changed.run();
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
            changed.run();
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

    private static void sendUsage(Player player) {
        player.sendMessage(Component.text(
                "Use /hostgame [create|settings|visibility|whitelist|cancel].",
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
