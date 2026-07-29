package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.instance.GameInstance;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Protected controls issued only to one Hosted game's staging route. */
public final class HostedLobbyItems {
    public static final int CONTROL_SLOT = 4;
    public static final int LEAVE_SLOT = 8;

    private final NamespacedKey protectedItemKey;
    private final NamespacedKey actionKey;
    private final BiConsumer<Player, GameInstance> controls;
    private final Consumer<Player> leave;

    public HostedLobbyItems(
            NamespacedKey protectedItemKey,
            NamespacedKey actionKey,
            BiConsumer<Player, GameInstance> controls,
            Consumer<Player> leave
    ) {
        this.protectedItemKey = Objects.requireNonNull(
                protectedItemKey, "protectedItemKey");
        this.actionKey = Objects.requireNonNull(actionKey, "actionKey");
        this.controls = Objects.requireNonNull(controls, "controls");
        this.leave = Objects.requireNonNull(leave, "leave");
    }

    public void give(Player player, GameInstance game) {
        Player checkedPlayer = Objects.requireNonNull(player, "player");
        GameInstance checkedGame = Objects.requireNonNull(game, "game");
        if (checkedGame.hostId()
                .filter(checkedPlayer.getUniqueId()::equals).isPresent()) {
            checkedPlayer.getInventory().setItem(
                    CONTROL_SLOT,
                    item(
                            Material.BLAZE_ROD,
                            "Hosted Game Controls",
                            NamedTextColor.GOLD,
                            "Manage only this Hosted lobby",
                            Action.CONTROLS));
        }
        checkedPlayer.getInventory().setItem(
                LEAVE_SLOT,
                item(
                        Material.MAGMA_CREAM,
                        "Leave Hosted Game",
                        NamedTextColor.RED,
                        "Return to the main lobby",
                        Action.LEAVE));
    }

    public boolean activate(
            Player player,
            GameInstance game,
            ItemStack item
    ) {
        Optional<Action> action = identify(item);
        if (action.isEmpty()) {
            return false;
        }
        switch (action.orElseThrow()) {
            case CONTROLS -> controls.accept(player, game);
            case LEAVE -> leave.accept(player);
        }
        return true;
    }

    public Optional<Action> identify(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return Optional.empty();
        }
        ItemMeta meta = item.getItemMeta();
        Byte protectedValue = meta.getPersistentDataContainer().get(
                protectedItemKey, PersistentDataType.BYTE);
        String actionValue = meta.getPersistentDataContainer().get(
                actionKey, PersistentDataType.STRING);
        if (protectedValue == null
                || protectedValue != (byte) 1
                || actionValue == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(Action.valueOf(actionValue));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private ItemStack item(
            Material material,
            String name,
            NamedTextColor color,
            String lore,
            Action action
    ) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, color)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(Component.text(lore, NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false)));
        meta.getPersistentDataContainer().set(
                protectedItemKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(
                actionKey, PersistentDataType.STRING, action.name());
        item.setItemMeta(meta);
        return item;
    }

    public enum Action {
        CONTROLS,
        LEAVE
    }
}
