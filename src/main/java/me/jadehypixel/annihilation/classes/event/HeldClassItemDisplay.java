package me.jadehypixel.annihilation.classes.event;

import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.PlayerClassService;
import me.jadehypixel.annihilation.classes.cooldown.CooldownFormatter;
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
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Keeps the selected ability and its cooldown visible while a class item is held. */
public final class HeldClassItemDisplay implements Listener {
    private static final CooldownFormatter COOLDOWN_FORMATTER = new CooldownFormatter();

    private final ClassRegistry registry;
    private final PlayerClassService players;
    private final ClassItemTagger tagger;
    private final CooldownService cooldowns;
    private final Set<UUID> displaying = new HashSet<>();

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

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        displaying.remove(event.getPlayer().getUniqueId());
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
            clear(player);
            return;
        }
        ClassItemId id = tagged.get();
        Optional<ClassItemDefinition> definition = definition(id);
        if (definition.isEmpty()) {
            clear(player);
            return;
        }
        Map<String, Duration> active = cooldowns.activeFor(
                id.classId(), CooldownScope.PLAYER, player.getUniqueId().toString());
        Optional<Component> status = status(definition.get(), active);
        if (status.isEmpty()) {
            clear(player);
            return;
        }
        displaying.add(player.getUniqueId());
        player.sendActionBar(status.get());
    }

    static Optional<Component> status(
            ClassItemDefinition definition,
            Map<String, Duration> activeCooldowns
    ) {
        Objects.requireNonNull(definition, "definition");
        Objects.requireNonNull(activeCooldowns, "activeCooldowns");
        if (!definition.policy().abilityStatusVisible()) {
            return Optional.empty();
        }
        Map.Entry<String, Duration> shown = activeCooldowns.entrySet().stream()
                .filter(entry -> entry.getKey().equals(definition.id().itemId()))
                .findFirst()
                .orElseGet(() -> activeCooldowns.entrySet().stream()
                        .min(Comparator.comparing(Map.Entry::getValue)).orElse(null));
        if (shown == null) {
            return Optional.of(Component.text(
                    definition.displayName() + " \u2022 Ready",
                    NamedTextColor.GREEN));
        }
        return Optional.of(Component.text(
                definition.displayName() + " \u2022 " + readable(shown.getKey()) + ": "
                        + COOLDOWN_FORMATTER.remainingText(shown.getValue()),
                NamedTextColor.RED));
    }

    private void clear(Player player) {
        if (displaying.remove(player.getUniqueId())) {
            player.sendActionBar(Component.empty());
        }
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
