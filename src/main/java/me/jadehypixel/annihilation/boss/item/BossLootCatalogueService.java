package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.boss.BossType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Read-only official Legendary catalogue and factory-backed admin giver. */
public final class BossLootCatalogueService implements TabExecutor, Listener {
    public static final String GIVE_PERMISSION = "annihilation.admin.bossloot";
    public static final int SIZE = 45;
    private final SpecialItemRegistry registry;
    private final SpecialItemFactory factory;

    public BossLootCatalogueService(
            SpecialItemRegistry registry,
            SpecialItemFactory factory
    ) {
        this.registry = registry;
        this.factory = factory;
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("give")) {
            return give(sender, args);
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text(
                    "Only players can open the catalogue.", NamedTextColor.RED));
            return true;
        }
        Optional<BossType> filter = Optional.empty();
        if (args.length == 1) {
            filter = BossType.parse(args[0]);
            if (filter.isEmpty()) {
                player.sendMessage(Component.text(
                        "Use /bossloot [the_wither|celariel|firwen].",
                        NamedTextColor.RED));
                return true;
            }
        } else if (args.length > 1) {
            return false;
        }
        open(player, filter);
        return true;
    }

    public void open(Player player, Optional<BossType> filter) {
        Inventory inventory = Bukkit.createInventory(
                new BossLootGuiHolder(filter), SIZE,
                Component.text("Boss Legendary Drops", NamedTextColor.GOLD));
        ItemStack filler = BossShopService.filler();
        for (int slot = 0; slot < SIZE; slot++) {
            inventory.setItem(slot, filler.clone());
        }
        List<SpecialItemId> allowed = filter.map(registry::pool).orElse(null);
        registry.catalogue().stream()
                .filter(definition -> allowed == null || allowed.contains(definition.id()))
                .forEach(definition -> inventory.setItem(
                        definition.catalogueSlot().orElseThrow(),
                        factory.catalogueIcon(definition.id())));
        player.openInventory(inventory);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof BossLootGuiHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof BossLootGuiHolder) {
            event.setCancelled(true);
        }
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (args.length == 1) {
            List<String> values = new ArrayList<>(
                    List.of("the_wither", "celariel", "firwen"));
            if (sender.hasPermission(GIVE_PERMISSION)) {
                values.add("give");
            }
            return matching(values, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")
                && sender.hasPermission(GIVE_PERMISSION)) {
            return null;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")
                && sender.hasPermission(GIVE_PERMISSION)) {
            return matching(registry.catalogue().stream()
                    .map(definition -> definition.id().id()).toList(), args[2]);
        }
        return List.of();
    }

    private boolean give(CommandSender sender, String[] args) {
        if (!sender.hasPermission(GIVE_PERMISSION)) {
            sender.sendMessage(Component.text("You do not have permission.",
                    NamedTextColor.RED));
            return true;
        }
        if (args.length != 3) {
            sender.sendMessage(Component.text(
                    "Use /bossloot give <player> <legendary-item-id>.",
                    NamedTextColor.RED));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        Optional<SpecialItemDefinition> definition = registry.find(args[2])
                .filter(value -> value.category() == SpecialItemCategory.LEGENDARY);
        if (target == null || definition.isEmpty()) {
            sender.sendMessage(Component.text(
                    "Player or Legendary item ID was not found.", NamedTextColor.RED));
            return true;
        }
        ItemStack reward = factory.create(definition.orElseThrow().id());
        if (!target.getInventory().addItem(reward).isEmpty()) {
            sender.sendMessage(Component.text(
                    "The target needs enough inventory space for the complete item.",
                    NamedTextColor.RED));
            return true;
        }
        sender.sendMessage(Component.text(
                "Gave " + definition.orElseThrow().displayName()
                        + " to " + target.getName() + ".",
                NamedTextColor.GREEN));
        return true;
    }

    private static List<String> matching(List<String> values, String input) {
        String prefix = input.toLowerCase(Locale.ROOT);
        return values.stream().filter(value -> value.startsWith(prefix)).toList();
    }
}
