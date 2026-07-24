package me.jadehypixel.annihilation.classes.impl.assassin;

import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.ClassSource;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemPolicy;
import me.jadehypixel.annihilation.classes.item.ClassLoadout;
import me.jadehypixel.annihilation.classes.item.CommonLoadoutFactory;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.LoadoutEntry;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.visibility.ConcealedEquipmentSession;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class AssassinClass implements AnnihilationClass {
    public static final ClassItemId LEAP = ClassItemId.of(OfficialClassIds.ASSASSIN, "leap");

    private static final String LEAP_COOLDOWN_ID = "leap";

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.ASSASSIN,
            "Assassin",
            "minecraft:potion",
            "Leap through defenses under a brief veil of speed and invisibility.",
            List.of(
                    "Leap up to 16 blocks vertically and roughly 5-20 blocks horizontally.",
                    "For 6 seconds, gain Speed I and invisibility while hiding armor and off-hand gear.",
                    "Ignore arrows and fall damage during Leap; enemy kills reduce cooldown by 8 seconds."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Assassin"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Gentle Iridium 2.12.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-gentle-iridium-2-12-0.410923/"),
                    ClassSource.of(
                            "Official 5.0.0 update",
                            "https://shotbow.net/forum/threads/annihilation-base-1-21-10-update-5-0-0.432382/")));
    private final ClassLoadout loadout = createLoadout();
    private final Map<UUID, LeapSession> leapSessions = new HashMap<>();
    private ClassEnvironment environment;
    private AssassinSettings settings;

    @Override
    public ClassMetadata metadata() {
        return metadata;
    }

    @Override
    public ClassLoadout loadout() {
        return loadout;
    }

    @Override
    public Collection<? extends Listener> listeners(ClassEnvironment environment) {
        initialize(environment);
        return List.of(new AssassinListener());
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        finishLeap(context.playerId(), EndReason.INTERRUPTED);
    }

    @Override
    public void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(leapSessions.keySet())) {
            finishLeap(playerId, EndReason.INTERRUPTED);
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.ASSASSIN);
        }
    }

    boolean isLeaping(UUID playerId) {
        return leapSessions.containsKey(playerId);
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Assassin is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = AssassinSettings.from(
                    checked.configs().forClass(OfficialClassIds.ASSASSIN));
        }
    }

    private void activateLeap(Player player) {
        UUID playerId = player.getUniqueId();
        if (environment.movementStatuses().isImmobilized(playerId)) {
            player.sendActionBar(Component.text(
                    "You cannot Leap while immobilized.", NamedTextColor.RED));
            return;
        }
        if (leapSessions.containsKey(playerId)) {
            player.sendActionBar(Component.text("Leap is already active.", NamedTextColor.RED));
            return;
        }

        CooldownKey cooldown = cooldownKey(playerId);
        if (!environment.cooldowns().tryStart(cooldown, settings.leapCooldown())) {
            environment.cooldownDisplay().show(
                    player, "Leap", environment.cooldowns().remaining(cooldown));
            return;
        }

        int durationTicks = durationTicks(settings.leapDuration());
        PotionEffect previousSpeed = player.getPotionEffect(PotionEffectType.SPEED);
        PotionEffect previousInvisibility = player.getPotionEffect(PotionEffectType.INVISIBILITY);
        boolean speedApplied = player.addPotionEffect(new PotionEffect(
                PotionEffectType.SPEED, durationTicks, 0, false, false, true));
        boolean invisibilityApplied = player.addPotionEffect(new PotionEffect(
                PotionEffectType.INVISIBILITY, durationTicks, 0, false, false, true));
        ConcealedEquipmentSession equipment = ConcealedEquipmentSession.begin(player);
        LeapSession session = new LeapSession(
                equipment,
                previousSpeed,
                speedApplied,
                previousInvisibility,
                invisibilityApplied);
        leapSessions.put(playerId, session);
        session.auditTask = environment.scheduler().runRepeating(
                1L, 1L, equipment::audit);
        session.endTask = environment.scheduler().runLater(
                durationTicks, () -> finishLeap(playerId, EndReason.NATURAL));

        player.setFallDistance(0.0F);
        player.setVelocity(AssassinLeapPhysics.launchVelocity(
                player.getLocation().getDirection(),
                settings.horizontalVelocity(),
                settings.baseVerticalVelocity(),
                settings.upwardLookContribution()));
        player.sendActionBar(Component.text("Leap!", NamedTextColor.DARK_GRAY));
    }

    private void finishLeap(UUID playerId, EndReason reason) {
        LeapSession session = leapSessions.remove(playerId);
        if (session == null) {
            return;
        }
        cancel(session.auditTask);
        cancel(session.endTask);
        if (reason == EndReason.DEATH) {
            return;
        }
        session.equipment.restore();
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            clearOwnedEffect(
                    player,
                    PotionEffectType.SPEED,
                    session.speedApplied,
                    reason == EndReason.INTERRUPTED ? session.previousSpeed : null);
            clearOwnedEffect(
                    player,
                    PotionEffectType.INVISIBILITY,
                    session.invisibilityApplied,
                    reason == EndReason.INTERRUPTED && !session.revealed
                            ? session.previousInvisibility
                            : null);
        }
    }

    private List<ItemStack> finishLeapForDeath(UUID playerId) {
        LeapSession session = leapSessions.remove(playerId);
        if (session == null) {
            return List.of();
        }
        cancel(session.auditTask);
        cancel(session.endTask);
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            clearOwnedEffect(player, PotionEffectType.SPEED, session.speedApplied, null);
            clearOwnedEffect(player, PotionEffectType.INVISIBILITY, session.invisibilityApplied, null);
        }
        return session.equipment.releaseForDeath();
    }

    private void reveal(Player player) {
        LeapSession session = leapSessions.get(player.getUniqueId());
        if (session == null || session.revealed) {
            return;
        }
        session.revealed = true;
        clearOwnedEffect(
                player, PotionEffectType.INVISIBILITY, session.invisibilityApplied, null);
        player.sendActionBar(Component.text("You were revealed!", NamedTextColor.RED));
    }

    private void reduceLeapCooldown(Player killer) {
        CooldownKey cooldown = cooldownKey(killer.getUniqueId());
        Duration before = environment.cooldowns().remaining(cooldown);
        if (before.isZero()) {
            return;
        }
        environment.cooldowns().reduce(cooldown, settings.killCooldownReduction());
        Duration after = environment.cooldowns().remaining(cooldown);
        if (after.compareTo(before) < 0) {
            killer.sendActionBar(Component.text(
                    "Leap cooldown reduced by 8 seconds.", NamedTextColor.DARK_GRAY));
        }
    }

    private static void clearOwnedEffect(
            Player player,
            PotionEffectType type,
            boolean applied,
            PotionEffect previous
    ) {
        if (!applied) {
            return;
        }
        PotionEffect current = player.getPotionEffect(type);
        if (current != null && current.getAmplifier() == 0) {
            player.removePotionEffect(type);
            if (previous != null) {
                player.addPotionEffect(previous);
            }
        }
    }

    private static void cancel(ScheduledTask task) {
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private static int durationTicks(Duration duration) {
        return Math.toIntExact(duration.toMillis() / 50L);
    }

    private static CooldownKey cooldownKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.ASSASSIN,
                LEAP_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.ASSASSIN);
        ClassItemDefinition leap = ClassItemDefinition.simple(
                LEAP,
                "minecraft:feather",
                1,
                "Leap",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.ASSASSIN,
                List.of(new LoadoutEntry(leap, new InventoryPosition(4)))));
    }

    private final class AssassinListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || (event.getAction() != Action.RIGHT_CLICK_AIR
                    && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.ASSASSIN)
                    || !environment.itemTagger().is(event.getItem(), LEAP)) {
                return;
            }
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            activateLeap(event.getPlayer());
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onProjectileDamage(EntityDamageByEntityEvent event) {
            if (event.getEntity() instanceof Player player
                    && event.getDamager() instanceof AbstractArrow
                    && !(event.getDamager() instanceof Trident)
                    && leapSessions.containsKey(player.getUniqueId())) {
                event.setCancelled(true);
            }
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onFallDamage(EntityDamageEvent event) {
            if (event.getCause() == EntityDamageEvent.DamageCause.FALL
                    && event.getEntity() instanceof Player player
                    && leapSessions.containsKey(player.getUniqueId())) {
                event.setCancelled(true);
                player.setFallDistance(0.0F);
            }
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onSuccessfulDamage(EntityDamageEvent event) {
            if (event.getEntity() instanceof Player player
                    && event.getFinalDamage() > 0.0D
                    && leapSessions.containsKey(player.getUniqueId())) {
                reveal(player);
            }
        }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onPlayerDeathReleaseEquipment(PlayerDeathEvent event) {
            event.getDrops().addAll(finishLeapForDeath(event.getPlayer().getUniqueId()));
        }

        @EventHandler(priority = EventPriority.MONITOR)
        public void onEnemyKill(PlayerDeathEvent event) {
            Player killer = event.getPlayer().getKiller();
            if (killer != null
                    && environment.activeClassGuard().isActive(killer, OfficialClassIds.ASSASSIN)
                    && environment.teams().areEnemies(
                    killer.getUniqueId(), event.getPlayer().getUniqueId())) {
                reduceLeapCooldown(killer);
            }
        }
    }

    private enum EndReason {
        NATURAL,
        INTERRUPTED,
        DEATH
    }

    private static final class LeapSession {
        private final ConcealedEquipmentSession equipment;
        private final PotionEffect previousSpeed;
        private final boolean speedApplied;
        private final PotionEffect previousInvisibility;
        private final boolean invisibilityApplied;
        private boolean revealed;
        private ScheduledTask auditTask;
        private ScheduledTask endTask;

        private LeapSession(
                ConcealedEquipmentSession equipment,
                PotionEffect previousSpeed,
                boolean speedApplied,
                PotionEffect previousInvisibility,
                boolean invisibilityApplied
        ) {
            this.equipment = equipment;
            this.previousSpeed = previousSpeed;
            this.speedApplied = speedApplied;
            this.previousInvisibility = previousInvisibility;
            this.invisibilityApplied = invisibilityApplied;
        }
    }
}
