package me.jadehypixel.annihilation.classes.command;

import org.bukkit.entity.Player;

import java.util.Set;

/**
 * Optional class-owned command surface. The game command executor delegates here before its
 * ordinary command handlers, keeping class-specific command behavior beside the class.
 */
public interface ClassCommandContributor {
    Set<String> classCommands();

    /**
     * @return {@code true} when the command was consumed; {@code false} lets the game handle it.
     */
    boolean handleClassCommand(Player player, String commandName, String[] arguments);
}
