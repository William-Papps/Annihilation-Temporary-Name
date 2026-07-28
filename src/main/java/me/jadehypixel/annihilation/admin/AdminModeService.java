package me.jadehypixel.annihilation.admin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Session-scoped opt-in gate for destructive admin tools and WorldEdit. */
public final class AdminModeService implements TabExecutor, Listener {
    public static final String PERMISSION = "annihilation.admin.mode";
    private static final Set<String> ADMIN_COMMANDS = Set.of(
            "addxp",
            "anni",
            "annilobby",
            "annimap",
            "bossadmin",
            "bosswand",
            "givexp",
            "lobbysetup",
            "mapsetup",
            "nexusreset",
            "nexuswand",
            "portalwand",
            "protectwand",
            "rankadmin",
            "setbluedefspawn",
            "setbluerift",
            "setbluespawn",
            "setgreendefspawn",
            "setgreenrift",
            "setgreenspawn",
            "setlobbyspawn",
            "setreddefspawn",
            "setredrift",
            "setredspawn",
            "setvotingspawn",
            "setyellowdefspawn",
            "setyellowrift",
            "setyellowspawn",
            "shopwand");
    private static final Set<String> WORLDEDIT_COMMANDS = Set.of(
            "brush",
            "br",
            "contract",
            "copy",
            "cut",
            "desel",
            "deselect",
            "expand",
            "flip",
            "hpos1",
            "hpos2",
            "inset",
            "mask",
            "move",
            "outset",
            "paste",
            "pos1",
            "pos2",
            "redo",
            "replace",
            "rotate",
            "schem",
            "schematic",
            "sel",
            "set",
            "stack",
            "undo",
            "wand",
            "walls",
            "we",
            "worldedit");
    private static final List<String> WORLDEDIT_PERMISSIONS = List.of(
            "worldedit.*",
            "worldedit.brush.*",
            "worldedit.brush.options.mask",
            "worldedit.clipboard.*",
            "worldedit.clipboard.copy",
            "worldedit.clipboard.cut",
            "worldedit.clipboard.flip",
            "worldedit.clipboard.paste",
            "worldedit.clipboard.rotate",
            "worldedit.history.*",
            "worldedit.history.redo",
            "worldedit.history.undo",
            "worldedit.navigation.*",
            "worldedit.region.*",
            "worldedit.region.contract",
            "worldedit.region.expand",
            "worldedit.region.inset",
            "worldedit.region.move",
            "worldedit.region.outset",
            "worldedit.region.replace",
            "worldedit.region.set",
            "worldedit.region.stack",
            "worldedit.region.walls",
            "worldedit.schematic.*",
            "worldedit.selection.*",
            "worldedit.selection.chunk",
            "worldedit.selection.contract",
            "worldedit.selection.expand",
            "worldedit.selection.hpos",
            "worldedit.selection.inset",
            "worldedit.selection.outset",
            "worldedit.selection.pos",
            "worldedit.selection.shift",
            "worldedit.selection.size",
            "worldedit.wand",
            "worldedit.wand.toggle");

    private final Plugin plugin;
    private final Set<UUID> enabled = new HashSet<>();
    private final Map<UUID, PermissionAttachment> worldEditBlocks = new HashMap<>();

    public AdminModeService(Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        plugin.getServer().getOnlinePlayers().forEach(this::suppressWorldEdit);
    }

    public boolean enabled(Player player) {
        return enabled.contains(Objects.requireNonNull(player, "player").getUniqueId());
    }

