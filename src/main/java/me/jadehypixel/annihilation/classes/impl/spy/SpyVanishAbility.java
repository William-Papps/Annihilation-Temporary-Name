package me.jadehypixel.annihilation.classes.impl.spy;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.object.VanishProtection;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.visibility.ConcealedEquipmentSession;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Owns Spy's charge-to-Vanish and the concealment shared with Flee. */
final class SpyVanishAbility implements Listener {
    private final ClassEnvironment environment;
    private final SpySettings settings;
    private final VanishProtection protection;
    private final ClassItemId fleeItem;
    private final Map<UUID, ChargeSession> charges = new HashMap<>();
    private final Map<UUID, ConcealSession> concealments = new HashMap<>();

    SpyVanishAbility(
            ClassEnvironment environment,
            SpySettings settings,
            VanishProtection protection,
            ClassItemId fleeItem
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.protection = Objects.requireNonNull(protection, "protection");
        this.fleeItem = Objects.requireNonNull(fleeItem, "fleeItem");
    }

    void startFlee(Player player) {
        ConcealSession session = ensureConcealed(player);
        session.flee = true;
        cancel(session.fleeExpiry);
        session.fleeExpiry = environment.scheduler().runLater(
                settings.fleeDurationTicks(),
                () -> expireFlee(player.getUniqueId()));
    }

    boolean isVanished(UUID playerId) {
        ConcealSession session = concealments.get(playerId);
        return session != null && session.vanished;
    }

    int concealmentCount() {
        return concealments.size();
    }

    void clear(UUID playerId) {
        cancelCharge(playerId);
        finishConcealment(playerId, false);
    }

    void onRoundEnd() {
        new ArrayList<>(charges.keySet()).forEach(this::cancelCharge);
        new ArrayList<>(concealments.keySet()).forEach(id -> finishConcealment(id, false));
    }

    private void beginCharge(Player player) {
        UUID playerId = player.getUniqueId();
        cancelCharge(playerId);
        if (isVanished(playerId)) {
            return;
        }
        ChargeSession session = new ChargeSession(player.getLocation());
        charges.put(playerId, session);
        session.task = environment.scheduler().runRepeating(
                1L, 1L, () -> tickCharge(playerId));
    }

    private void tickCharge(UUID playerId) {
        ChargeSession session = charges.get(playerId);
        Player player = environment.plugin().getServer().getPlayer(playerId);
        if (session == null
                || player == null
                || !player.isOnline()
                || !player.isSneaking()
                || !environment.activeClassGuard().isActive(player, OfficialClassIds.SPY)) {
            cancelCharge(playerId);
            return;
        }
        if (++session.elapsedTicks < settings.vanishChargeTicks()) {
            return;
        }
        cancelCharge(playerId);
        if (protection.preventsVanish(playerId)) {
            player.sendActionBar(Component.text(
                    "Mark of Death prevents you from vanishing.", NamedTextColor.RED));
            return;
        }

        ConcealSession concealment = ensureConcealed(player);
        concealment.vanished = true;
        concealment.vanishAnchor = player.getLocation();
        player.sendActionBar(Component.text("Vanished", NamedTextColor.DARK_GRAY));
    }

    private ConcealSession ensureConcealed(Player player) {
        ConcealSession current = concealments.get(player.getUniqueId());
        if (current != null) {
            return current;
        }
        PotionEffect previous = player.getPotionEffect(PotionEffectType.INVISIBILITY);
        boolean applied = player.addPotionEffect(new PotionEffect(
                PotionEffectType.INVISIBILITY,
                PotionEffect.INFINITE_DURATION,
                0,
                false,
                false,
                false));
        ConcealSession created = new ConcealSession(
                player,
                ConcealedEquipmentSession.beginHiddenIncludingMainHand(
                        environment.plugin(),
                        player,
                        viewer -> environment.teams().areEnemies(
                                player.getUniqueId(), viewer.getUniqueId())),
                previous,
                applied);
        concealments.put(player.getUniqueId(), created);
        created.auditTask = environment.scheduler().runRepeating(
                1L, 1L, created.equipment::audit);
        return created;
    }

    private void expireFlee(UUID playerId) {
        ConcealSession session = concealments.get(playerId);
        if (session == null) {
            return;
        }
        session.flee = false;
        session.fleeExpiry = null;
        closeIfUnused(playerId, session);
    }

    private void revealVanish(Player player) {
        ConcealSession session = concealments.get(player.getUniqueId());
        if (session == null || !session.vanished) {
            return;
        }
        session.vanished = false;
        session.vanishAnchor = null;
        player.sendActionBar(Component.text("You were revealed!", NamedTextColor.RED));
        closeIfUnused(player.getUniqueId(), session);
    }

    private void revealAll(Player player) {
        ConcealSession session = concealments.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        session.vanished = false;
        session.flee = false;
        player.sendActionBar(Component.text("You were revealed!", NamedTextColor.RED));
        finishConcealment(player.getUniqueId(), false);
    }

