package me.jadehypixel.annihilation.game;

import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Objects;

/**
 * Defensive player-state boundary used after class runtime cleanup.
 *
 * <p>Class-owned resources remain responsible for their own entities, tasks,
 * and blocks. This service removes the transient player state that otherwise
 * survives a teleport, disconnect, or instance transition.</p>
 */
public final class PlayerMatchCleanupService {
    private final String pluginNamespace;

    public PlayerMatchCleanupService(Plugin plugin) {
        Plugin checkedPlugin = Objects.requireNonNull(plugin, "plugin");
        pluginNamespace = new NamespacedKey(
                checkedPlugin, "cleanup_namespace").getNamespace();
    }

    public void clear(Player player) {
        clear(player, true);
    }

    /**
     * Clears defensive transient state after the class runtime has released
     * its owned resources.
     *
     * @param clearPotionEffects whether this is a hard match boundary. Class
     *                           changes preserve ordinary brewed effects
     *                           because Bukkit exposes no effect owner.
     */
    public void clear(Player player, boolean clearPotionEffects) {
        Player checked = Objects.requireNonNull(player, "player");
        if (clearPotionEffects) {
            checked.getActivePotionEffects().forEach(effect ->
                    checked.removePotionEffect(effect.getType()));
        }
        for (Attribute attribute : Registry.ATTRIBUTE) {
            AttributeInstance instance = checked.getAttribute(attribute);
            if (instance == null) {
                continue;
            }
            List.copyOf(instance.getModifiers()).stream()
                    .filter(this::ownedModifier)
                    .forEach(instance::removeModifier);
        }
        checked.setFlying(false);
        checked.setAllowFlight(false);
        checked.setFlySpeed(0.1F);
        checked.setWalkSpeed(0.2F);
        checked.setGliding(false);
        checked.setVelocity(new Vector());
        checked.setFallDistance(0.0F);
        checked.setFireTicks(0);
        checked.setFreezeTicks(0);
        checked.sendActionBar(Component.empty());
    }

    private boolean ownedModifier(AttributeModifier modifier) {
        return modifier.getKey().getNamespace().equals(pluginNamespace);
    }
}
