package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.config.ConfigurationManager;
import me.jadehypixel.annihilation.config.ConfigurationReloadResult;
import me.jadehypixel.annihilation.map.MapConfigurationSettings;
import me.jadehypixel.annihilation.map.MapPoint;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Persistent in-world editor for main-lobby and voting-lobby worlds/spawns. */
public final class LobbySetupCommand implements TabExecutor {
    public static final String PERMISSION = "annihilation.admin.lobbysetup";

    private static final String ROOT_USAGE =
            "/annilobby <setspawn|setworld|status> [lobby|voting] [slot|world]";
    private static final List<String> SUBCOMMANDS = List.of("setspawn", "setworld", "status");
    private static final List<String> AREAS = List.of("lobby", "voting");
    private static final List<String> SPAWN_SLOTS = List.of("1", "2", "3", "4");

    private final ConfigurationManager configurations;
    private final Supplier<MapConfigurationSettings> currentSettings;
    private final Consumer<MapConfigurationSettings> onLobbySettingsActivated;
    private final LobbySpawnEditor editor;

    public LobbySetupCommand(
            JavaPlugin plugin,
            ConfigurationManager configurations,
            Supplier<MapConfigurationSettings> currentSettings,
            Consumer<MapConfigurationSettings> onLobbySettingsActivated
    ) {
        this.configurations = Objects.requireNonNull(configurations, "configurations");
        this.currentSettings = Objects.requireNonNull(currentSettings, "currentSettings");
        this.onLobbySettingsActivated = Objects.requireNonNull(
                onLobbySettingsActivated, "onLobbySettingsActivated");
        editor = new LobbySpawnEditor(
                Objects.requireNonNull(plugin, "plugin").getDataFolder().toPath());
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(Component.text(
                    "You do not have permission to edit lobby setup.", NamedTextColor.RED));
            return true;
        }

        String normalizedLabel = label.toLowerCase(Locale.ROOT);
        if ("setlobbyspawn".equals(normalizedLabel)) {
            return requirePlayer(sender, player -> setLobbySpawn(
                    player, parseLobbySlot(player, args)));
        }
        if ("setvotingspawn".equals(normalizedLabel)) {
            if (args.length != 0) {
                sender.sendMessage(Component.text("/setvotingspawn", NamedTextColor.YELLOW));
                return true;
            }
            return requirePlayer(sender, player -> setSpawn(player, LobbyArea.VOTING, 1));
        }

        if (args.length == 0) {
            sender.sendMessage(Component.text(ROOT_USAGE, NamedTextColor.YELLOW));
            return true;
        }

