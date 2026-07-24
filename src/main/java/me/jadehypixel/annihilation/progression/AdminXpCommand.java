package me.jadehypixel.annihilation.progression;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Permission-gated local XP administration for the standalone kit shop. */
public final class AdminXpCommand implements CommandExecutor {
    public static final String PERMISSION = "annihilation.admin.givexp";
    private static final String USAGE = "Use /givexp <player> <amount>.";

    private final RecipientResolver recipients;
    private final XpBalanceStore balances;

    public AdminXpCommand(RecipientResolver recipients, XpBalanceStore balances) {
        this.recipients = Objects.requireNonNull(recipients, "recipients");
        this.balances = Objects.requireNonNull(balances, "balances");
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] arguments
    ) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(Component.text(
                    "You do not have permission to use this command.", NamedTextColor.RED));
            return true;
        }
        if (arguments.length != 2) {
            sender.sendMessage(Component.text(USAGE, NamedTextColor.YELLOW));
            return true;
        }

        int amount;
        try {
            amount = Integer.parseInt(arguments[1]);
        } catch (NumberFormatException invalidAmount) {
            sender.sendMessage(Component.text(
                    "XP amount must be a positive whole number.", NamedTextColor.RED));
            return true;
        }
        if (amount <= 0) {
            sender.sendMessage(Component.text(
                    "XP amount must be a positive whole number.", NamedTextColor.RED));
            return true;
        }

        Optional<Recipient> found = recipients.find(arguments[0]);
        if (found.isEmpty()) {
            sender.sendMessage(Component.text(
                    "Player not found. They must be online or have joined this server before.",
                    NamedTextColor.RED));
            return true;
        }

        Recipient recipient = found.orElseThrow();
        int balance;
        try {
            balance = balances.add(recipient.playerId(), amount);
        } catch (ArithmeticException overflow) {
            sender.sendMessage(Component.text(
                    "That grant would exceed the maximum XP balance.", NamedTextColor.RED));
            return true;
        }

        recipient.onlinePlayer().ifPresent(player -> {
            player.sendActionBar(Component.text("+" + amount + " XP: Admin grant", NamedTextColor.GREEN));
            player.sendMessage(Component.text(
                    "+" + amount + " XP (Admin grant). Balance: " + balance,
                    NamedTextColor.GREEN));
        });
        sender.sendMessage(Component.text(
                "Granted " + amount + " XP to " + recipient.name()
                        + ". Balance: " + balance,
                NamedTextColor.GREEN));
        return true;
    }

    @FunctionalInterface
    public interface RecipientResolver {
        Optional<Recipient> find(String query);
    }

    @FunctionalInterface
    public interface XpBalanceStore {
        int add(UUID playerId, int amount) throws ArithmeticException;
    }

    public record Recipient(UUID playerId, String name, Optional<Player> onlinePlayer) {
        public Recipient {
            Objects.requireNonNull(playerId, "playerId");
            String checkedName = Objects.requireNonNull(name, "name").trim();
            if (checkedName.isEmpty()) {
                throw new IllegalArgumentException("Recipient name cannot be blank");
            }
            name = checkedName;
            Objects.requireNonNull(onlinePlayer, "onlinePlayer");
        }

        public static Recipient online(Player player) {
            Player checked = Objects.requireNonNull(player, "player");
            return new Recipient(
                    checked.getUniqueId(), checked.getName(), Optional.of(checked));
        }

        public static Recipient offline(UUID playerId, String name) {
            return new Recipient(playerId, name, Optional.empty());
        }
    }
}
