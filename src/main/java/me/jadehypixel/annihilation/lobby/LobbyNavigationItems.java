package me.jadehypixel.annihilation.lobby;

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
import java.util.function.Consumer;

/** Creates and routes the two protected main-lobby navigation items. */
public final class LobbyNavigationItems {
    public static final int GAME_SELECTOR_SLOT = 4;
    public static final int CUSTOM_GAME_SLOT = 6;

    private final NamespacedKey protectedItemKey;
    private final NamespacedKey actionKey;
    private final Consumer<Player> gameBrowser;
    private final Consumer<Player> customGameCreator;

    public LobbyNavigationItems(
            NamespacedKey protectedItemKey,
            NamespacedKey actionKey,
            Consumer<Player> gameBrowser,
            Consumer<Player> customGameCreator
    ) {
        this.protectedItemKey = Objects.requireNonNull(
                protectedItemKey, "protectedItemKey");
        this.actionKey = Objects.requireNonNull(actionKey, "actionKey");
        this.gameBrowser = Objects.requireNonNull(gameBrowser, "gameBrowser");
        this.customGameCreator = Objects.requireNonNull(
                customGameCreator, "customGameCreator");
    }

    public void give(Player player) {
        Player checked = Objects.requireNonNull(player, "player");
        checked.getInventory().setItem(
                GAME_SELECTOR_SLOT,
                item(
                        Material.NETHER_STAR,
                        Component.text("Game Selector", NamedTextColor.GOLD),
                        Component.text(
                                "Browse available Annihilation games",
                                NamedTextColor.GRAY),
                        Action.GAME_SELECTOR));
        checked.getInventory().setItem(
                CUSTOM_GAME_SLOT,
                item(
                        Material.BLAZE_ROD,
                        Component.text("Create Custom Game", NamedTextColor.YELLOW),
                        Component.text(
                                "Create a player-hosted game",
                                NamedTextColor.GRAY),
                        Action.CUSTOM_GAME));
    }

    public boolean activate(Player player, ItemStack item) {
        Optional<Action> action = identify(item);
        if (action.isEmpty()) {
            return false;
        }
        switch (action.get()) {
            case GAME_SELECTOR -> gameBrowser.accept(player);
            case CUSTOM_GAME -> customGameCreator.accept(player);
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
        if (protectedValue == null || protectedValue != (byte) 1
                || actionValue == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(Action.valueOf(actionValue));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    private ItemStack item(
            Material material,
            Component name,
            Component lore,
            Action action
    ) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(name.decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(lore.decoration(TextDecoration.ITALIC, false)));
        meta.getPersistentDataContainer().set(
                protectedItemKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(
                actionKey, PersistentDataType.STRING, action.name());
        item.setItemMeta(meta);
        return item;
    }

    public enum Action {
        GAME_SELECTOR,
        CUSTOM_GAME
    }
}
