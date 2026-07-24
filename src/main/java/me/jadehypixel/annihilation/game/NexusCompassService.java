package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.classes.item.ClassItemTagger;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Common class compass behavior. The provider determines which map nexuses currently exist.
 */
public final class NexusCompassService implements Listener {
    private static final String COMPASS_ITEM_ID = "nexus_compass";

    private final ClassItemTagger tagger;
    private final NexusTargetProvider targets;
    private final NexusTargetCycle cycle = new NexusTargetCycle();
    private final Map<UUID, TeamId> selectedTargets = new HashMap<>();

    public NexusCompassService(ClassItemTagger tagger, NexusTargetProvider targets) {
        this.tagger = Objects.requireNonNull(tagger, "tagger");
        this.targets = Objects.requireNonNull(targets, "targets");
    }

    public void prepare(Player player) {
        Player checked = Objects.requireNonNull(player, "player");
        List<NexusTarget> available = availableTargets(checked);
        if (available.isEmpty()) {
            return;
        }
        NexusTarget target = findSelected(checked, available);
        for (ItemStack item : checked.getInventory().getContents()) {
            if (isNexusCompass(item)) {
                applyTarget(item, target);
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.useItemInHand() == Event.Result.DENY
                || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || !isNexusCompass(event.getItem())) {
            return;
        }
        List<NexusTarget> available = availableTargets(event.getPlayer());
        if (available.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        NexusTarget target = nextTarget(event.getPlayer(), available);
        applyTarget(event.getItem(), target);
        event.getPlayer().sendActionBar(Component.text(
                "Compass: " + teamName(target.teamId()) + " Nexus ("
                        + distance(event.getPlayer().getLocation(), target.location()) + ")",
                NamedTextColor.AQUA));
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        selectedTargets.remove(event.getPlayer().getUniqueId());
    }

    private List<NexusTarget> availableTargets(Player player) {
        return List.copyOf(targets.targets(player));
    }

    private NexusTarget findSelected(Player player, List<NexusTarget> available) {
        List<TeamId> teams = available.stream().map(NexusTarget::teamId).toList();
        TeamId selected = cycle.currentOrFirst(teams, selectedTargets.get(player.getUniqueId()));
        NexusTarget target = available.stream()
                .filter(candidate -> candidate.teamId() == selected)
                .findFirst()
                .orElseThrow();
        selectedTargets.put(player.getUniqueId(), target.teamId());
        return target;
    }

    private NexusTarget nextTarget(Player player, List<NexusTarget> available) {
        List<TeamId> teams = available.stream().map(NexusTarget::teamId).toList();
        TeamId nextTeam = cycle.next(teams, selectedTargets.get(player.getUniqueId()));
        NexusTarget target = available.stream()
                .filter(candidate -> candidate.teamId() == nextTeam)
                .findFirst()
                .orElseThrow();
        selectedTargets.put(player.getUniqueId(), target.teamId());
        return target;
    }

    private boolean isNexusCompass(ItemStack item) {
        return tagger.identify(item)
                .map(id -> id.itemId().equals(COMPASS_ITEM_ID))
                .orElse(false);
    }

    private static void applyTarget(ItemStack item, NexusTarget target) {
        if (!(item.getItemMeta() instanceof CompassMeta meta)) {
            return;
        }
        meta.setLodestone(target.location());
        meta.setLodestoneTracked(false);
        meta.displayName(Component.text(teamName(target.teamId()) + " Nexus Compass", NamedTextColor.AQUA)
                .decoration(TextDecoration.ITALIC, false));
        item.setItemMeta(meta);
    }

    private static String teamName(TeamId teamId) {
        String lower = teamId.name().toLowerCase(Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private static String distance(Location from, Location to) {
        if (!Objects.equals(from.getWorld(), to.getWorld())) {
            return "another world";
        }
        return Math.round(Math.sqrt(from.distanceSquared(to))) + "m";
    }
}
