package me.jadehypixel.annihilation.config;

import me.jadehypixel.annihilation.combat.logout.CombatLogoutService;
import me.jadehypixel.annihilation.presentation.MessageContext;
import me.jadehypixel.annihilation.presentation.MessageService;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.BiFunction;
import java.util.function.Supplier;

/** Administrative validation and atomic reload command. */
public final class AnniAdminCommand implements TabExecutor {
    public static final String PERMISSION = "annihilation.admin.reload";
    private static final int MAX_VISIBLE_PROBLEMS = 20;
    private static final List<String> SUBCOMMANDS =
            List.of("reload", "validate", "status", "debug");

    private final ConfigurationManager manager;
    private final Supplier<MessageService> messages;
    private final Consumer<ConfigurationSnapshot> onActivated;
    private final CombatLogoutService combatLogouts;
    private final BiFunction<CommandSender, String[], Boolean> regionDiagnostics;

    public AnniAdminCommand(
            ConfigurationManager manager,
            Supplier<MessageService> messages,
            Consumer<ConfigurationSnapshot> onActivated,
            CombatLogoutService combatLogouts,
            BiFunction<CommandSender, String[], Boolean> regionDiagnostics) {
        this.manager = Objects.requireNonNull(manager, "manager");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.onActivated = Objects.requireNonNull(onActivated, "onActivated");
        this.combatLogouts = Objects.requireNonNull(
                combatLogouts, "combatLogouts");
        this.regionDiagnostics = Objects.requireNonNull(
                regionDiagnostics, "regionDiagnostics");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0
                && "debug".equalsIgnoreCase(args[0])) {
            if (regionDiagnostics.apply(sender, args)) {
                return true;
            }
            if (combatLogouts.handleAdmin(sender, args)) {
                return true;
            }
        }
        if (!sender.hasPermission(PERMISSION)) {
            messages.get().send(sender, "configuration.no-permission");
            return true;
        }
        if (args.length != 1) {
            messages.get().send(sender, "configuration.usage");
            return true;
        }

        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> reload(sender);
            case "validate" -> validate(sender);
            case "status" -> status(sender);
            default -> {
                messages.get().send(sender, "configuration.usage");
                yield true;
            }
        };
    }

    private boolean reload(CommandSender sender) {
        ConfigurationReloadResult result = manager.reload();
        if (!result.successful()) {
            messages.get().send(sender, "configuration.reload-failed");
            sendProblems(sender, result.problems());
            return true;
        }

        onActivated.accept(manager.active());
        MessageService activeMessages = messages.get();
        if (result.changedCategories().isEmpty()) {
            activeMessages.send(sender, "configuration.reload-no-changes");
        } else {
            activeMessages.send(sender, "configuration.reload-success", MessageContext.builder()
                    .number("revision", result.activeRevision())
                    .build());
            sendActivationNotices(sender, result.changedCategories());
        }
        sendProblems(sender, result.problems());
        return true;
    }

    private boolean validate(CommandSender sender) {
        ConfigurationReloadResult result = manager.validate();
        if (!result.successful()) {
            messages.get().send(sender, "configuration.reload-failed");
            sendProblems(sender, result.problems());
            return true;
        }
        messages.get().send(sender, "configuration.validate-success", MessageContext.builder()
                .text("categories", categoryNames(result.changedCategories()))
                .build());
        sendProblems(sender, result.problems());
        return true;
    }

    private boolean status(CommandSender sender) {
        ConfigurationSnapshot snapshot = manager.active();
        messages.get().send(sender, "configuration.status", MessageContext.builder()
                .number("revision", snapshot.revision())
                .number("files", snapshot.documents().size())
                .build());
        return true;
    }

    private void sendActivationNotices(CommandSender sender, Set<ReloadCategory> categories) {
        if (categories.contains(ReloadCategory.NEXT_APPLICATION)) {
            messages.get().send(sender, "configuration.next-application");
        }
        if (categories.contains(ReloadCategory.NEXT_MATCH)) {
            messages.get().send(sender, "configuration.next-match");
        }
        if (categories.contains(ReloadCategory.RESTART)) {
            messages.get().send(sender, "configuration.restart-required");
        }
    }

    private void sendProblems(CommandSender sender, List<ConfigurationProblem> problems) {
        problems.stream().limit(MAX_VISIBLE_PROBLEMS).forEach(problem ->
                messages.get().send(sender, "configuration.reload-problem", MessageContext.builder()
                        .text("file", problem.file())
                        .text("path", problem.path())
                        .text("problem", problem.message())
                        .build()));
        if (problems.size() > MAX_VISIBLE_PROBLEMS) {
            sender.sendMessage(Component.text("...and " + (problems.size() - MAX_VISIBLE_PROBLEMS)
                    + " more diagnostics; see the server log."));
        }
    }

    private static String categoryNames(Set<ReloadCategory> categories) {
        if (categories.isEmpty()) {
            return "none";
        }
        return String.join(", ", categories.stream().map(category ->
                category.name().toLowerCase(Locale.ROOT).replace('_', '-')).toList());
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission(PERMISSION) || args.length != 1) {
            if (args.length >= 1
                    && "debug".equalsIgnoreCase(args[0])
                    && sender.hasPermission(
                    CombatLogoutService.DEBUG_PERMISSION)) {
                if (args.length == 2) {
                    return List.of("combatlogout", "region").stream()
                            .filter(value -> value.startsWith(
                                    args[1].toLowerCase(Locale.ROOT)))
                            .toList();
                }
                if (args.length == 3
                        && "region".equalsIgnoreCase(args[1])) {
                    return "here".startsWith(
                            args[2].toLowerCase(Locale.ROOT))
                            ? List.of("here") : List.of();
                }
            }
            if (args.length > 0
                    && "debug".equalsIgnoreCase(args[0])
                    && sender.hasPermission(
                    CombatLogoutService.DEBUG_PERMISSION)) {
                return combatLogouts.adminCompletions(args);
            }
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return SUBCOMMANDS.stream().filter(value -> value.startsWith(prefix)).toList();
    }
}
