package me.jadehypixel.annihilation.classes.impl.neptune;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class NeptuneTidebringerAbility implements Listener {
    private static final String COOLDOWN_ID = "tidebringer";

    private final ClassEnvironment environment;
    private final NeptuneSettings settings;
    private final ClassItemId tidebringerId;
    private final NeptuneEnvironmentProbe probe;
    private final Enchantment riptide;
    private final Enchantment loyalty;
    private final Map<UUID, CurseProjectile> projectiles = new HashMap<>();
    private final Map<UUID, CurseSession> curses = new HashMap<>();

    NeptuneTidebringerAbility(
            ClassEnvironment environment,
            NeptuneSettings settings,
            ClassItemId tidebringerId,
            NeptuneEnvironmentProbe probe
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.tidebringerId = Objects.requireNonNull(tidebringerId, "tidebringerId");
        this.probe = Objects.requireNonNull(probe, "probe");
        this.riptide = requireEnchantment("minecraft:riptide");
        this.loyalty = requireEnchantment("minecraft:loyalty");
    }

    void onUnequip(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        removeProjectilesByOwner(checked);
        clearCursesByOwner(checked);
    }

    void onEquip(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        environment.scheduler().runLater(1L, () -> normalizeTidebringer(checked));
    }

    void onRoundEnd() {
        for (CurseProjectile projectile : new ArrayList<>(projectiles.values())) {
            removeProjectile(projectile);
        }
        for (UUID victimId : new ArrayList<>(curses.keySet())) {
            clearCurse(victimId);
        }
    }

    TideMode mode(ItemStack item) {
        ItemMeta meta = Objects.requireNonNull(item, "item").getItemMeta();
        return meta != null && meta.hasEnchant(riptide)
                ? TideMode.RIPTIDE : TideMode.CURSE_OF_THE_SEA;
    }

    int trackedProjectileCount() {
        return projectiles.size();
    }

    int activeCurseCount() {
        return curses.size();
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || !environment.itemTagger().is(event.getItem(), tidebringerId)
                || !isNeptune(event.getPlayer())) {
            return;
        }
        Action action = event.getAction();
        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);
            TideMode next = mode(event.getItem()) == TideMode.RIPTIDE
                    ? TideMode.CURSE_OF_THE_SEA : TideMode.RIPTIDE;
            applyMode(event.getPlayer(), event.getItem(), next);
            return;
        }
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = event.getPlayer();
        event.setUseInteractedBlock(Event.Result.DENY);
        CooldownKey cooldown = cooldown(player.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            event.setUseItemInHand(Event.Result.DENY);
            environment.cooldownDisplay().show(
                    player, "Tidebringer", environment.cooldowns().remaining(cooldown));
            return;
        }
        if (mode(event.getItem()) == TideMode.RIPTIDE
                && !probe.inWater(player)
                && !probe.inRain(player)) {
            event.setUseItemInHand(Event.Result.DENY);
            player.sendActionBar(Component.text(
                    "Riptide requires water or rain.", NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onRiptide(PlayerRiptideEvent event) {
        Player player = event.getPlayer();
        if (!environment.itemTagger().is(event.getItem(), tidebringerId)
                || !isNeptune(player)) {
            return;
        }
        CooldownKey cooldown = cooldown(player.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            event.setCancelled(true);
            environment.cooldownDisplay().show(
                    player, "Tidebringer", environment.cooldowns().remaining(cooldown));
            return;
        }
        environment.cooldowns().start(cooldown, settings.tidebringerCooldown());
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onProjectileLaunch(PlayerLaunchProjectileEvent event) {
        if (!(event.getProjectile() instanceof Trident trident)
                || !environment.itemTagger().is(event.getItemStack(), tidebringerId)
                || mode(event.getItemStack()) != TideMode.CURSE_OF_THE_SEA
                || !isNeptune(event.getPlayer())) {
            return;
        }
        Player player = event.getPlayer();
        CooldownKey cooldown = cooldown(player.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            event.setCancelled(true);
            environment.cooldownDisplay().show(
                    player, "Tidebringer", environment.cooldowns().remaining(cooldown));
            return;
        }

        trident.setPickupStatus(org.bukkit.entity.AbstractArrow.PickupStatus.DISALLOWED);
        trident.setLoyaltyLevel(settings.loyaltyLevel());
        CurseProjectile projectile = new CurseProjectile(
                trident.getUniqueId(),
                player.getUniqueId(),
                event.getItemStack().clone(),
                environment.gameInstanceId(player.getLocation()));
        event.setShouldConsume(true);
        projectiles.put(projectile.projectileId, projectile);
        trident.setLoyaltyLevel(0);
        trident.getPersistentDataContainer().set(
                new NamespacedKey(environment.plugin(),
                        "neptune_throw_owner"),
                PersistentDataType.STRING,
                player.getUniqueId().toString());
        trident.getPersistentDataContainer().set(
                new NamespacedKey(environment.plugin(),
                        "neptune_throw_world"),
                PersistentDataType.STRING,
                player.getWorld().getName());
        trident.getPersistentDataContainer().set(
                new NamespacedKey(environment.plugin(),
                        "neptune_throw_id"),
                PersistentDataType.STRING,
                projectile.throwId.toString());
        projectile.cleanup = environment.scheduler().runLater(
                durationTicks(settings.projectileTrackingLifetime()),
                () -> finishTracking(projectile, true));
        environment.cooldowns().start(cooldown, settings.tidebringerCooldown());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onProjectileDamage(EntityDamageByEntityEvent event) {
        CurseProjectile projectile = projectiles.get(event.getDamager().getUniqueId());
        if (projectile == null || !(event.getEntity() instanceof Player target)) {
            return;
        }
        if (!environment.teams().areEnemies(projectile.ownerId, target.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        CurseProjectile projectile = projectiles.get(event.getEntity().getUniqueId());
        if (projectile == null || projectile.settled) {
            return;
        }
        projectile.settled = true;
        if (event.getHitEntity() instanceof Player target
                && environment.teams().areEnemies(
                projectile.ownerId, target.getUniqueId())) {
            Player owner = Bukkit.getPlayer(projectile.ownerId);
            if (owner != null && owner.isOnline()) {
                applyCurse(owner, target);
            }
        }
        environment.scheduler().runLater(
                1L, () -> finishTracking(projectile, true));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        UUID playerId = event.getEntity().getUniqueId();
        clearCurse(playerId);
        removeProjectilesByOwner(playerId);
        clearCursesByOwner(playerId);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        clearCurse(playerId);
        removeProjectilesByOwner(playerId);
        clearCursesByOwner(playerId);
    }

    private void applyMode(Player player, ItemStack item, TideMode mode) {
        configureMode(item, mode);
        player.getInventory().setItemInMainHand(item);
        player.sendActionBar(Component.text(
                mode.displayName + " selected", mode.color));
        player.playSound(player.getLocation(), Sound.ITEM_TRIDENT_RETURN, 0.7F,
                mode == TideMode.RIPTIDE ? 1.4F : 0.8F);
    }

    private void normalizeTidebringer(UUID playerId) {
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline() || !isNeptune(player)) {
            return;
        }
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (environment.itemTagger().is(item, tidebringerId)) {
                configureMode(item, mode(item));
            }
        }
    }

    private void configureMode(ItemStack item, TideMode mode) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        meta.removeEnchant(riptide);
        meta.removeEnchant(loyalty);
        if (mode == TideMode.RIPTIDE) {
            meta.addEnchant(riptide, settings.riptideLevel(), true);
        } else {
            meta.addEnchant(loyalty, settings.loyaltyLevel(), true);
        }
        meta.lore(List.of(
                Component.text("Mode: " + mode.displayName, mode.color)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Left-click to change mode; right-click and hold to use.",
                                NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false)));
        item.setItemMeta(meta);
    }

    private void applyCurse(Player owner, Player target) {
        UUID targetId = target.getUniqueId();
        clearCurse(targetId);
        CurseSession session = new CurseSession(owner.getUniqueId(), targetId);
        curses.put(targetId, session);
        int durationTicks = durationTicks(settings.curseDuration());
        for (int pulseTick : NeptuneCurseSchedule.pulseTicks(
                durationTicks, settings.cursePulseCount())) {
            session.tasks.add(environment.scheduler().runLater(
                    pulseTick,
                    () -> pulseCurse(session)));
        }
        target.sendActionBar(Component.text(
                "Curse of the Sea: submerge yourself or find rain!",
                NamedTextColor.AQUA));
    }

    private void pulseCurse(CurseSession expected) {
        if (curses.get(expected.victimId) != expected) {
            return;
        }
        Player owner = Bukkit.getPlayer(expected.ownerId);
        Player victim = Bukkit.getPlayer(expected.victimId);
        if (owner == null || victim == null || !owner.isOnline() || !victim.isOnline()
                || owner.isDead() || victim.isDead()
                || probe.underwater(victim) || probe.inRain(victim)) {
            clearCurse(expected.victimId);
            return;
        }
        environment.combat().damage(owner, victim, new ClassDamage(
                settings.curseDamagePerPulse(),
                DamageKind.DROWNING,
                false,
                false,
                true));
        expected.completedPulses++;
        if (expected.completedPulses >= settings.cursePulseCount()) {
            clearCurse(expected.victimId);
        }
    }

    private void clearCurse(UUID victimId) {
        CurseSession removed = curses.remove(victimId);
        if (removed == null) {
            return;
        }
        for (ScheduledTask task : removed.tasks) {
            if (!task.isCancelled()) {
                task.cancel();
            }
        }
    }

    private void clearCursesByOwner(UUID ownerId) {
        curses.values().stream()
                .filter(session -> session.ownerId.equals(ownerId))
                .map(session -> session.victimId)
                .toList()
                .forEach(this::clearCurse);
    }

    private void finishTracking(
            CurseProjectile expected,
            boolean returnItem
    ) {
        if (!projectiles.remove(expected.projectileId, expected)) {
            return;
        }
        if (expected.cleanup != null && !expected.cleanup.isCancelled()) {
            expected.cleanup.cancel();
        }
        Entity entity = Bukkit.getEntity(expected.projectileId);
        if (entity != null && entity.isValid()) {
            entity.remove();
        }
        if (returnItem) {
            returnTidebringer(expected);
        }
    }

    private void removeProjectilesByOwner(UUID ownerId) {
        projectiles.values().stream()
                .filter(projectile -> projectile.ownerId.equals(ownerId))
                .toList()
                .forEach(this::removeProjectile);
    }

    private void removeProjectile(CurseProjectile projectile) {
        finishTracking(projectile, false);
    }

    private void returnTidebringer(CurseProjectile projectile) {
        Player owner = Bukkit.getPlayer(projectile.ownerId);
        if (owner == null || !owner.isOnline()
                || !isNeptune(owner)) {
            return;
        }
        for (ItemStack item :
                owner.getInventory().getStorageContents()) {
            if (environment.itemTagger().is(
                    item, tidebringerId)) {
                return;
            }
        }
        environment.itemReturns().returnItem(
                owner.getUniqueId(),
                projectile.item.clone(),
                "neptune-trident:" + projectile.throwId,
                projectile.gameInstanceId);
        owner.playSound(
                owner.getLocation(),
                Sound.ITEM_TRIDENT_RETURN,
                0.8F,
                1.0F);
    }

    private boolean isNeptune(Player player) {
        return environment.activeClassGuard().isActive(player, OfficialClassIds.NEPTUNE);
    }

    private static CooldownKey cooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.NEPTUNE,
                COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static Enchantment requireEnchantment(String key) {
        NamespacedKey namespacedKey = Objects.requireNonNull(NamespacedKey.fromString(key));
        Enchantment enchantment = RegistryAccess.registryAccess()
                .getRegistry(RegistryKey.ENCHANTMENT)
                .get(namespacedKey);
        if (enchantment == null) {
            throw new IllegalStateException("Missing enchantment " + key);
        }
        return enchantment;
    }

    private static int durationTicks(Duration duration) {
        return Math.toIntExact(Math.max(1L, (duration.toMillis() + 49L) / 50L));
    }

    enum TideMode {
        RIPTIDE("Riptide", NamedTextColor.AQUA),
        CURSE_OF_THE_SEA("Curse of the Sea", NamedTextColor.DARK_AQUA);

        private final String displayName;
        private final NamedTextColor color;

        TideMode(String displayName, NamedTextColor color) {
            this.displayName = displayName;
            this.color = color;
        }
    }

    private static final class CurseProjectile {
        private final UUID projectileId;
        private final UUID ownerId;
        private final UUID throwId;
        private final ItemStack item;
        private final String gameInstanceId;
        private ScheduledTask cleanup;
        private boolean settled;

        private CurseProjectile(
                UUID projectileId,
                UUID ownerId,
                ItemStack item,
                String gameInstanceId
        ) {
            this.projectileId = Objects.requireNonNull(projectileId, "projectileId");
            this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
            this.throwId = UUID.randomUUID();
            this.item = Objects.requireNonNull(item, "item").clone();
            this.gameInstanceId = Objects.requireNonNull(
                    gameInstanceId,
                    "gameInstanceId");
        }
    }

    private static final class CurseSession {
        private final UUID ownerId;
        private final UUID victimId;
        private final List<ScheduledTask> tasks = new ArrayList<>();
        private int completedPulses;

        private CurseSession(UUID ownerId, UUID victimId) {
            this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
            this.victimId = Objects.requireNonNull(victimId, "victimId");
        }
    }
}