    private void closeIfUnused(UUID playerId, ConcealSession session) {
        if (!session.vanished && !session.flee) {
            finishConcealment(playerId, false);
        }
    }

    private void finishConcealment(UUID playerId, boolean death) {
        ConcealSession session = concealments.remove(playerId);
        if (session == null) {
            return;
        }
        cancel(session.auditTask);
        cancel(session.fleeExpiry);
        clearOwnedInvisibility(session);
        if (!death) {
            session.equipment.restore();
        }
    }

    private List<org.bukkit.inventory.ItemStack> finishForDeath(UUID playerId) {
        cancelCharge(playerId);
        ConcealSession session = concealments.remove(playerId);
        if (session == null) {
            return List.of();
        }
        cancel(session.auditTask);
        cancel(session.fleeExpiry);
        clearOwnedInvisibility(session);
        return session.equipment.releaseForDeath();
    }

    private static void clearOwnedInvisibility(ConcealSession session) {
        if (!session.invisibilityApplied) {
            return;
        }
        PotionEffect current = session.player.getPotionEffect(PotionEffectType.INVISIBILITY);
        if (current == null || current.getAmplifier() != 0 || !current.isInfinite()) {
            return;
        }
        session.player.removePotionEffect(PotionEffectType.INVISIBILITY);
        if (session.previousInvisibility != null) {
            session.player.addPotionEffect(session.previousInvisibility);
        }
    }

    private void cancelCharge(UUID playerId) {
        ChargeSession removed = charges.remove(playerId);
        if (removed != null) {
            cancel(removed.task);
        }
    }

    private static void cancel(ScheduledTask task) {
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private static boolean changedPosition(PlayerMoveEvent event) {
        Location to = event.getTo();
        Location from = event.getFrom();
        return to != null && (from.getX() != to.getX()
                || from.getY() != to.getY()
                || from.getZ() != to.getZ());
    }

    private static Player attackingPlayer(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            return player;
        }
        if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player player) {
            return player;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onToggleSneak(PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        if (!environment.activeClassGuard().isActive(player, OfficialClassIds.SPY)) {
            return;
        }
        if (event.isSneaking()) {
            beginCharge(player);
        } else {
            cancelCharge(player.getUniqueId());
            revealVanish(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!changedPosition(event)) {
            return;
        }
        UUID playerId = event.getPlayer().getUniqueId();
        ChargeSession charge = charges.get(playerId);
        if (charge != null) {
            charge.anchor = event.getTo().clone();
            charge.elapsedTicks = 0;
        }
        ConcealSession concealment = concealments.get(playerId);
        if (concealment == null || !concealment.vanished) {
            return;
        }
        if (concealment.vanishAnchor == null
                || !SpyRules.withinRadius(
                concealment.vanishAnchor,
                event.getTo(),
                settings.vanishMovementRadius())) {
            revealVanish(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        revealAll(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShootBow(EntityShootBowEvent event) {
        if (event.getEntity() instanceof Player player) {
            revealAll(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        revealAll(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        revealAll(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        revealAll(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeldItemChange(PlayerItemHeldEvent event) {
        ConcealSession session = concealments.get(event.getPlayer().getUniqueId());
        if (session == null) {
            return;
        }
        session.equipment.audit();
        environment.scheduler().runLater(0L, session.equipment::audit);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (!environment.itemTagger().is(event.getItem(), fleeItem)) {
            revealAll(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRightClickEntity(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof Player target
                && environment.teams().areEnemies(
                event.getPlayer().getUniqueId(), target.getUniqueId())) {
            revealAll(target);
        }
        revealAll(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        Player attacker = attackingPlayer(event);
        if (attacker != null) {
            revealAll(attacker);
        }
        if (event.getEntity() instanceof Player target
                && attacker != null
                && event.getFinalDamage() > 0.0D
                && environment.teams().areEnemies(
                attacker.getUniqueId(), target.getUniqueId())) {
            revealAll(target);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        event.getDrops().addAll(finishForDeath(event.getPlayer().getUniqueId()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        clear(event.getPlayer().getUniqueId());
    }

    private static final class ChargeSession {
        private Location anchor;
        private int elapsedTicks;
        private ScheduledTask task;

        private ChargeSession(Location anchor) {
            this.anchor = anchor.clone();
        }
    }

    private static final class ConcealSession {
        private final Player player;
        private final ConcealedEquipmentSession equipment;
        private final PotionEffect previousInvisibility;
        private final boolean invisibilityApplied;
        private boolean vanished;
        private boolean flee;
        private Location vanishAnchor;
        private ScheduledTask auditTask;
        private ScheduledTask fleeExpiry;

        private ConcealSession(
                Player player,
                ConcealedEquipmentSession equipment,
                PotionEffect previousInvisibility,
                boolean invisibilityApplied
        ) {
            this.player = player;
            this.equipment = equipment;
            this.previousInvisibility = previousInvisibility;
            this.invisibilityApplied = invisibilityApplied;
        }
    }
}
