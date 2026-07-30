package me.jadehypixel.annihilation.classes.impl.defender;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;

/** Round-owned, non-expiring dropped Alert Items. */
final class DefenderAlertAbility implements Listener {
    private final ClassEnvironment environment;
    private final DefenderSettings settings;
    private final ClassItemId alertController;
    private final Map<UUID, AlertTrap> alerts = new HashMap<>();
    private final Map<UUID, UUID> alertByOwner = new HashMap<>();

    DefenderAlertAbility(
            ClassEnvironment environment,
            DefenderSettings settings,
            ClassItemId alertController
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.alertController = Objects.requireNonNull(alertController, "alertController");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAlertPlace(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || !environment.itemTagger().is(event.getItem(), alertController)) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!environment.activeClassGuard().isActive(player, OfficialClassIds.DEFENDER)) {
            return;
        }
        TeamId team = environment.teams().teamOf(player.getUniqueId()).orElse(null);
        if (team == null) {
            player.sendActionBar(Component.text(
                    "Join a team before placing an Alert Item.", NamedTextColor.RED));
            return;
        }
        CooldownKey cooldown = placementCooldown(
                player.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    player,
                    "Alert",
                    environment.cooldowns().remaining(cooldown));
            return;
        }
        removeOwnedBy(player.getUniqueId());
        place(player, team);
        environment.cooldowns().start(
                cooldown, settings.alertPlacementCooldown());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAlertPickup(EntityPickupItemEvent event) {
        AlertTrap trap = alerts.get(event.getItem().getUniqueId());
        if (trap == null) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!environment.teams().areEnemies(
                trap.ownerId(), player.getUniqueId())) {
            return;
        }
        Location alertLocation = event.getItem().getLocation().clone();
        removeTrap(trap);
        soundAllies(trap, alertLocation);
        showAlarmParticles(alertLocation);
        Player owner = environment.plugin().getServer()
                .getPlayer(trap.ownerId());
        if (owner != null && owner.isOnline()) {
            owner.sendActionBar(Component.text(
                    "Your Alert was triggered!",
                    NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAlertDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Item item && isAlert(item)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAlertDespawn(ItemDespawnEvent event) {
        if (isAlert(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAlertMerge(ItemMergeEvent event) {
        if (isAlert(event.getEntity()) || isAlert(event.getTarget())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onHopperPickup(InventoryPickupItemEvent event) {
        if (isAlert(event.getItem())) {
            event.setCancelled(true);
        }
    }

    void clearRound() {
        for (UUID entityId : alerts.keySet()) {
            Item item = findItem(entityId);
            if (item != null) {
                item.remove();
            }
        }
        alerts.clear();
        alertByOwner.clear();
    }

    int alertCount() {
        return alerts.size();
    }

    private void place(Player player, TeamId team) {
        ItemStack droppedStack = alertItem();
        Location location = player.getLocation().clone().add(0.0D, 0.1D, 0.0D);
        Item dropped = player.getWorld().dropItem(location, droppedStack);
        dropped.setVelocity(new Vector());
        dropped.setPickupDelay(0);
        try {
            // Paper can avoid scheduling the despawn entirely. The event guard below is
            // still authoritative on servers or test harnesses that cannot apply this hint.
            dropped.setUnlimitedLifetime(true);
        } catch (RuntimeException unsupportedLifetimeHint) {
            environment.plugin().getLogger().log(
                    Level.FINE, "Could not mark Defender alert as unlimited lifetime",
                    unsupportedLifetimeHint);
        }
        alerts.put(dropped.getUniqueId(), new AlertTrap(
                player.getUniqueId(), team, dropped.getUniqueId()));
        alertByOwner.put(
                player.getUniqueId(), dropped.getUniqueId());
        player.sendActionBar(Component.text("Alert Item placed.", NamedTextColor.AQUA));
    }

    void removeOwnedBy(UUID ownerId) {
        UUID entityId = alertByOwner.get(ownerId);
        AlertTrap trap = entityId == null
                ? null : alerts.get(entityId);
        if (trap != null) {
            removeTrap(trap);
        }
    }

    private void removeTrap(AlertTrap trap) {
        if (!alerts.remove(trap.entityId(), trap)) {
            return;
        }
        alertByOwner.remove(trap.ownerId(), trap.entityId());
        Item item = findItem(trap.entityId());
        if (item != null) {
            item.remove();
        }
    }

    private static CooldownKey placementCooldown(UUID ownerId) {
        return new CooldownKey(
                OfficialClassIds.DEFENDER,
                "alert_placement",
                CooldownScope.PLAYER,
                ownerId.toString());
    }

    private void soundAllies(AlertTrap trap, Location alertLocation) {
        double maximumDistanceSquared = settings.alertSoundRadius()
                * settings.alertSoundRadius();
        for (Player teammate : environment.plugin().getServer().getOnlinePlayers()) {
            if (environment.teams().teamOf(teammate.getUniqueId())
                    .filter(trap.ownerTeam()::equals)
                    .isEmpty()
                    || !teammate.getWorld().equals(alertLocation.getWorld())
                    || teammate.getLocation().distanceSquared(alertLocation)
                    > maximumDistanceSquared) {
                continue;
            }
            teammate.playSound(
                    alertLocation,
                    Sound.BLOCK_NOTE_BLOCK_PLING,
                    SoundCategory.PLAYERS,
                    1.0F,
                    1.5F);
        }
    }

    private void showAlarmParticles(Location location) {
        if (location.getWorld() == null) {
            return;
        }
        try {
            location.getWorld().spawnParticle(
                    Particle.NOTE,
                    location.clone().add(0.0D, 0.35D, 0.0D),
                    settings.alertParticleCount(),
                    0.35D,
                    0.25D,
                    0.35D,
                    0.0D);
        } catch (RuntimeException unsupportedMockOperation) {
            environment.plugin().getLogger().log(
                    Level.FINE, "Could not render Defender alert particles",
                    unsupportedMockOperation);
        }
    }

    private boolean isAlert(Item item) {
        return alerts.containsKey(item.getUniqueId());
    }

    private Item findItem(UUID entityId) {
        for (org.bukkit.World world : environment.plugin().getServer().getWorlds()) {
            org.bukkit.entity.Entity entity = world.getEntity(entityId);
            if (entity instanceof Item item) {
                return item;
            }
        }
        return null;
    }

    private static ItemStack alertItem() {
        ItemStack item = new ItemStack(Material.PRISMARINE_SHARD);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Alert Item", NamedTextColor.AQUA)
                .decoration(TextDecoration.ITALIC, false));
        item.setItemMeta(meta);
        return item;
    }

    private record AlertTrap(UUID ownerId, TeamId ownerTeam, UUID entityId) {
        private AlertTrap {
            Objects.requireNonNull(ownerId, "ownerId");
            Objects.requireNonNull(ownerTeam, "ownerTeam");
            Objects.requireNonNull(entityId, "entityId");
        }
    }
}
