package me.jadehypixel.annihilation.classes.impl.engineer;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/** Keeps one tagged Evertool while changing only its material to the needed stone tool. */
final class EngineerEvertoolAbility implements Listener {
    private final ClassEnvironment environment;
    private final ClassItemId evertoolId;

    EngineerEvertoolAbility(ClassEnvironment environment, ClassItemId evertoolId) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.evertoolId = Objects.requireNonNull(evertoolId, "evertoolId");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockDamage(BlockDamageEvent event) {
        if (!environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.ENGINEER)
                || !environment.itemTagger().is(event.getItemInHand(), evertoolId)) {
            return;
        }
        ItemStack held = event.getPlayer().getInventory().getItemInMainHand();
        if (!environment.itemTagger().is(held, evertoolId)) {
            return;
        }
        Material required = EngineerRules.evertoolFor(event.getBlock().getType());
        if (held.getType() == required) {
            return;
        }
        event.getPlayer().getInventory().setItemInMainHand(held.withType(required));
        event.getPlayer().sendActionBar(Component.text(
                required == Material.BLAZE_ROD
                        ? "Evertool found no stone-tool form."
                        : "Evertool: " + readable(required),
                NamedTextColor.GOLD));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        if (environment.itemTagger().is(event.getItem(), evertoolId)) {
            event.setCancelled(true);
        }
    }

    private static String readable(Material material) {
        String text = material.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
