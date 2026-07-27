package me.jadehypixel.annihilation.boss;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class BossAdminCommand implements TabExecutor {
    public static final String PERMISSION = "annihilation.admin.boss";
    private final BossLifecycleService lifecycle;
    private final Runnable reload;

    public BossAdminCommand(BossLifecycleService lifecycle, Runnable reload) {
        this.lifecycle = Objects.requireNonNull(lifecycle, "lifecycle");
        this.reload = Objects.requireNonNull(reload, "reload");
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(Component.text("You do not have permission.",
                    NamedTextColor.RED));
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            BossLifecycleService.Status status = lifecycle.status();
            sender.sendMessage(Component.text(
                    "Boss state: " + status.state() + " phase=" + status.phase(),
                    NamedTextColor.GOLD));
            sender.sendMessage(Component.text(
                    "Match=" + status.matchId()
                            + " type=" + status.type()
                            + " boss=" + status.bossId()
                            + " encounter=" + status.encounterId(),
                    NamedTextColor.GRAY));
            sender.sendMessage(Component.text(
                    "Health=" + String.format(Locale.ROOT, "%.1f", status.health())
                            + " cooldown=" + status.cooldownSeconds() + "s"
                            + " portal=" + status.portalActive()
                            + " worldLoaded=" + status.worldLoaded(),
                    NamedTextColor.GRAY));
            if (status.configurationProblem() != null
                    && !status.configurationProblem().isBlank()) {
                sender.sendMessage(Component.text(
                        "Blocked: " + status.configurationProblem(),
                        NamedTextColor.RED));
            }
            return true;
        }
        boolean success;
        try {
            success = switch (args[0].toLowerCase(Locale.ROOT)) {
                case "forcespawn" -> args.length == 2
                        && sender instanceof Player player
                        && BossType.parse(args[1]).map(type ->
                        lifecycle.forceSpawnAt(type, player.getLocation())).orElse(false);
                case "kill" -> lifecycle.kill();
                case "cooldown" -> {
                    lifecycle.skipCooldown();
                    yield true;
                }
                case "reset" -> {
                    lifecycle.reset();
                    yield true;
                }
                case "reload" -> {
                    reload.run();
                    yield true;
                }
                default -> false;
            };
        } catch (RuntimeException exception) {
            sender.sendMessage(Component.text(
                    "Boss command failed: " + exception.getMessage(),
                    NamedTextColor.RED));
            return true;
        }
        sender.sendMessage(Component.text(
                success ? "Boss command completed." : "Boss command could not run in the current state.",
                success ? NamedTextColor.GREEN : NamedTextColor.RED));
        return true;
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
        if (args.length == 1) {
            return List.of("status", "forcespawn", "kill", "cooldown", "reset", "reload");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("forcespawn")) {
            return List.of("the_wither", "celariel", "firwen");
        }
        return List.of();
    }
}
