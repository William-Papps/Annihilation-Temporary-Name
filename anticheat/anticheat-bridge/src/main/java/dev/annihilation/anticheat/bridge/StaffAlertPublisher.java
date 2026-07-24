package dev.annihilation.anticheat.bridge;

import dev.annihilation.anticheat.common.alert.AlertEvent;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Server;
import org.bukkit.entity.Player;

final class StaffAlertPublisher {
    private final Server server;
    private final Supplier<BridgeConfiguration> configuration;
    private final Set<UUID> alertsDisabled = new HashSet<>();
    private final Set<UUID> verboseEnabled = new HashSet<>();

    StaffAlertPublisher(Server server, Supplier<BridgeConfiguration> configuration) {
        this.server = server;
        this.configuration = configuration;
    }

    void publish(AlertEvent event) {
        BridgeConfiguration config = configuration.get();
        if (!config.staffAlerts().enabled()) {
            return;
        }
        Component concise = concise(event);
        Component verbose = verbose(event);
        for (Player recipient : server.getOnlinePlayers()) {
            if (!recipient.hasPermission(config.permissions().alerts())
                    || alertsDisabled.contains(recipient.getUniqueId())) {
                continue;
            }
            recipient.sendMessage(concise);
            if ((verboseEnabled.contains(recipient.getUniqueId())
                    || config.staffAlerts().verboseDefault())
                    && recipient.hasPermission(config.permissions().verbose())) {
                recipient.sendMessage(verbose);
            }
        }
    }

    boolean toggleAlerts(Player player) {
        if (alertsDisabled.remove(player.getUniqueId())) {
            return true;
        }
        alertsDisabled.add(player.getUniqueId());
        return false;
    }

    boolean setAlerts(Player player, boolean enabled) {
        if (enabled) {
            alertsDisabled.remove(player.getUniqueId());
        } else {
            alertsDisabled.add(player.getUniqueId());
        }
        return enabled;
    }

    boolean toggleVerbose(Player player) {
        if (verboseEnabled.remove(player.getUniqueId())) {
            return false;
        }
        verboseEnabled.add(player.getUniqueId());
        return true;
    }

    boolean setVerbose(Player player, boolean enabled) {
        if (enabled) {
            verboseEnabled.add(player.getUniqueId());
        } else {
            verboseEnabled.remove(player.getUniqueId());
        }
        return enabled;
    }

    private static Component concise(AlertEvent event) {
        var evidence = event.evidence();
        String aggregated = event.additionalTriggers() == 0L
                ? "" : " +" + event.additionalTriggers() + " aggregated";
        return Component.text("[AC " + evidence.severity() + "] ",
                        severityColour(evidence.severity().name()))
                .append(Component.text(evidence.context().playerName(), NamedTextColor.WHITE))
                .append(Component.text(" - ", NamedTextColor.GRAY))
                .append(Component.text(activity(evidence.finding().checkId()),
                        NamedTextColor.GRAY))
                .append(Component.text(" [score " + oneDecimal(evidence.violationLevel())
                        + aggregated + "]", NamedTextColor.YELLOW))
                .hoverEvent(HoverEvent.showText(hover(event)))
                .clickEvent(ClickEvent.runCommand(
                        "/ac inspect " + evidence.context().playerName()));
    }

    private static Component hover(AlertEvent event) {
        var evidence = event.evidence();
        var finding = evidence.finding();
        return Component.text(
                "Mode: DETECTION ONLY"
                        + "\nEvent ID: " + evidence.id().value()
                        + "\nEngine: " + evidence.engineName() + " " + evidence.engineVersion()
                        + "\nCheck: " + friendlyCheck(finding.checkId())
                        + "\nFamily: " + evidence.family()
                        + "\nSeverity: " + evidence.severity()
                        + "\nEvidence count: " + evidence.evidenceCount()
                        + "\nPing: " + finding.qualitativePingMillis() + " ms"
                        + "\nTPS tick estimate: " + oneDecimal(finding.tickDurationMillis()) + " ms"
                        + "\nClass / Team / Phase: " + evidence.context().annihilationClass()
                        + " / " + evidence.context().team() + " / " + evidence.context().phase()
                        + "\nMatch / Map: " + evidence.context().match()
                        + " / " + evidence.context().map()
                        + "\nWorld: " + finding.position().world().value()
                        + "\nCoordinates: " + String.format(Locale.ROOT, "%.2f, %.2f, %.2f",
                        finding.position().x(), finding.position().y(), finding.position().z())
                        + "\nTrusted actions: " + finding.trustedActions()
                        + "\nEvidence: " + evidence.rawVerbose());
    }

    private static Component verbose(AlertEvent event) {
        var evidence = event.evidence();
        return Component.text("[AC " + evidence.id().value() + "] "
                + evidence.finding().explanation(), NamedTextColor.GRAY);
    }

    static String friendlyCheck(String id) {
        return switch (id) {
            case "grim_simulation" -> "Unusual Movement";
            case "grim_reach" -> "Possible Extended Reach";
            case "grim_fastbreak" -> "Possible Fast Breaking";
            case "bridge_test" -> "Alert Connection Test";
            default -> id.replace('_', ' ');
        };
    }

    private static String activity(String id) {
        String friendly = friendlyCheck(id);
        if (friendly.isEmpty()) {
            return friendly;
        }
        return Character.toLowerCase(friendly.charAt(0)) + friendly.substring(1);
    }

    private static NamedTextColor severityColour(String severity) {
        return switch (severity) {
            case "CRITICAL" -> NamedTextColor.RED;
            case "HIGH" -> NamedTextColor.GOLD;
            case "MEDIUM" -> NamedTextColor.YELLOW;
            default -> NamedTextColor.GRAY;
        };
    }

    private static String oneDecimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
