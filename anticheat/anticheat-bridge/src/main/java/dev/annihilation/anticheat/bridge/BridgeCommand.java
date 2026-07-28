package dev.annihilation.anticheat.bridge;

import dev.annihilation.anticheat.common.evidence.ShadowEvidence;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

final class BridgeCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBCOMMANDS = List.of(
            "status", "health", "checks", "alerts", "verbose",
            "inspect", "reload", "testalert");
    private final Supplier<BridgeConfiguration> configuration;
    private final BridgeDetectionService detection;
    private final GrimFlagIngress ingress;
    private final BridgeEvidenceStorage storage;
    private final StaffAlertPublisher staffAlerts;
    private final Supplier<Integer> outboxSize;
    private final Supplier<Long> outboxDropped;
    private final Supplier<String> grimVersion;
    private final String bridgeVersion;
    private final Runnable reload;

    BridgeCommand(
            Supplier<BridgeConfiguration> configuration,
            BridgeDetectionService detection,
            GrimFlagIngress ingress,
            BridgeEvidenceStorage storage,
            StaffAlertPublisher staffAlerts,
            Supplier<Integer> outboxSize,
            Supplier<Long> outboxDropped,
            Supplier<String> grimVersion,
            String bridgeVersion,
            Runnable reload) {
        this.configuration = configuration;
        this.detection = detection;
        this.ingress = ingress;
        this.storage = storage;
        this.staffAlerts = staffAlerts;
        this.outboxSize = outboxSize;
        this.outboxDropped = outboxDropped;
        this.grimVersion = grimVersion;
        this.bridgeVersion = bridgeVersion;
        this.reload = reload;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label,
                             String[] arguments) {
        String subcommand = arguments.length == 0
                ? "status" : arguments[0].toLowerCase(Locale.ROOT);
        BridgeConfiguration.PermissionSettings permissions =
                configuration.get().permissions();
        switch (subcommand) {
            case "status" -> {
                if (!allowed(sender, permissions.admin())) {
                    return true;
                }
                BridgeConfiguration.PreventionSettings prevention =
                        configuration.get().prevention();
                sender.sendMessage(Component.text(
                        "[AC] PREVENT+REPORT; Grim=" + grimVersion.get()
                                + "; bridge=" + bridgeVersion
                                + "; reach=" + prevention.reach()
                                + "; fastbreak=" + prevention.fastBreak()
                                + "; punishments=false; movement-setbacks=false",
                        NamedTextColor.AQUA));
            }
            case "health" -> {
                if (!allowed(sender, permissions.admin())) {
                    return true;
                }
                GrimFlagIngress.Snapshot incoming = ingress.snapshot();
                BridgeEvidenceStorage.Snapshot persisted = storage.snapshot();
                BridgeDetectionService.Snapshot findings = detection.snapshot();
                sender.sendMessage(Component.text(
                        "[AC] flags=" + incoming.total()
                                + " cancelled=" + incoming.cancelled()
                                + " nativePreventionFlags=" + incoming.nativeHandled()
                                + " ignored=" + incoming.ignored()
                                + " ingressQueued=" + incoming.queued()
                                + " ingressDropped=" + incoming.dropped(),
                        NamedTextColor.GRAY));
                sender.sendMessage(Component.text(
                        "[AC] accepted=" + findings.accepted()
                                + " suppressed=" + findings.suppressed()
                                + " retained=" + findings.retainedEvidence()
                                + " stored=" + persisted.stored()
                                + " storageQueued=" + persisted.queued()
                                + " storageDropped=" + persisted.dropped()
                                + " discordQueued=" + outboxSize.get()
                                + " discordDropped=" + outboxDropped.get(),
                        NamedTextColor.GRAY));
            }
            case "checks" -> {
                if (!allowed(sender, permissions.admin())) {
                    return true;
                }
                sender.sendMessage(Component.text(
                        "[AC] Simulation is report-only; Reach and FastBreak are "
                                + "prevented when configured and always recorded. "
                                + "All other Grim flags are cancelled and ignored.",
                        NamedTextColor.AQUA));
            }
            case "alerts" -> {
                if (!(sender instanceof Player player)
                        || !allowed(sender, permissions.alerts())) {
                    return true;
                }
                Boolean requested = requestedState(arguments);
                if (arguments.length >= 2 && requested == null) {
                    sender.sendMessage(Component.text("Usage: /ac alerts [on|off]"));
                    return true;
                }
                boolean enabled = requested == null
                        ? staffAlerts.toggleAlerts(player)
                        : staffAlerts.setAlerts(player, requested);
                sender.sendMessage(Component.text(
                        "Anticheat alerts " + (enabled ? "enabled." : "disabled."),
                        enabled ? NamedTextColor.GREEN : NamedTextColor.RED));
            }
            case "verbose" -> {
                if (!(sender instanceof Player player)
                        || !allowed(sender, permissions.verbose())) {
                    return true;
                }
                Boolean requested = requestedState(arguments);
                if (arguments.length >= 2 && requested == null) {
                    sender.sendMessage(Component.text("Usage: /ac verbose [on|off]"));
                    return true;
                }
                boolean enabled = requested == null
                        ? staffAlerts.toggleVerbose(player)
                        : staffAlerts.setVerbose(player, requested);
                sender.sendMessage(Component.text(
                        "Verbose anticheat evidence "
                                + (enabled ? "enabled." : "disabled."),
                        enabled ? NamedTextColor.GREEN : NamedTextColor.RED));
            }
            case "inspect" -> {
                if (!allowed(sender, permissions.inspect())) {
                    return true;
                }
                if (arguments.length < 2) {
                    sender.sendMessage(Component.text("Usage: /ac inspect <player>"));
                    return true;
                }
                inspect(sender, arguments[1]);
            }
            case "reload" -> {
                if (!allowed(sender, permissions.admin())) {
                    return true;
                }
                reload.run();
                sender.sendMessage(Component.text(
                        "Anticheat configuration reload attempted; check console and /ac health.",
                        NamedTextColor.AQUA));
            }
            case "testalert" -> {
                if (!allowed(sender, permissions.admin())) {
                    return true;
                }
                Player target = arguments.length >= 2
                        ? sender.getServer().getPlayerExact(arguments[1])
                        : sender instanceof Player player ? player : null;
                if (target == null) {
                    sender.sendMessage(Component.text(
                            "Usage from console: /ac testalert <online-player>",
                            NamedTextColor.RED));
                    return true;
                }
                ShadowEvidence evidence = detection.submitTestAlert(target, bridgeVersion);
                sender.sendMessage(Component.text(
                        "Test alert published with event ID " + evidence.id().value() + ".",
                        NamedTextColor.GREEN));
            }
            default -> sender.sendMessage(Component.text(
                    "[AC] " + String.join(", ", SUBCOMMANDS)));
        }
        return true;
    }

    private void inspect(CommandSender sender, String playerName) {
        List<ShadowEvidence> evidence =
                detection.repository().recentByName(playerName, 5);
        if (evidence.isEmpty()) {
            sender.sendMessage(Component.text(
                    "[AC] No retained evidence for " + playerName + "."));
            return;
        }
        for (ShadowEvidence finding : evidence) {
            sender.sendMessage(Component.text(
                    "[AC] " + finding.id().value()
                            + " " + finding.finding().timestamp()
                            + " " + StaffAlertPublisher.friendlyCheck(
                            finding.finding().checkId())
                            + " " + finding.severity()
                            + " VL=" + String.format(Locale.ROOT, "%.1f",
                            finding.violationLevel())
                            + " " + finding.rawVerbose(),
                    NamedTextColor.GRAY));
        }
    }

    private boolean allowed(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) {
            return true;
        }
        sender.sendMessage(Component.text(
                "You do not have permission.", NamedTextColor.RED));
        return false;
    }

    private static Boolean requestedState(String[] arguments) {
        if (arguments.length < 2) {
            return null;
        }
        return switch (arguments[1].toLowerCase(Locale.ROOT)) {
            case "on" -> true;
            case "off" -> false;
            default -> null;
        };
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command,
                                      String alias, String[] arguments) {
        if (arguments.length == 1) {
            String prefix = arguments[0].toLowerCase(Locale.ROOT);
            return SUBCOMMANDS.stream().filter(value -> value.startsWith(prefix)).toList();
        }
        if (arguments.length == 2
                && ("inspect".equalsIgnoreCase(arguments[0])
                || "testalert".equalsIgnoreCase(arguments[0]))) {
            return sender.getServer().getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT)
                            .startsWith(arguments[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (arguments.length == 2
                && ("alerts".equalsIgnoreCase(arguments[0])
                || "verbose".equalsIgnoreCase(arguments[0]))) {
            String prefix = arguments[1].toLowerCase(Locale.ROOT);
            return List.of("on", "off").stream()
                    .filter(value -> value.startsWith(prefix))
                    .toList();
        }
        return List.of();
    }
}
