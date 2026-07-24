package me.jadehypixel.annihilation.classes.impl.sniper;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Item-carried Compound Bow state and the current straight-shot behavior. */
final class SniperBowAbility implements Listener {
    private final ClassEnvironment environment;
    private final SniperSettings settings;
    private final ClassItemId starterBowId;
    private final NamespacedKey compoundBowKey;
    private final NamespacedKey bowModeKey;
    private final NamespacedKey bossLootKey;
    private final Map<UUID, TrackedProjectile> projectiles = new HashMap<>();
    private final Set<UUID> pendingNativeDurability = new HashSet<>();
    private ScheduledTask projectileMonitor;

    SniperBowAbility(
            ClassEnvironment environment,
            SniperSettings settings,
            ClassItemId starterBowId
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.starterBowId = Objects.requireNonNull(starterBowId, "starterBowId");
        compoundBowKey = new NamespacedKey(environment.plugin(), "sniper_compound_bow");
        bowModeKey = new NamespacedKey(environment.plugin(), "sniper_bow_mode");
        bossLootKey = new NamespacedKey(environment.plugin(), "boss_loot_item");
    }

    void onUnequip(UUID playerId) {
        pendingNativeDurability.remove(playerId);
    }

    void onRoundEnd() {
        pendingNativeDurability.clear();
        for (TrackedProjectile tracked : new ArrayList<>(projectiles.values())) {
            if (tracked.projectile().isValid()) {
                tracked.projectile().remove();
            }
        }
        projectiles.clear();
        stopProjectileMonitor();
    }

    SniperBowMode mode(ItemStack bow) {
        if (bow == null || bow.getType() != Material.BOW || !bow.hasItemMeta()) {
            return null;
        }
        PersistentDataContainer data = bow.getItemMeta().getPersistentDataContainer();
        String stored = data.get(bowModeKey, PersistentDataType.STRING);
        if (stored != null) {
            try {
                return SniperBowMode.valueOf(stored);
            } catch (IllegalArgumentException ignored) {
                return SniperBowMode.NORMAL;
            }
        }
        if (data.has(compoundBowKey, PersistentDataType.BYTE)
                || environment.itemTagger().is(bow, starterBowId)) {
            return SniperBowMode.NORMAL;
        }
        return null;
    }

