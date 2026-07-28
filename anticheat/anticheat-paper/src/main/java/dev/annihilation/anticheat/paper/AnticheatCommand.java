package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.common.evidence.ReplayId;
import dev.annihilation.anticheat.common.evidence.ShadowEvidence;
import dev.annihilation.anticheat.common.metrics.ProcessingMetrics;
import dev.annihilation.anticheat.common.state.PlayerStateEngine;
import dev.annihilation.anticheat.common.uncertainty.TickHealthMonitor;
import dev.annihilation.anticheat.paper.config.ConfigurationService;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

final class AnticheatCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBCOMMANDS = List.of("alerts", "verbose", "inspect", "evidence",
            "status", "profile", "replay", "checks", "health", "reload");
    private static final List<String> ALL_SUBCOMMANDS = java.util.stream.Stream.concat(
            SUBCOMMANDS.stream(), java.util.stream.Stream.of("calibrate", "debug")).toList();
    private final PlayerStateEngine engine;
    private final TickHealthMonitor tickHealth;
    private final ProcessingMetrics metrics;
    private final ConfigurationService configuration;
    private final LiveAnalysisService live;
    private final StaffAlertService staffAlerts;
    private final Runnable afterReload;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    AnticheatCommand(PlayerStateEngine engine, TickHealthMonitor tickHealth, ProcessingMetrics metrics,
                     ConfigurationService configuration, LiveAnalysisService live,
                     StaffAlertService staffAlerts, Runnable afterReload) {
        this.engine = Objects.requireNonNull(engine, "engine");
        this.tickHealth = Objects.requireNonNull(tickHealth, "tickHealth");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
        this.configuration = Objects.requireNonNull(configuration, "configuration");
        this.live = Objects.requireNonNull(live, "live");
        this.staffAlerts = Objects.requireNonNull(staffAlerts, "staffAlerts");
        this.afterReload = Objects.requireNonNull(afterReload, "afterReload");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] arguments) {
        String subcommand = arguments.length == 0 ? "status" : arguments[0].toLowerCase(Locale.ROOT);
        var permissions = configuration.current().permissions();
        switch (subcommand) {
            case "alerts" -> {
                if (!permission(sender, permissions.alerts()) || !(sender instanceof Player player)) return true;
                send(sender, staffAlerts.toggleAlerts(player) ? "<aqua>Staff alerts are now <green>enabled</green>.</aqua>"
                        : "<aqua>Staff alerts are now <red>disabled</red>.</aqua>");
            }
            case "verbose" -> {
                if (!permission(sender, permissions.verbose()) || !(sender instanceof Player player)) return true;
                send(sender, staffAlerts.toggleVerbose(player) ? "<aqua>Verbose evidence is now <green>enabled</green>.</aqua>"
                        : "<aqua>Verbose evidence is now <red>disabled</red>.</aqua>");
            }
            case "inspect" -> {
                if (!permission(sender, permissions.inspect())) return true;
                inspect(sender, argument(sender, arguments, 1, "Usage: /ac inspect <player>"));
            }
            case "evidence" -> {
                if (!permission(sender, permissions.inspect())) return true;
                String player = argument(sender, arguments, 1, "Usage: /ac evidence <player> [count]");
                if (player != null) evidence(sender, player, count(arguments, 2));
            }
            case "profile" -> {
                if (!permission(sender, permissions.inspect())) return true;
                profile(sender, argument(sender, arguments, 1, "Usage: /ac profile <player>"));
            }
            case "replay" -> {
                if (!permission(sender, permissions.replay())) return true;
                replay(sender, argument(sender, arguments, 1, "Usage: /ac replay <replay-id>"));
            }
            case "status" -> {
                if (!permission(sender, permissions.admin())) return true;
                sender.sendMessage(Component.text("[AC] SHADOW; punishments disabled; tracked=" + engine.trackedPlayers()
                        + "; evidence=" + live.repository().size() + "; notificationQueue=" + live.outbox().size()));
                sender.sendMessage(Component.text("[AC] Experimental alerts are suppressed by default; suspicious raw evidence is still persisted. Use /ac evidence <player>, /ac profile <player>, or /ac debug combat <player>."));
            }
            case "health" -> {
                if (!permission(sender, permissions.admin())) return true;
                ProcessingMetrics.Snapshot processing = metrics.snapshot();
                var stages = live.performance();
                sender.sendMessage(Component.text("[AC] tick=" + tickHealth.snapshot().tick()
                        + " lastTickMs=" + round(tickHealth.snapshot().lastTickMillis()) + " backlog=" + engine.backlog()
                        + " rejected=" + engine.rejectedObservations() + " packetAvgUs=" + round(processing.averageNanos() / 1_000.0D)
                        + " storageQueued=" + live.storage().queuedWrites() + " storageDropped=" + live.storage().droppedWrites()
                        + " notificationDropped=" + live.outbox().dropped()));
                sender.sendMessage(Component.text("[AC] avgUs movement=" + micros(stages.movement())
                        + " collision=" + micros(stages.collision()) + " reach=" + micros(stages.reach())
                        + " mining=" + micros(stages.mining()) + " history=" + micros(stages.combatHistory())
                        + " evidence=" + micros(stages.evidence()) + " alert=" + micros(stages.alert())));
            }
            case "checks" -> {
                if (!permission(sender, permissions.admin())) return true;
                var checks = configuration.current().checks();
                sender.sendMessage(Component.text("[AC] shadow checks: movement=" + checks.movementPrediction()
                        + ", timer=" + checks.timer() + ", velocity=" + checks.velocity()
                        + ", invalid-ground=" + checks.invalidGround() + ", impossible-packets=" + checks.impossiblePackets()
                        + ", reach=" + checks.reach() + ", mining=" + checks.mining()
                        + "; all maturity=EXPERIMENTAL; enforcement=false"));
            }
            case "reload" -> {
                if (!permission(sender, permissions.admin())) return true;
                boolean reloaded = configuration.reload();
                if (reloaded) afterReload.run();
                sender.sendMessage(Component.text(reloaded ? "[AC] Valid configuration snapshot published."
                        : "[AC] Reload rejected; the previous configuration remains active."));
            }
            case "calibrate" -> {
                if (!permission(sender, permissions.admin())) return true;
                calibrate(sender, arguments);
            }
            case "debug" -> {
                if (!permission(sender, permissions.inspect())) return true;
                debug(sender, arguments);
            }
            default -> sender.sendMessage(Component.text("[AC] " + String.join(", ", ALL_SUBCOMMANDS)));
        }
        return true;
    }

    private void inspect(CommandSender sender, String playerName) {
        if (playerName == null) return;
        List<ShadowEvidence> recent = live.repository().recentByName(playerName, 1);
        if (recent.isEmpty()) { sender.sendMessage(Component.text("[AC] No in-memory evidence for " + playerName + ".")); return; }
        ShadowEvidence evidence = recent.getFirst();
        sender.sendMessage(Component.text("[AC] " + evidence.context().playerName() + " | "
                + StaffAlertService.friendlyCheck(evidence.finding().checkId()) + " | " + evidence.severity()
                + " | " + evidence.maturity() + " | " + evidence.family()
                + " | confidence=" + Math.round(evidence.confidence() * 100.0D) + "% | VL=" + round(evidence.violationLevel())
                + " | class=" + evidence.context().annihilationClass() + " | team=" + evidence.context().team()
                + " | phase=" + evidence.context().phase()));
        sender.sendMessage(Component.text("[AC] evidence=" + evidence.id().value() + " replay=" + evidence.replayId().value()
                + " | " + evidence.finding().explanation()));
    }

    private void evidence(CommandSender sender, String playerName, int count) {
        List<ShadowEvidence> records = live.repository().recentByName(playerName, count);
        if (records.isEmpty()) { sender.sendMessage(Component.text("[AC] No in-memory evidence for " + playerName + ".")); return; }
        for (ShadowEvidence evidence : records) sender.sendMessage(Component.text("[AC] " + evidence.finding().timestamp()
                + " " + evidence.id().value() + " " + evidence.severity() + " "
                + StaffAlertService.friendlyCheck(evidence.finding().checkId()) + " " + evidence.maturity()
                + " VL=" + round(evidence.violationLevel())));
    }

    private void profile(CommandSender sender, String playerName) {
        if (playerName == null) return;
        var profiles = live.familyProfiles(playerName);
        if (profiles.isEmpty()) { sender.sendMessage(Component.text("[AC] No live family profile for " + playerName + ".")); return; }
        for (var profile : profiles) {
            sender.sendMessage(Component.text("[AC] " + playerName + " " + profile.family()
                    + " observations=" + profile.observationCount() + " suspicious=" + profile.suspiciousCount()
                    + " invalid=" + profile.invalidCount() + " inconclusive=" + profile.inconclusiveCount()
                    + " repetition=" + profile.repetition() + " confidence="
                    + Math.round(profile.confidence() * 100.0D) + "% severity=" + profile.severity()
                    + " decayingEvidence=" + round(profile.decayingEvidence()) + " consistency="
                    + Math.round(profile.recentPatternConsistency() * 100.0D) + "%"));
        }
    }

    private void replay(CommandSender sender, String value) {
        if (value == null) return;
        try {
            ReplayId id = new ReplayId(value.toUpperCase(Locale.ROOT));
            var path = live.storage().replayPath(id);
            sender.sendMessage(Component.text(path.isPresent() ? "[AC] Replay " + id + " stored at " + path.orElseThrow().toAbsolutePath()
                    : "[AC] Replay " + id + " is unavailable or still being written."));
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(Component.text("[AC] Invalid replay ID."));
        }
    }

    private void calibrate(CommandSender sender, String[] arguments) {
        if (arguments.length < 3) {
            sender.sendMessage(Component.text("[AC] Usage: /ac calibrate <start|stop|report> <player>"));
            return;
        }
        String action = arguments[1].toLowerCase(Locale.ROOT);
        String playerName = arguments[2];
        if ("report".equals(action)) {
            sender.sendMessage(Component.text("[AC] " + live.calibration().report(playerName)
                    .orElse("No calibration report for " + playerName + ".")));
            return;
        }
        Player target = sender.getServer().getPlayerExact(playerName);
        if (target == null) {
            sender.sendMessage(Component.text("[AC] Player must be online for calibration " + action + "."));
            return;
        }
        if ("start".equals(action)) {
            boolean fresh = live.calibration().start(target);
            sender.sendMessage(Component.text("[AC] Calibration capture " + (fresh ? "started" : "restarted")
                    + " for " + target.getName() + ". This does not alter global thresholds."));
        } else if ("stop".equals(action)) {
            sender.sendMessage(Component.text(live.calibration().stop(target)
                    .map(file -> "[AC] Calibration stopped; sanitized trace queued as " + file + ".")
                    .orElse("[AC] No active calibration for " + target.getName() + ".")));
        } else {
            sender.sendMessage(Component.text("[AC] Usage: /ac calibrate <start|stop|report> <player>"));
        }
    }

    private void debug(CommandSender sender, String[] arguments) {
        if (arguments.length < 3 || !List.of("movement", "combat", "mining")
                .contains(arguments[1].toLowerCase(Locale.ROOT))) {
            sender.sendMessage(Component.text("[AC] Usage: /ac debug <movement|combat|mining> <player>"));
            return;
        }
        String family = arguments[1].toLowerCase(Locale.ROOT);
        sender.sendMessage(Component.text("[AC] " + live.calibration().debug(family, arguments[2])
                .orElse("No " + family + " diagnostic sample for " + arguments[2] + ".")));
    }

    private boolean permission(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) return true;
        sender.sendMessage(miniMessage.deserialize(configuration.current().messages().prefix()
                + configuration.current().messages().noPermission()));
        return false;
    }

    private static String argument(CommandSender sender, String[] args, int index, String usage) {
        if (index < args.length) return args[index];
        sender.sendMessage(Component.text("[AC] " + usage));
        return null;
    }

    private static int count(String[] args, int index) {
        if (index >= args.length) return 5;
        try { return Math.max(1, Math.min(25, Integer.parseInt(args[index]))); }
        catch (NumberFormatException ignored) { return 5; }
    }

    private void send(CommandSender sender, String message) { sender.sendMessage(miniMessage.deserialize(message)); }
    private static double round(double value) { return Math.round(value * 100.0D) / 100.0D; }
    private static double micros(ProcessingMetrics.Snapshot value) { return round(value.averageNanos() / 1_000.0D); }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return ALL_SUBCOMMANDS.stream().filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        if (args.length == 2 && List.of("inspect", "evidence", "profile").contains(args[0].toLowerCase(Locale.ROOT))) {
            return sender.getServer().getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && "calibrate".equalsIgnoreCase(args[0])) {
            return List.of("start", "stop", "report").stream()
                    .filter(value -> value.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && "debug".equalsIgnoreCase(args[0])) {
            return List.of("movement", "combat", "mining").stream()
                    .filter(value -> value.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 3 && ("calibrate".equalsIgnoreCase(args[0])
                || "debug".equalsIgnoreCase(args[0]))) {
            return sender.getServer().getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[2].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
