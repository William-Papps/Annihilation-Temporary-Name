package me.jadehypixel.annihilation.classes.event;

import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.PlayerClassService;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.cooldown.CooldownService;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemTagger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Keeps the selected ability and its cooldown visible while a class item is held. */
public final class HeldClassItemDisplay implements Listener {
    private final ClassRegistry registry;
    private final PlayerClassService players;
    private final ClassItemTagger tagger;
    private final CooldownService cooldowns;

    public HeldClassItemDisplay(
            Plugin plugin,
            ClassRegistry registry,
            PlayerClassService players,
            ClassItemTagger tagger,
            CooldownService cooldowns
    ) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.players = Objects.requireNonNull(players, "players");
        this.tagger = Objects.requireNonNull(tagger, "tagger");
        this.cooldowns = Objects.requireNonNull(cooldowns, "cooldowns");
        Bukkit.getScheduler().runTaskTimer(
                Objects.requireNonNull(plugin, "plugin"), this::refreshOnlinePlayers, 1L, 5L);
    }

    @EventHandler
    public void onHeldItemChange(PlayerItemHeldEvent event) {
        ItemStack selected = event.getPlayer().getInventory().getItem(event.getNewSlot());
        show(event.getPlayer(), selected);
    }

    private void refreshOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            show(player, player.getInventory().getItemInMainHand());
        }
    }

    private void show(Player player, ItemStack item) {
        Optional<ClassItemId> tagged = tagger.identify(item);
        if (tagged.isEmpty() || players.active(player.getUniqueId())
                .filter(tagged.get().classId()::equals).isEmpty()) {
            return;
        }
        ClassItemId id = tagged.get();
        String displayName = definition(id).map(ClassItemDefinition::displayName)
                .orElseGet(() -> readable(id.itemId()));
        Map<String, Duration> active = cooldowns.activeFor(
                id.classId(), CooldownScope.PLAYER, player.getUniqueId().toString());
        Map.Entry<String, Duration> shown = active.entrySet().stream()
                .filter(entry -> entry.getKey().equals(id.itemId()))
                .findFirst()
                .orElseGet(() -> active.entrySet().stream()
                        .min(Comparator.comparing(Map.Entry::getValue)).orElse(null));
        if (shown == null) {
            player.sendActionBar(Component.text(displayName + " • Ready", NamedTextColor.GREEN));
            return;
        }
        double seconds = Math.ceil(shown.getValue().toMillis() / 100.0D) / 10.0D;
        player.sendActionBar(Component.text(
                displayName + " • " + readable(shown.getKey()) + ": " + seconds + "s",
                NamedTextColor.RED));
    }

    private Optional<ClassItemDefinition> definition(ClassItemId id) {
        AnnihilationClass annihilationClass = registry.require(id.classId());
        return annihilationClass.loadout().find(id).map(entry -> entry.item());
    }

    private static String readable(String value) {
        String[] words = value.split("_");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (!result.isEmpty()) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }
}
