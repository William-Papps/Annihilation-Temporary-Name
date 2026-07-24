package me.jadehypixel.annihilation.progression;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.UUID;
import java.util.function.ToIntFunction;

/** Read-only command for the existing spendable kit-purchase XP ledger. */
public final class KitXpCommand implements CommandExecutor {
    private final ToIntFunction<UUID> kitXp;

    public KitXpCommand(ToIntFunction<UUID> kitXp) {
        this.kitXp = Objects.requireNonNull(kitXp, "kitXp");
    }

    @Override
    public boolean onCommand(
            CommandSender sender, Command command, String label, String[] arguments) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("This command can only be used by a player."));
            return true;
        }
        player.sendMessage(Component.text(
                "XP: " + kitXp.applyAsInt(player.getUniqueId()), NamedTextColor.GREEN));
        return true;
    }
}