    public void close() {
        enabled.clear();
        worldEditBlocks.values().forEach(attachment -> {
            try {
                attachment.remove();
            } catch (IllegalArgumentException ignored) {
                // Attachment was already removed by Bukkit.
            }
        });
        worldEditBlocks.clear();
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
                    "Admin mode is only needed by in-game players.",
                    NamedTextColor.YELLOW));
            return true;
        }
        if (!player.hasPermission(PERMISSION)) {
            player.sendMessage(Component.text(
                    "You do not have permission to use admin mode.",
                    NamedTextColor.RED));
            return true;
        }
        if (args.length == 0) {
            return setEnabled(player, !enabled(player));
        }
        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "on", "enable", "enabled" -> setEnabled(player, true);
            case "off", "disable", "disabled" -> setEnabled(player, false);
            case "status" -> sendStatus(player);
            default -> {
                player.sendMessage(Component.text(
                        "Use /adminmode [on|off|status].",
                        NamedTextColor.YELLOW));
                yield true;
            }
        };
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        String message = event.getMessage();
        String command = rootCommand(message);
        if (command.equals("adminmode")) {
            return;
        }
        boolean adminCommand = ADMIN_COMMANDS.contains(command)
                || (command.equals("bossloot") && message.toLowerCase(Locale.ROOT)
                .matches("^/bossloot\\s+give(\\s+.*)?$"));
        boolean worldEditCommand = isWorldEditCommand(message, command);
        if ((adminCommand || worldEditCommand) && !enabled(player)) {
            event.setCancelled(true);
            player.sendMessage(Component.text(
                    "Turn on /adminmode before using admin tools"
                            + (worldEditCommand ? " or WorldEdit" : "")
                            + ".",
                    NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        suppressWorldEdit(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        enabled.remove(playerId);
        PermissionAttachment attachment = worldEditBlocks.remove(playerId);
        if (attachment != null) {
            try {
                attachment.remove();
            } catch (IllegalArgumentException ignored) {
                // Attachment was already removed by Bukkit.
            }
        }
    }

    private boolean setEnabled(Player player, boolean value) {
        if (value) {
            enabled.add(player.getUniqueId());
            allowWorldEdit(player);
            player.sendMessage(Component.text(
                    "Admin mode enabled. WorldEdit and admin commands are available.",
                    NamedTextColor.GREEN));
        } else {
            enabled.remove(player.getUniqueId());
            suppressWorldEdit(player);
            player.sendMessage(Component.text(
                    "Admin mode disabled. WorldEdit and admin commands are locked.",
                    NamedTextColor.YELLOW));
        }
        return true;
    }

    private boolean sendStatus(Player player) {
        boolean active = enabled(player);
        player.sendMessage(Component.text(
                "Admin mode is " + (active ? "enabled" : "disabled") + ".",
                active ? NamedTextColor.GREEN : NamedTextColor.YELLOW));
        return true;
    }

    private void suppressWorldEdit(Player player) {
        if (enabled(player)) {
            return;
        }
        PermissionAttachment existing = worldEditBlocks.get(player.getUniqueId());
        if (existing != null) {
            return;
        }
        PermissionAttachment attachment = player.addAttachment(plugin);
        WORLDEDIT_PERMISSIONS.forEach(permission ->
                attachment.setPermission(permission, false));
        worldEditBlocks.put(player.getUniqueId(), attachment);
        player.recalculatePermissions();
    }

    private void allowWorldEdit(Player player) {
        PermissionAttachment attachment = worldEditBlocks.remove(player.getUniqueId());
        if (attachment != null) {
            try {
                attachment.remove();
            } catch (IllegalArgumentException ignored) {
                // Attachment was already removed by Bukkit.
            }
            player.recalculatePermissions();
        }
    }

    private static boolean isWorldEditCommand(String message, String command) {
        return message.startsWith("//")
                || WORLDEDIT_COMMANDS.contains(command);
    }

    private static String rootCommand(String message) {
        String checked = message.startsWith("/")
                ? message.substring(1)
                : message;
        int space = checked.indexOf(' ');
        return (space < 0 ? checked : checked.substring(0, space))
                .toLowerCase(Locale.ROOT);
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (args.length != 1 || !sender.hasPermission(PERMISSION)) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return List.of("on", "off", "status").stream()
                .filter(option -> option.startsWith(prefix))
                .toList();
    }
}
