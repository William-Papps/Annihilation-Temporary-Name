package me.jadehypixel.annihilation.classes.event;

import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemTagger;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Enforces source-backed policies for framework-tagged items only.
 */
public final class ClassItemPolicyListener implements Listener {
    private final ClassRegistry registry;
    private final ClassItemTagger tagger;

    public ClassItemPolicyListener(ClassRegistry registry, ClassItemTagger tagger) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.tagger = Objects.requireNonNull(tagger, "tagger");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        if (isSoulbound(event.getItemDrop().getItemStack())) {
            event.getItemDrop().remove();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        event.getDrops().removeIf(this::isSoulbound);
    }

    private boolean isSoulbound(ItemStack item) {
        ClassItemId id = tagger.identify(item).orElse(null);
        return id != null && registry.find(id.classId())
                .flatMap(annihilationClass -> annihilationClass.loadout().find(id))
                .map(entry -> entry.item().policy().soulbound())
                .orElse(false);
    }
}
