package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.common.alert.AlertEvent;
import dev.annihilation.anticheat.common.alert.StaffAlertAccess;
import dev.annihilation.anticheat.paper.config.AnticheatConfiguration;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Server;
import org.bukkit.entity.Player;

final class StaffAlertService {
    private final Server server;
    private final Supplier<AnticheatConfiguration> configuration;
    private final Set<UUID> alertsDisabled = new HashSet<>();
    private final Set<UUID> verboseEnabled = new HashSet<>();
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    StaffAlertService(Server server, Supplier<AnticheatConfiguration> configuration) {
        this.server = server;
        this.configuration = configuration;
    }

    void publish(AlertEvent event) {
        AnticheatConfiguration config = configuration.get();
        if (!config.alerts().enabled()) return;
        Component concise = concise(event, config);
        Component verbose = verbose(event);
        for (Player recipient : server.getOnlinePlayers()) {
            if (!StaffAlertAccess.shouldReceive(recipient.hasPermission(config.permissions().alerts()),
                    alertsDisabled.contains(recipient.getUniqueId()))) continue;
            recipient.sendMessage(concise);
            if (isVerbose(recipient, config) && recipient.hasPermission(config.permissions().verbose())) recipient.sendMessage(verbose);
        }
    }

    boolean toggleAlerts(Player player) {
        if (!alertsDisabled.add(player.getUniqueId())) {
            alertsDisabled.remove(player.getUniqueId());
            return true;
        }
        return false;
    }

    boolean toggleVerbose(Player player) {
        if (!verboseEnabled.add(player.getUniqueId())) {
            verboseEnabled.remove(player.getUniqueId());
            return false;
        }
        return true;
    }

    private boolean isVerbose(Player player, AnticheatConfiguration config) {
        return verboseEnabled.contains(player.getUniqueId()) || config.alerts().verboseDefault();
    }

    private Component concise(AlertEvent event, AnticheatConfiguration config) {
        var evidence = event.evidence();
        String colour = config.alerts().colours().get(evidence.severity());
        String suffix = event.additionalTriggers() == 0 ? "" : " +" + event.additionalTriggers() + " aggregated";
        TextColor textColour = Objects.requireNonNullElse(TextColor.fromHexString(colour), TextColor.color(0x808080));
        TagResolver tags = TagResolver.builder()
                .resolver(Placeholder.unparsed("player", evidence.context().playerName()))
                .resolver(Placeholder.unparsed("check", friendlyCheck(evidence.finding().checkId())
                        + " [" + evidence.maturity().name() + "]" + suffix))
                .tag("check_colour", Tag.styling(textColour))
                .tag("confidence_colour", Tag.styling(textColour))
                .resolver(Placeholder.unparsed("confidence", Integer.toString((int) Math.round(evidence.confidence() * 100.0D))))
                .resolver(Placeholder.unparsed("vl", String.format(Locale.ROOT, "%.1f", evidence.violationLevel())))
                .build();
        Component message = miniMessage.deserialize(config.alerts().conciseFormat(), tags);
        return message.hoverEvent(HoverEvent.showText(hover(event)))
                .clickEvent(ClickEvent.runCommand("/ac inspect " + evidence.context().playerName()));
    }

    private static Component hover(AlertEvent event) {
        var evidence = event.evidence();
        var finding = evidence.finding();
        String text = "Check: " + friendlyCheck(finding.checkId())
                + "\nMaturity: " + evidence.maturity()
                + "\nFamily: " + evidence.family()
                + "\nConfidence: " + Math.round(evidence.confidence() * 100.0D) + "%"
                + "\nEvidence count: " + evidence.evidenceCount()
                + "\nUncertainty: " + String.format(Locale.ROOT, "%.3f", finding.uncertainty())
                + "\nObserved: " + finding.observed()
                + "\nLegal behavior considered: " + finding.legalEnvelope()
                + "\nRelevant modifiers: " + finding.trustedActions()
                + "\nWhy evidence remained invalid: " + finding.explanation()
                + "\nClass: " + evidence.context().annihilationClass()
                + "\nTeam: " + evidence.context().team() + "\nPhase: " + evidence.context().phase()
                + "\nPing estimate: " + finding.qualitativePingMillis() + " ms"
                + "\nTick health: " + String.format(Locale.ROOT, "%.1f ms", finding.tickDurationMillis())
                + "\nWorld: " + finding.position().world().value()
                + "\nCoordinates: " + String.format(Locale.ROOT, "%.2f, %.2f, %.2f", finding.position().x(), finding.position().y(), finding.position().z())
                + "\nReplay ID: " + evidence.replayId().value() + "\nEvidence ID: " + evidence.id().value();
        return Component.text(text);
    }

    private static Component verbose(AlertEvent event) {
        var evidence = event.evidence();
        return Component.text("AC evidence: " + evidence.finding().explanation()
                + " [residual=" + String.format(Locale.ROOT, "%.4f", evidence.finding().residual())
                + ", uncertainty=" + String.format(Locale.ROOT, "%.2f", evidence.finding().uncertainty()) + "]");
    }

    static String friendlyCheck(String id) {
        if (id.startsWith("movement_prediction")) return "Movement Prediction";
        if (id.startsWith("movement_timer")) return "Timer";
        if (id.startsWith("velocity_response")) return "Velocity";
        if (id.startsWith("invalid_ground")) return "Invalid Ground";
        if (id.startsWith("impossible_packet")) return "Impossible Packet Values";
        if (id.startsWith("reach")) return "Historical Reach";
        if (id.startsWith("mining")) return "Mining Sequence";
        return id.replace('_', ' ');
    }
}
