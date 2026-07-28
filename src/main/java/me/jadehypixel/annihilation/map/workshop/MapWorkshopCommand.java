package me.jadehypixel.annihilation.map.workshop;

import me.jadehypixel.annihilation.config.ConfigurationManager;
import me.jadehypixel.annihilation.config.ConfigurationReloadResult;
import me.jadehypixel.annihilation.map.setup.MapSetupTargetProvider;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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
import java.util.concurrent.atomic.AtomicBoolean;

/** Administrative command surface for isolated map drafting and publication. */
public final class MapWorkshopCommand implements TabExecutor {
    private static final List<String> ACTIONS = List.of(
            "void", "clone", "copy", "enter", "leave", "list",
            "publish", "activate");
    private final JavaPlugin plugin;
    private final ConfigurationManager configurations;
    private final MapWorkshopService workshops;
    private final AtomicBoolean publicationRunning = new AtomicBoolean();

    public MapWorkshopCommand(
            JavaPlugin plugin,
            ConfigurationManager configurations,
            MapWorkshopService workshops
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.configurations = Objects.requireNonNull(
                configurations, "configurations");
        this.workshops = Objects.requireNonNull(workshops, "workshops");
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
                    "Map workshops must be managed in game.",
                    NamedTextColor.RED));
            return true;
        }
        if (args.length == 0) {
            sendUsage(player);
            return true;
        }
        try {
            return switch (args[0].toLowerCase(Locale.ROOT)) {
                case "void" -> createVoid(player, args);
                case "clone" -> cloneMap(player, args);
                case "copy" -> copyMap(player, args);
                case "enter" -> enter(player, args);
                case "leave" -> leave(player, args);
                case "list" -> list(player, args);
                case "publish" -> publish(player, args);
                case "activate" -> activate(player, args);
                default -> {
                    sendUsage(player);
                    yield true;
                }
            };
        } catch (Exception exception) {
            player.sendMessage(Component.text(
                    "Map workshop failed: " + exception.getMessage(),
                    NamedTextColor.RED));
            plugin.getLogger().warning(
                    "Map workshop command failed for " + player.getName()
                            + ": " + exception.getMessage());
            return true;
        }
    }

    private boolean createVoid(Player player, String[] args) throws IOException {
        if (args.length < 2 || args.length > 3) {
            player.sendMessage(Component.text(
                    "/annimap workshop void <draft-id> [2|4]",
                    NamedTextColor.YELLOW));
            return true;
        }
        int teams = args.length == 3 ? Integer.parseInt(args[2]) : 2;
        MapWorkshopDraft draft = workshops.createVoid(args[1], teams);
        workshops.enter(player, draft.id());
        player.sendMessage(Component.text(
                "Created entirely void workshop '" + draft.id()
                        + "' for " + teams + " teams.",
                NamedTextColor.GREEN));
        player.sendMessage(Component.text(
                "Use WorldEdit to build, then set anchors and publish it.",
                NamedTextColor.GRAY));
        return true;
    }

    private boolean cloneMap(Player player, String[] args) throws IOException {
        if (args.length != 3) {
            player.sendMessage(Component.text(
                    "/annimap workshop clone <map-id> <draft-id>",
                    NamedTextColor.YELLOW));
            return true;
        }
        MapWorkshopDraft draft =
                workshops.cloneRegisteredMap(args[1], args[2]);
        workshops.enter(player, draft.id());
        player.sendMessage(Component.text(
                "Created editable copy '" + draft.id()
                        + "' from map '" + args[1] + "'.",
                NamedTextColor.GREEN));
        return true;
    }

    private boolean copyMap(Player player, String[] args) throws IOException {
        if (args.length != 3 || !"confirm".equalsIgnoreCase(args[2])) {
            player.sendMessage(Component.text(
                    "/annimap workshop copy <map-id> confirm",
                    NamedTextColor.YELLOW));
            player.sendMessage(Component.text(
                    "This replaces every block in your current workshop.",
                    NamedTextColor.RED));
            return true;
        }
        MapSetupTargetProvider.Target target = workshops.target(player.getWorld())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Stand inside the workshop you want to replace"));
        MapWorkshopDraft draft =
                workshops.copyRegisteredMapIntoDraft(args[1], target.id());
        workshops.enter(player, draft.id());
        player.sendMessage(Component.text(
                "Copied map '" + args[1] + "' into workshop '"
                        + draft.id() + "'.",
                NamedTextColor.GREEN));
        return true;
    }

    private boolean enter(Player player, String[] args) {
        if (args.length != 2) {
            player.sendMessage(Component.text(
                    "/annimap workshop enter <draft-id>",
                    NamedTextColor.YELLOW));
            return true;
        }
        workshops.enter(player, args[1]);
        player.sendMessage(Component.text(
                "Entered workshop '" + args[1] + "'.",
                NamedTextColor.GREEN));
        return true;
    }

    private boolean leave(Player player, String[] args) {
        if (args.length != 1) {
            sendUsage(player);
            return true;
        }
        workshops.leave(player);
        player.sendMessage(Component.text(
                "Left the map workshop.", NamedTextColor.GREEN));
        return true;
    }

    private boolean list(Player player, String[] args) {
        if (args.length != 1) {
            sendUsage(player);
            return true;
        }
        List<MapWorkshopDraft> drafts = workshops.drafts();
        if (drafts.isEmpty()) {
            player.sendMessage(Component.text(
                    "There are no map workshop drafts.", NamedTextColor.YELLOW));
            return true;
        }
        player.sendMessage(Component.text("Map workshop drafts:", NamedTextColor.GOLD));
        drafts.forEach(draft -> player.sendMessage(Component.text(
                "- " + draft.id() + " (" + draft.displayName() + ")",
                NamedTextColor.GRAY)));
        return true;
    }

    private boolean publish(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage(Component.text(
                    "/annimap workshop publish <draft-id> <map-id> [display name]",
                    NamedTextColor.YELLOW));
            return true;
        }
        if (!publicationRunning.compareAndSet(false, true)) {
            player.sendMessage(Component.text(
                    "Another map publication is already running.",
                    NamedTextColor.RED));
            return true;
        }
        String displayName = args.length > 3
                ? String.join(" ", Arrays.copyOfRange(args, 3, args.length))
                : args[2];
        MapWorkshopService.PublicationPlan plan;
        try {
            plan = workshops.preparePublication(args[1], args[2], displayName);
        } catch (RuntimeException exception) {
            publicationRunning.set(false);
            throw exception;
        }
        player.sendMessage(Component.text(
                "Valid map confirmed. Saving and packaging it in the background...",
                NamedTextColor.YELLOW));
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            MapPublicationFiles.PublicationWrite write = null;
            Throwable failure = null;
            try {
                write = workshops.writePublication(plan);
            } catch (Throwable exception) {
                failure = exception;
            }
            MapPublicationFiles.PublicationWrite completedWrite = write;
            Throwable completedFailure = failure;
            plugin.getServer().getScheduler().runTask(plugin, () ->
                    finishPublication(
                            player, plan, completedWrite, completedFailure));
        });
        return true;
    }

    private void finishPublication(
            Player player,
            MapWorkshopService.PublicationPlan plan,
            MapPublicationFiles.PublicationWrite write,
            Throwable failure
    ) {
        try {
            if (failure != null || write == null) {
                player.sendMessage(Component.text(
                        "Map publication failed: "
                                + (failure == null
                                ? "unknown packaging failure"
                                : failure.getMessage()),
                        NamedTextColor.RED));
                return;
            }
            ConfigurationReloadResult validation = configurations.validate();
            if (!validation.successful()) {
                workshops.rollbackPublication(write);
                player.sendMessage(Component.text(
                        "Published files failed configuration validation and were rolled back.",
                        NamedTextColor.RED));
                return;
            }
            player.sendMessage(Component.text(
                    "Published '" + plan.displayName() + "' as map '"
                            + plan.targetMapId() + "'.",
                    NamedTextColor.GREEN));
            player.sendMessage(Component.text(
                    "Run /annimap workshop activate " + plan.targetMapId()
                            + " when you want it to load after restart.",
                    NamedTextColor.YELLOW));
            player.sendMessage(Component.text(
                    "Template: " + write.packageResult().fileCount()
                            + " files, "
                            + write.packageResult().archiveBytes() + " bytes.",
                    NamedTextColor.DARK_GRAY));
        } catch (IOException exception) {
            player.sendMessage(Component.text(
                    "Map publication rollback failed: " + exception.getMessage(),
                    NamedTextColor.RED));
        } finally {
            workshops.reopenAfterPublication(plan);
            if (player.isOnline()) {
                workshops.enter(player, plan.draft().id());
            }
            publicationRunning.set(false);
        }
    }

    private boolean activate(Player player, String[] args) throws Exception {
        if (args.length != 2) {
            player.sendMessage(Component.text(
                    "/annimap workshop activate <map-id>",
                    NamedTextColor.YELLOW));
            return true;
        }
        MapPublicationFiles.ActivationWrite write =
                workshops.activateMap(args[1]);
        ConfigurationReloadResult validation = configurations.validate();
        if (!validation.successful()) {
            workshops.rollbackActivation(write);
            player.sendMessage(Component.text(
                    "Map activation failed validation and was rolled back.",
                    NamedTextColor.RED));
            return true;
        }
        player.sendMessage(Component.text(
                "Map '" + args[1] + "' will become active after a clean server restart.",
                NamedTextColor.GREEN));
        return true;
    }

    private static void sendUsage(Player player) {
        player.sendMessage(Component.text(
                "/annimap workshop <void|clone|copy|enter|leave|list|publish|activate>",
                NamedTextColor.YELLOW));
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (args.length == 1) {
            return matching(ACTIONS, args[0]);
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            if (action.equals("enter") || action.equals("publish")) {
                return matching(
                        workshops.drafts().stream()
                                .map(MapWorkshopDraft::id)
                                .toList(),
                        args[1]);
            }
            if (action.equals("clone")
                    || action.equals("copy")
                    || action.equals("activate")) {
                return matching(
                        workshops.registeredMapIds().stream().sorted().toList(),
                        args[1]);
            }
        }
        if (args.length == 3 && action.equals("void")) {
            return matching(List.of("2", "4"), args[2]);
        }
        if (args.length == 3 && action.equals("copy")) {
            return matching(List.of("confirm"), args[2]);
        }
        return List.of();
    }

    private static List<String> matching(List<String> options, String input) {
        String prefix = input.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(option -> option.startsWith(prefix))
                .toList();
    }
}
