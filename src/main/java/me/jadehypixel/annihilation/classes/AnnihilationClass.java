package me.jadehypixel.annihilation.classes;

import me.jadehypixel.annihilation.classes.item.ClassLoadout;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Root contract for a class implementation. Event behavior is supplied by focused listener and
 * ability components registered beside the implementation.
 */
public interface AnnihilationClass {
    ClassMetadata metadata();

    default ClassLoadout loadout() {
        return ClassLoadout.empty(metadata().id());
    }

    default boolean frameworkManaged() {
        return true;
    }

    default Map<String, String> legacyItemIdAliases() {
        return Map.of();
    }

    default boolean ownsCooldown(
            ClassItemId itemId,
            String cooldownId,
            UUID playerId
    ) {
        return itemId.itemId().equals(cooldownId);
    }

    default Collection<? extends Listener> listeners(ClassEnvironment environment) {
        return List.of();
    }

    default void onEquip(ClassPlayerContext player) {
    }

    default void onUnequip(ClassPlayerContext player, UnequipReason reason) {
    }

    /** Called when a different class is selected even though activation waits for respawn. */
    default void onSelectionChangedAway(ClassPlayerContext player) {
    }

    default void onRoundEnd() {
    }
}