        String subcommand = args[0].toLowerCase(Locale.ROOT);
        return switch (subcommand) {
            case "status" -> args.length == 1 ? sendStatus(sender) : usage(sender);
            case "setspawn" -> handleSetSpawn(sender, tail(args));
            case "setworld" -> handleSetWorld(sender, tail(args));
            default -> usage(sender);
        };
    }

    private boolean handleSetSpawn(CommandSender sender, String[] args) {
        if (args.length < 1 || args.length > 2) {
            sender.sendMessage(Component.text(
                    "/annilobby setspawn <lobby|voting> [1|2|3|4]",
                    NamedTextColor.YELLOW));
            return true;
        }
        LobbyArea area = LobbyArea.parse(args[0]).orElse(null);
        if (area == null) {
            sendAreaUsage(sender);
            return true;
        }
        if (area == LobbyArea.VOTING && args.length != 1) {
            sender.sendMessage(Component.text(
                    "The voting lobby has one spawn. Use /annilobby setspawn voting.",
                    NamedTextColor.YELLOW));
            return true;
        }
        return requirePlayer(sender, player -> setSpawn(
                player,
                area,
                area == LobbyArea.LOBBY
                        ? parseLobbySlot(player, Arrays.copyOfRange(args, 1, args.length))
                        : 1));
    }

    private boolean handleSetWorld(CommandSender sender, String[] args) {
        if (args.length < 1 || args.length > 2) {
            sender.sendMessage(Component.text(
                    "/annilobby setworld <lobby|voting> [world]",
                    NamedTextColor.YELLOW));
            return true;
        }
        LobbyArea area = LobbyArea.parse(args[0]).orElse(null);
        if (area == null) {
            sendAreaUsage(sender);
            return true;
        }
        String worldName;
        if (args.length == 2) {
            worldName = args[1];
        } else if (sender instanceof Player player) {
            worldName = player.getWorld().getName();
        } else {
            sender.sendMessage(Component.text(
                    "Console must provide a world name.", NamedTextColor.RED));
            return true;
        }
        if (Bukkit.getWorld(worldName) == null) {
            sender.sendMessage(Component.text(
                    "World '" + worldName + "' is not loaded.", NamedTextColor.RED));
            return true;
        }
        persist(sender, () -> editor.writeWorld(area, worldName), area.displayName()
                + " world set to '" + worldName + "'.");
        return true;
    }

    private boolean setSpawn(Player player, LobbyArea area, int slot) {
        if (slot < 1) {
            return true;
        }
        Location location = player.getLocation();
        persist(player, () -> editor.writeSpawn(area, slot, location),
                area.displayName() + " spawn"
                        + (area == LobbyArea.LOBBY ? " " + slot : "")
                        + " saved at " + format(location) + ".");
        return true;
    }

    private boolean setLobbySpawn(Player player, int slot) {
        if (slot < 0) {
            return true;
        }
        Location location = player.getLocation();
        if (slot == 0) {
            persist(player, () -> editor.writeAllLobbySpawns(location),
                    "All Main Lobby spawns saved at " + format(location) + ".");
            return true;
        }
        return setSpawn(player, LobbyArea.LOBBY, slot);
    }

    private void persist(
            CommandSender sender,
            EditAction editAction,
            String successMessage
    ) {
        LobbySpawnEditor.EditResult edit;
        try {
            edit = editAction.run();
        } catch (IOException | RuntimeException | org.bukkit.configuration.InvalidConfigurationException exception) {
            sender.sendMessage(Component.text(
                    "Could not save lobby setup: " + exception.getMessage(),
                    NamedTextColor.RED));
            return;
        }

        ConfigurationReloadResult reload = configurations.reload();
        if (!reload.successful()) {
            rollback(sender, edit);
            return;
        }
        try {
            onLobbySettingsActivated.accept(MapConfigurationSettings.from(configurations.active()));
        } catch (RuntimeException exception) {
            rollback(sender, edit);
            return;
        }
        sender.sendMessage(Component.text(successMessage, NamedTextColor.GREEN));
        sender.sendMessage(Component.text(
                "Backup: " + edit.backup().getFileName(),
                NamedTextColor.DARK_GRAY));
    }

    private void rollback(CommandSender sender, LobbySpawnEditor.EditResult edit) {
        try {
            editor.restore(edit);
            configurations.reload();
            sender.sendMessage(Component.text(
                    "The lobby setup change failed validation and was rolled back. Check the server log.",
                    NamedTextColor.RED));
        } catch (IOException | RuntimeException rollbackFailure) {
            sender.sendMessage(Component.text(
                    "The lobby setup change failed and could not be rolled back automatically: "
                            + rollbackFailure.getMessage(),
                    NamedTextColor.RED));
        }
    }

    private boolean sendStatus(CommandSender sender) {
        MapConfigurationSettings settings = currentSettings.get();
        sender.sendMessage(Component.text("Lobby setup", NamedTextColor.GOLD));
        sender.sendMessage(Component.text(
                "Main lobby world: " + settings.lobbyWorld()
                        + ", spawns " + formatSpawns(settings.lobbySpawns()),
                NamedTextColor.YELLOW));
        sender.sendMessage(Component.text(
                "Voting lobby world: " + settings.votingWorld()
                        + ", spawn " + format(settings.votingSpawn()),
                NamedTextColor.GREEN));
        return true;
    }

    private static boolean requirePlayer(
            CommandSender sender,
            PlayerAction action
    ) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text(
                    "Lobby spawn locations must be set by an in-game player.",
                    NamedTextColor.RED));
            return true;
        }
        return action.run(player);
    }

    private static int parseLobbySlot(Player player, String[] args) {
        if (args.length == 0) {
            return 0;
        }
        if (args.length != 1) {
            player.sendMessage(Component.text("/setlobbyspawn [1|2|3|4]", NamedTextColor.YELLOW));
            return -1;
        }
        try {
            int slot = Integer.parseInt(args[0]);
            if (slot >= 1 && slot <= 4) {
                return slot;
            }
        } catch (NumberFormatException ignored) {
            // handled below
        }
        player.sendMessage(Component.text(
                "Lobby spawn slot must be 1, 2, 3, or 4.",
                NamedTextColor.YELLOW));
        return -1;
    }

    private static boolean usage(CommandSender sender) {
        sender.sendMessage(Component.text(ROOT_USAGE, NamedTextColor.YELLOW));
        return true;
    }

    private static void sendAreaUsage(CommandSender sender) {
        sender.sendMessage(Component.text(
                "Lobby target must be lobby or voting.", NamedTextColor.YELLOW));
    }

    private static String[] tail(String[] args) {
        return Arrays.copyOfRange(args, 1, args.length);
    }

    private static String formatSpawns(List<MapPoint> spawns) {
        StringBuilder output = new StringBuilder();
        for (int index = 0; index < spawns.size(); index++) {
            if (index > 0) {
                output.append("; ");
            }
            output.append(index + 1)
                    .append("=")
                    .append(format(spawns.get(index)));
        }
        return output.toString();
    }

    private static String format(MapPoint point) {
        return String.format(
                Locale.ROOT, "%.2f,%.2f,%.2f", point.x(), point.y(), point.z());
    }

    private static String format(Location location) {
        return location.getWorld().getName() + " "
                + String.format(
                Locale.ROOT,
                "%.2f,%.2f,%.2f",
                location.getX(),
                location.getY(),
                location.getZ());
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (!sender.hasPermission(PERMISSION)) {
            return List.of();
        }
        String normalizedAlias = alias.toLowerCase(Locale.ROOT);
        if ("setlobbyspawn".equals(normalizedAlias)) {
            return args.length == 1 ? matching(SPAWN_SLOTS, args[0]) : List.of();
        }
        if ("setvotingspawn".equals(normalizedAlias)) {
            return List.of();
        }
        if (args.length == 1) {
            return matching(SUBCOMMANDS, args[0]);
        }
        if (args.length == 2
                && ("setspawn".equalsIgnoreCase(args[0])
                || "setworld".equalsIgnoreCase(args[0]))) {
            return matching(AREAS, args[1]);
        }
        if (args.length == 3 && "setspawn".equalsIgnoreCase(args[0])
                && LobbyArea.parse(args[1]).orElse(null) == LobbyArea.LOBBY) {
            return matching(SPAWN_SLOTS, args[2]);
        }
        if (args.length == 3 && "setworld".equalsIgnoreCase(args[0])) {
            String prefix = args[2].toLowerCase(Locale.ROOT);
            return Bukkit.getWorlds().stream()
                    .map(world -> world.getName())
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        return List.of();
    }

    private static List<String> matching(List<String> options, String input) {
        String prefix = input.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.startsWith(prefix)).toList();
    }

    @FunctionalInterface
    private interface PlayerAction {
        boolean run(Player player);
    }

    @FunctionalInterface
    private interface EditAction {
        LobbySpawnEditor.EditResult run() throws IOException, org.bukkit.configuration.InvalidConfigurationException;
    }
}