    int trackedProjectileCount() {
        return projectiles.size();
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.LEFT_CLICK_AIR
                && event.getAction() != Action.LEFT_CLICK_BLOCK)
                || event.getItem() == null
                || event.getItem().getType() != Material.BOW
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.SNIPER)) {
            return;
        }

        ItemStack bow = event.getItem();
        if (isBossBow(bow)) {
            event.getPlayer().sendActionBar(Component.text(
                    "Boss bows cannot become Compound Bows", NamedTextColor.RED));
            return;
        }

        SniperBowMode current = mode(bow);
        SniperBowMode next = current == null ? SniperBowMode.SNIPER : current.toggled();
        writeMode(bow, next);
        NamedTextColor color = next == SniperBowMode.SNIPER
                ? NamedTextColor.AQUA : NamedTextColor.GRAY;
        event.getPlayer().sendActionBar(Component.text(
                next == SniperBowMode.SNIPER
                        ? "Sniper mode selected" : "Normal bow mode selected",
                color));
        event.getPlayer().playSound(
                event.getPlayer().getLocation(), Sound.UI_BUTTON_CLICK, 0.7F, 1.4F);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || event.getBow() == null
                || event.getBow().getType() != Material.BOW
                || !environment.activeClassGuard().isActive(player, OfficialClassIds.SNIPER)
                || mode(event.getBow()) != SniperBowMode.SNIPER) {
            return;
        }

        if (!SniperRules.isFullyDrawn(event.getForce(), settings.fullDrawForce())) {
            event.setCancelled(true);
            player.sendActionBar(Component.text(
                    "Sniper shots require a full draw", NamedTextColor.RED));
            return;
        }
        if (!(event.getProjectile() instanceof AbstractArrow arrow)) {
            event.setCancelled(true);
            return;
        }

        Vector velocity = arrow.getVelocity();
        arrow.setVelocity(velocity.multiply(settings.velocityMultiplier()));
        arrow.setGravity(false);
        arrow.setDamage(SniperRules.adjustedBaseDamage(arrow.getDamage(), settings));
        track(arrow);

        int durabilityCost = SniperRules.durabilityCost(
                event.getBow().containsEnchantment(Enchantment.INFINITY),
                event.getBow().getEnchantmentLevel(Enchantment.UNBREAKING),
                settings);
        applyExactDurability(player, event.getBow(), durabilityCost);
        suppressNativeDurability(player.getUniqueId());
        applyRecoilNextTick(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        if (event.getItem().getType() == Material.BOW
                && pendingNativeDurability.remove(playerId)
                && mode(event.getItem()) == SniperBowMode.SNIPER) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (projectiles.remove(event.getEntity().getUniqueId()) != null
                && projectiles.isEmpty()) {
            stopProjectileMonitor();
        }
    }

    private void writeMode(ItemStack bow, SniperBowMode mode) {
        ItemMeta meta = bow.getItemMeta();
        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.set(compoundBowKey, PersistentDataType.BYTE, (byte) 1);
        data.set(bowModeKey, PersistentDataType.STRING, mode.name());
        meta.displayName(Component.text("Compound Bow", NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false));
        bow.setItemMeta(meta);
    }

    private boolean isBossBow(ItemStack bow) {
        return bow.hasItemMeta() && bow.getItemMeta().getPersistentDataContainer()
                .has(bossLootKey, PersistentDataType.STRING);
    }

    private void applyExactDurability(Player player, ItemStack bow, int cost) {
        if (!(bow.getItemMeta() instanceof Damageable damageable)) {
            return;
        }
        int nextDamage = damageable.getDamage() + cost;
        if (nextDamage >= bow.getType().getMaxDurability()) {
            bow.setAmount(0);
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.8F, 1.0F);
            return;
        }
        damageable.setDamage(nextDamage);
        bow.setItemMeta(damageable);
    }

    private void suppressNativeDurability(UUID playerId) {
        pendingNativeDurability.add(playerId);
        environment.scheduler().runLater(1L, () -> pendingNativeDurability.remove(playerId));
    }

    private void applyRecoilNextTick(Player player) {
        UUID playerId = player.getUniqueId();
        environment.scheduler().runLater(1L, () -> {
            Player current = org.bukkit.Bukkit.getPlayer(playerId);
            if (current == null || !current.isOnline()) {
                return;
            }
            current.setRotation(
                    current.getYaw(),
                    SniperRules.recoilPitch(current.getPitch(), settings.recoilPitchDegrees()));
        });
    }

    private void track(AbstractArrow projectile) {
        projectiles.put(projectile.getUniqueId(), new TrackedProjectile(
                projectile,
                projectile.getLocation().clone()));
        if (projectileMonitor == null || projectileMonitor.isCancelled()) {
            projectileMonitor = environment.scheduler().runRepeating(
                    1L, 1L, this::monitorProjectiles);
        }
    }

    private void monitorProjectiles() {
        double maximumDistanceSquared = settings.maximumRangeBlocks()
                * settings.maximumRangeBlocks();
        for (TrackedProjectile tracked : new ArrayList<>(projectiles.values())) {
            AbstractArrow projectile = tracked.projectile();
            if (!projectile.isValid() || projectile.isDead() || projectile.isOnGround()) {
                projectiles.remove(projectile.getUniqueId());
                continue;
            }
            Location current = projectile.getLocation();
            if (!Objects.equals(current.getWorld(), tracked.origin().getWorld())) {
                projectiles.remove(projectile.getUniqueId());
                continue;
            }
            if (current.distanceSquared(tracked.origin()) >= maximumDistanceSquared) {
                projectiles.remove(projectile.getUniqueId());
                projectile.remove();
            }
        }
        if (projectiles.isEmpty()) {
            stopProjectileMonitor();
        }
    }

    private void stopProjectileMonitor() {
        if (projectileMonitor != null && !projectileMonitor.isCancelled()) {
            projectileMonitor.cancel();
        }
        projectileMonitor = null;
    }

    private record TrackedProjectile(AbstractArrow projectile, Location origin) {
        private TrackedProjectile {
            Objects.requireNonNull(projectile, "projectile");
            Objects.requireNonNull(origin, "origin");
        }
    }
}
