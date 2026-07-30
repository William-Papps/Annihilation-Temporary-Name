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
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Keeps the selected ability and its cooldown visible while a class item is held. */
public final class HeldClassItemDisplay implements Listener {
    private static final CooldownFormatter COOLDOWN_FORMATTER = new CooldownFormatter();

    private final ClassRegistry registry;
    private final PlayerClassService players;
    private final ClassItemTagger tagger;
    private final CooldownService cooldowns;
    private final Set<UUID> displaying = new HashSet<>();
    private Predicate<Player> eligibility = ignored -> true;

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
                Objects.requireNonNull(plugin, "plugin"),
                this::refreshOnlinePlayers, 1L, 1L);
    }

    public void configureEligibility(Predicate<Player> eligibility) {
        this.eligibility = Objects.requireNonNull(
                eligibility, "eligibility");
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

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        clear(event.getPlayer());
    }

    @EventHandler
    public void onWorldChanged(PlayerChangedWorldEvent event) {
        show(event.getPlayer(),
                event.getPlayer().getInventory().getItemInMainHand());
    }

    private void refreshOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            show(player, player.getInventory().getItemInMainHand());
        }
    }

    private void show(Player player, ItemStack item) {
        if (!eligibility.test(player)) {
            clear(player);
            return;
        }
        Optional<ClassItemId> tagged = tagger.identify(item);
        if (tagged.isEmpty() || players.active(player.getUniqueId())
                .filter(tagged.get().classId()::equals).isEmpty()) {
            clear(player);
            return;
        }
        ClassItemId id = tagged.get();
        AnnihilationClass annihilationClass = registry.require(id.classId());
        Optional<ClassItemDefinition> definition = annihilationClass
                .loadout().find(id).map(entry -> entry.item());
        if (definition.isEmpty()) {
            clear(player);
            return;
        }
        Map<String, Duration> active = cooldowns.activeFor(
                id.classId(), CooldownScope.PLAYER, player.getUniqueId().toString());
        Optional<Component> status = status(
                definition.get(),
                active,
                cooldownId -> annihilationClass.ownsCooldown(
                        id, cooldownId, player.getUniqueId()));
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
        return status(
                definition,
                activeCooldowns,
                cooldownId -> cooldownId.equals(
                        definition.id().itemId()));
    }

    private static Optional<Component> status(
            ClassItemDefinition definition,
            Map<String, Duration> activeCooldowns,
            java.util.function.Predicate<String> ownsCooldown
    ) {
        Objects.requireNonNull(definition, "definition");
        Objects.requireNonNull(activeCooldowns, "activeCooldowns");
        if (!definition.policy().abilityStatusVisible()) {
            return Optional.empty();
        }
        Map.Entry<String, Duration> shown = activeCooldowns.entrySet().stream()
                .filter(entry -> ownsCooldown.test(entry.getKey()))
                .max(Map.Entry.comparingByValue())
                .orElse(null);
        if (shown == null) {
            return Optional.of(Component.text(
                    "Ready",
                    NamedTextColor.GREEN));
        }
        return Optional.of(Component.text(
                COOLDOWN_FORMATTER.heldItemRemainingText(shown.getValue()),
                NamedTextColor.YELLOW));
    }

    private void clear(Player player) {
        if (displaying.remove(player.getUniqueId())) {
            player.sendActionBar(Component.empty());
        }
    }
}
