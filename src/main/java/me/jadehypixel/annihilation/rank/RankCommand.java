package me.jadehypixel.annihilation.rank;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class RankCommand implements TabExecutor {
    public static final String PERMISSION = "annihilation.command.rank";
    private static final NumberFormat NUMBERS = NumberFormat.getIntegerInstance(Locale.US);

    private final RankXpService rankXp;
    private final RankService ranks;
    private final RankPlayerDirectory players;

    public RankCommand(RankXpService rankXp, RankService ranks, RankPlayerDirectory players) {
        this.rankXp = Objects.requireNonNull(rankXp, "rankXp");
        this.ranks = Objects.requireNonNull(ranks, "ranks");
        this.players = Objects.requireNonNull(players, "players");
    }

    @Override
    public boolean onCommand(
            CommandSender sender, Command command, String label, String[] arguments) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(Component.text(
                    "You do not have permission to use /rank.", NamedTextColor.RED));
            return true;
        }
        if (arguments.length > 1) {
            sender.sendMessage(Component.text("Use /rank [player].", NamedTextColor.YELLOW));
            return true;
        }

        RankPlayerDirectory.RankPlayer target;
        if (arguments.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(Component.text(
                        "Console must use /rank <player>.", NamedTextColor.RED));
                return true;
            }
            target = RankPlayerDirectory.RankPlayer.online(player);
        } else {
            target = players.find(arguments[0]).orElse(null);
            if (target == null) {
                sender.sendMessage(Component.text(
                        "No stored Rank XP profile was found for that player.",
                        NamedTextColor.RED));
                return true;
            }
        }

        sendProfile(sender, target);
        return true;
    }

    private void sendProfile(CommandSender sender, RankPlayerDirectory.RankPlayer target) {
        long total = rankXp.getRankXp(target.playerId());
        RankProgress progress = ranks.progress(total);
        sender.sendMessage(Component.empty());
        sender.sendMessage(Component.text(
                target.name() + "'s Rank", NamedTextColor.GOLD, TextDecoration.BOLD));
        sender.sendMessage(Component.text("Rank: ", NamedTextColor.GRAY)
                .append(Component.text(progress.currentRank().displayName(), NamedTextColor.AQUA)));
        sender.sendMessage(Component.text("Rank XP: ", NamedTextColor.GRAY)
                .append(Component.text(NUMBERS.format(total), NamedTextColor.GREEN)));
        if (progress.nextRank().isEmpty()) {
            sender.sendMessage(Component.text(
                    "Maximum Rank: Annihilator", NamedTextColor.LIGHT_PURPLE));
            return;
        }

        RankDefinition next = progress.nextRank().orElseThrow();
        int percentage = (int) Math.round(progress.fraction() * 100.0D);
        sender.sendMessage(Component.text("Next Rank: ", NamedTextColor.GRAY)
                .append(Component.text(next.displayName(), NamedTextColor.YELLOW)));
        sender.sendMessage(Component.text("Progress: ", NamedTextColor.GRAY)
                .append(Component.text(
                        NUMBERS.format(progress.earnedInCurrentRank()) + " / "
                                + NUMBERS.format(progress.requiredForNextRank()),
                        NamedTextColor.WHITE)));
        sender.sendMessage(progressBar(progress.fraction())
                .append(Component.text(" " + percentage + "%", NamedTextColor.GRAY)));
    }

    static Component progressBar(double fraction) {
        int filled = Math.max(0, Math.min(10, (int) Math.floor(fraction * 10.0D)));
        return Component.text("[", NamedTextColor.DARK_GRAY)
                .append(Component.text("█".repeat(filled), NamedTextColor.GREEN))
                .append(Component.text("░".repeat(10 - filled), NamedTextColor.DARK_GRAY))
                .append(Component.text("]", NamedTextColor.DARK_GRAY));
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] arguments) {
        if (!sender.hasPermission(PERMISSION) || arguments.length != 1) {
            return List.of();
        }
        String prefix = arguments[0].toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String name : players.knownNames()) {
            if (name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                matches.add(name);
            }
        }
        matches.sort(String.CASE_INSENSITIVE_ORDER);
        return matches;
    }
}
