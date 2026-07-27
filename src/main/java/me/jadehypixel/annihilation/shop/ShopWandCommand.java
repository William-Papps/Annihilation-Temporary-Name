package me.jadehypixel.annihilation.shop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class ShopWandCommand implements TabExecutor {
    public static final String PERMISSION = "annihilation.admin.shopwand";

    private final ShopPersistence persistence;

    public ShopWandCommand(ShopPersistence persistence) {
        this.persistence = Objects.requireNonNull(persistence, "persistence");
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(Component.text(
                    "You do not have permission to use shop wands.", NamedTextColor.RED));
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text(
                    "Only a player can receive a shop wand.", NamedTextColor.RED));
            return true;
        }
        ShopType type = args.length == 1 ? ShopType.parse(args[0]).orElse(null) : null;
        if (type == null) {
            sender.sendMessage(Component.text(
                    "Usage: /" + label + " <weapons|brewing>", NamedTextColor.RED));
            return true;
        }
        if (!player.getInventory().addItem(persistence.createWand(type)).isEmpty()) {
            player.sendActionBar(Component.text(
                    "Make room in your inventory for the shop wand.", NamedTextColor.RED));
            return true;
        }
        player.sendActionBar(Component.text(
                "Received the " + type.displayName() + " Shop Wand.", NamedTextColor.GREEN));
        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (!sender.hasPermission(PERMISSION) || args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : List.of("weapons", "brewing")) {
            if (option.startsWith(prefix)) {
                matches.add(option);
            }
        }
        return matches;
    }
}
