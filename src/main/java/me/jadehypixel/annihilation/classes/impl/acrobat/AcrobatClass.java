package me.jadehypixel.annihilation.classes.impl.acrobat;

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
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class AcrobatClass implements AnnihilationClass {
    private static final String DOUBLE_JUMP_COOLDOWN_ID = "double_jump";

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.ACROBAT,
            "Acrobat",
            "minecraft:feather",
            "Soar with a double jump, ignore falls, and sprint without starving.",
            List.of(
                    "Double-tap jump to leap in the direction you are looking every 8 seconds.",
                    "Take no fall damage and keep at least 3.5 hunger bars.",
                    "Spawn with a Bow and 6 Arrows."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Acrobat"),
                    ClassSource.of(
                            "Official 1.6.3 class description",
                            "https://shotbow.net/forum/threads/annihilation-patch-notes-1-6-3.282310/"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/"))
    );
    private final ClassLoadout loadout = createLoadout();
    private final Map<UUID, FlightPermission> flightPermissions = new HashMap<>();
    private ClassEnvironment environment;
    private AcrobatSettings settings;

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
        return List.of(new AcrobatListener());
    }

    @Override
    public void onEquip(ClassPlayerContext context) {
        Player player = Bukkit.getPlayer(context.playerId());
        if (player == null) {
            return;
        }
        flightPermissions.put(
                context.playerId(),
                new FlightPermission(player.getAllowFlight()));
        armDoubleJump(player);
        if (player.getFoodLevel() < settings.minimumFoodLevel()) {
            player.setFoodLevel(settings.minimumFoodLevel());
        }
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        restoreFlightPermission(context.playerId());
    }

    @Override
    public void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(flightPermissions.keySet())) {
            restoreFlightPermission(playerId);
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.ACROBAT);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Acrobat is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = AcrobatSettings.from(
                    checked.configs().forClass(OfficialClassIds.ACROBAT));
        }
    }

    private boolean doubleJump(Player player) {
        if (environment.movementStatuses().isImmobilized(player.getUniqueId())) {
            player.sendActionBar(Component.text(
                    "You cannot double jump while immobilized.", NamedTextColor.RED));
            return false;
        }
        CooldownKey key = doubleJumpKey(player.getUniqueId());
        if (!environment.cooldowns().isReady(key)) {
            environment.cooldownDisplay().show(
                    player,
                    "Double Jump",
                    environment.cooldowns().remaining(key));
            return false;
        }

        Vector velocity = AcrobatPhysics.launchVelocity(
                player.getLocation().getDirection(),
                settings.horizontalVelocity(),
                settings.verticalVelocity());
        environment.cooldowns().start(key, settings.jumpCooldown());
        player.setAllowFlight(false);
        player.setFallDistance(0.0F);
        player.setVelocity(velocity);
        player.playSound(
                player.getLocation(),
                Sound.ENTITY_ZOMBIE_INFECT,
                settings.jumpSoundVolume(),
                settings.jumpSoundPitch());
        player.sendActionBar(Component.text("Double Jump!", NamedTextColor.AQUA));
        scheduleReady(player.getUniqueId(), settings.jumpCooldown().toMillis());
        return true;
    }

    private void armDoubleJump(Player player) {
        if (!usesManagedFlight(player.getGameMode())) {
            return;
        }
        player.setFlying(false);
        Duration remaining = environment.cooldowns().remaining(doubleJumpKey(player.getUniqueId()));
        player.setAllowFlight(remaining.isZero());
        if (!remaining.isZero()) {
            scheduleReady(player.getUniqueId(), remaining.toMillis());
        }
    }

    private void scheduleReady(UUID playerId, long remainingMillis) {
        long ticks = Math.max(1L, (remainingMillis + 49L) / 50L);
        environment.scheduler().runLater(ticks, () -> {
            Player player = Bukkit.getPlayer(playerId);
            if (player == null
                    || !player.isOnline()
                    || !usesManagedFlight(player.getGameMode())
                    || !environment.activeClassGuard().isActive(player, OfficialClassIds.ACROBAT)) {
                return;
            }
            environment.cooldowns().reset(doubleJumpKey(playerId));
            player.setFlying(false);
            player.setAllowFlight(true);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.6F, 1.8F);
            player.sendActionBar(Component.text("Double Jump ready", NamedTextColor.GREEN));
        });
    }

    private void restoreFlightPermission(UUID playerId) {
        FlightPermission permission = flightPermissions.remove(playerId);
        if (permission == null) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !usesManagedFlight(player.getGameMode())) {
            return;
        }
        player.setFlying(false);
        player.setAllowFlight(permission.previouslyAllowed());
    }

    private static boolean usesManagedFlight(GameMode gameMode) {
        return gameMode == GameMode.SURVIVAL || gameMode == GameMode.ADVENTURE;
    }

    private static CooldownKey doubleJumpKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.ACROBAT,
                DOUBLE_JUMP_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.ACROBAT);
        ClassItemDefinition bow = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.ACROBAT, "bow"),
                "minecraft:bow",
                1,
                "Bow",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition arrows = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.ACROBAT, "arrows"),
                "minecraft:arrow",
                6,
                "Arrow",
                ClassItemPolicy.passiveSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.ACROBAT,
                List.of(
                        new LoadoutEntry(bow, new InventoryPosition(4)),
                        new LoadoutEntry(arrows, new InventoryPosition(5)))));
    }

    private final class AcrobatListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onToggleFlight(PlayerToggleFlightEvent event) {
            Player player = event.getPlayer();
            if (!event.isFlying()
                    || !usesManagedFlight(player.getGameMode())
                    || !environment.activeClassGuard().isActive(player, OfficialClassIds.ACROBAT)) {
                return;
            }
            event.setCancelled(true);
            player.setFlying(false);
            doubleJump(player);
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onFallDamage(EntityDamageEvent event) {
            if (event.getCause() == EntityDamageEvent.DamageCause.FALL
                    && event.getEntity() instanceof Player player
                    && environment.activeClassGuard().isActive(
                    player, OfficialClassIds.ACROBAT)) {
                event.setCancelled(true);
                player.setFallDistance(0.0F);
            }
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onFoodLevelChange(FoodLevelChangeEvent event) {
            if (event.getEntity() instanceof Player player
                    && event.getFoodLevel() < settings.minimumFoodLevel()
                    && environment.activeClassGuard().isActive(
                    player, OfficialClassIds.ACROBAT)) {
                event.setFoodLevel(settings.minimumFoodLevel());
            }
        }

        @EventHandler(priority = EventPriority.MONITOR)
        public void onGameModeChange(PlayerGameModeChangeEvent event) {
            if (!event.isCancelled()
                    && usesManagedFlight(event.getNewGameMode())
                    && environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.ACROBAT)) {
                UUID playerId = event.getPlayer().getUniqueId();
                environment.scheduler().runLater(0L, () -> {
                    Player player = Bukkit.getPlayer(playerId);
                    if (player != null
                            && environment.activeClassGuard().isActive(
                            player, OfficialClassIds.ACROBAT)) {
                        armDoubleJump(player);
                    }
                });
            }
        }
    }

    private record FlightPermission(boolean previouslyAllowed) {
    }
}
