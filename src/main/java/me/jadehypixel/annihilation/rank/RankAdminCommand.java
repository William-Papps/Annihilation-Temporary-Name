package me.jadehypixel.annihilation.rank;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.logging.Logger;

public final class RankAdminCommand implements TabExecutor {
    public static final String PERMISSION = "annihilation.rank.admin";
    private static final String USAGE =
            "Use /rankadmin <get|add|remove|set> <player> [amount].";
    private static final NumberFormat NUMBERS = NumberFormat.getIntegerInstance(Locale.US);
    private static final List<String> ACTIONS = List.of("get", "add", "remove", "set");

    private final RankXpService rankXp;
    private final RankPlayerDirectory players;
    private final Logger logger;

    public RankAdminCommand(
            RankXpService rankXp, RankPlayerDirectory players, Logger logger) {
        this.rankXp = Objects.requireNonNull(rankXp, "rankXp");
        this.players = Objects.requireNonNull(players, "players");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    @Override
    public boolean onCommand(
            CommandSender sender, Command command, String label, String[] arguments) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(Component.text(
                    "You do not have permission to administer Rank XP.", NamedTextColor.RED));
            return true;
        }
        if (arguments.length < 2 || arguments.length > 3
                || !ACTIONS.contains(arguments[0].toLowerCase(Locale.ROOT))) {
            sender.sendMessage(Component.text(USAGE, NamedTextColor.YELLOW));
            return true;
        }

        String action = arguments[0].toLowerCase(Locale.ROOT);
        RankPlayerDirectory.RankPlayer target = players.find(arguments[1]).orElse(null);
        if (target == null) {
            sender.sendMessage(Component.text(
                    "Player not found. They must be online or stored locally.",
                    NamedTextColor.RED));
            return true;
        }
        if (action.equals("get")) {
            if (arguments.length != 2) {
                sender.sendMessage(Component.text(USAGE, NamedTextColor.YELLOW));
                return true;
            }
            long amount = rankXp.getRankXp(target.playerId());
            sender.sendMessage(Component.text(
                    target.name() + ": " + NUMBERS.format(amount) + " Rank XP ("
                            + rankXp.getRankForXp(amount).displayName() + ")",
                    NamedTextColor.AQUA));
            return true;
        }
        if (arguments.length != 3) {
            sender.sendMessage(Component.text(USAGE, NamedTextColor.YELLOW));
            return true;
        }

        long amount;
        try {
            amount = Long.parseLong(arguments[2]);
        } catch (NumberFormatException invalid) {
            return invalidAmount(sender, action);
        }
        if (amount < 0L || (!action.equals("set") && amount == 0L)) {
            return invalidAmount(sender, action);
        }

        long previous = rankXp.getRankXp(target.playerId());
        long next;
        RankXpAwardReason reason;
        try {
            switch (action) {
                case "add" -> {
                    next = Math.addExact(previous, amount);
                    reason = RankXpAwardReason.ADMIN_ADD;
                }
                case "remove" -> {
                    next = Math.max(0L, previous - Math.min(previous, amount));
                    reason = RankXpAwardReason.ADMIN_REMOVE;
                }
                case "set" -> {
                    next = amount;
                    reason = RankXpAwardReason.ADMIN_SET;
                }
                default -> throw new IllegalStateException("Unexpected action " + action);
            }
        } catch (ArithmeticException overflow) {
            sender.sendMessage(Component.text(
                    "That operation would exceed the Rank XP storage limit.",
                    NamedTextColor.RED));
            return true;
        }

        RankXpAwardResult result = rankXp.setRankXp(target.playerId(), next, reason);
        logger.info("Rank admin executor=" + sender.getName() + " action=" + action
                + " target=" + target.playerId() + " old=" + previous + " new=" + next);
        sender.sendMessage(Component.text(
                target.name() + ": " + NUMBERS.format(result.previousRankXp()) + " → "
                        + NUMBERS.format(result.newRankXp()) + " Rank XP; "
                        + result.previousRank().displayName() + " → "
                        + result.newRank().displayName(),
                NamedTextColor.GREEN));
        return true;
    }

    private static boolean invalidAmount(CommandSender sender, String action) {
        sender.sendMessage(Component.text(
                action.equals("set")
                        ? "Amount must be a non-negative whole number."
                        : "Amount must be a positive whole number.",
                NamedTextColor.RED));
        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] arguments) {
        if (!sender.hasPermission(PERMISSION)) {
            return List.of();
        }
        if (arguments.length == 1) {
            return matching(ACTIONS, arguments[0]);
        }
        if (arguments.length == 2) {
            return matching(players.knownNames(), arguments[1]);
        }
        return List.of();
    }

    private static List<String> matching(Iterable<String> values, String query) {
        String prefix = query.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                matches.add(value);
            }
        }
        matches.sort(String.CASE_INSENSITIVE_ORDER);
        return matches;
    }
}
