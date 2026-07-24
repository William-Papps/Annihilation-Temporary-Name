package me.jadehypixel.annihilation.classes.impl.vampire;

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
import me.jadehypixel.annihilation.classes.item.PotionItemData;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.ResourceLifetime;
import me.jadehypixel.annihilation.classes.lifecycle.RuntimeResource;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.combat.FinalDamageScaler;
import me.jadehypixel.annihilation.targeting.PlayerTargetResolver;
import me.jadehypixel.annihilation.visibility.PrivateGlowingSession;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Current Shotbow Vampire: health transfer, Blood Sense, Dispatch, and death Bat. */
public final class VampireClass implements AnnihilationClass {
    public static final ClassItemId BLOOD_SENSE =
            ClassItemId.of(OfficialClassIds.VAMPIRE, "blood_sense");
    public static final ClassItemId INSIDIOUS_DISPATCH =
            ClassItemId.of(OfficialClassIds.VAMPIRE, "insidious_dispatch");

    private static final String BLOOD_SENSE_COOLDOWN_ID = "blood_sense";
    private static final String DISPATCH_COOLDOWN_ID = "insidious_dispatch";

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.VAMPIRE,
            "Vampire",
            "minecraft:music_disc_blocks",
            "Steal health, sense nearby enemies, and dispatch from the shadows.",
            List.of(
                    "Melee hits may steal one health, with a higher chance at night.",
                    "Blood Sense privately reveals nearby visible enemies for three seconds.",
                    "Insidious Dispatch teleports behind an enemy who is facing away."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Vampire"),
                    ClassSource.of(
                            "Official Nifty Boron 2.8.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-nifty-boron-2-8-0.405589/"),
                    ClassSource.of(
                            "Official Fresh Lithium 2.10.0 changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Obvious Osmium 2.16.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-obvious-osmium-2-16-0.415696/"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/")));
    private final ClassLoadout loadout = createLoadout();
    private final PlayerTargetResolver targetResolver;
    private final VampireDispatchLandingValidator landingValidator;
    private final PrivateGlowingSession.Presenter glowingPresenter;
    private final Map<UUID, SenseSession> senseSessions = new HashMap<>();
    private final Map<UUID, BatSession> deathBats = new HashMap<>();
    private ClassEnvironment environment;
    private VampireSettings settings;

    public VampireClass() {
        this(
                PlayerTargetResolver.lineOfSight(),
                VampireDispatchLandingValidator.paper(),
                PrivateGlowingSession.Presenter.paper());
    }

    VampireClass(
            PlayerTargetResolver targetResolver,
            VampireDispatchLandingValidator landingValidator,
            PrivateGlowingSession.Presenter glowingPresenter
    ) {
        this.targetResolver = Objects.requireNonNull(targetResolver, "targetResolver");
        this.landingValidator = Objects.requireNonNull(landingValidator, "landingValidator");
        this.glowingPresenter = Objects.requireNonNull(glowingPresenter, "glowingPresenter");
    }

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
        return List.of(new VampireListener());
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        finishSense(context.playerId());
    }

    @Override
    public void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(senseSessions.keySet())) {
            finishSense(playerId);
        }
        for (UUID batId : new ArrayList<>(deathBats.keySet())) {
            finishBat(batId);
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.VAMPIRE);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Vampire is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = VampireSettings.from(
                    checked.configs().forClass(OfficialClassIds.VAMPIRE));
        }
    }

    private void tryTransferHealth(EntityDamageByEntityEvent event, Player vampire, Player target) {
        if (!VampireRules.isDirectMelee(event.getCause())
                || event.getFinalDamage() <= 0.0D
                || settings.healthTransfer() <= 0.0D
                || !isEligibleEnemy(vampire, target)
                || !environment.random().roll(VampireRules.drainChance(
                vampire.getWorld().isDayTime(), settings))) {
            return;
        }

        FinalDamageScaler.add(event, settings.healthTransfer());
        vampire.setHealth(Math.min(
                vampire.getHealth() + settings.healthTransfer(),
                maximumHealth(vampire)));
    }

    private void activateBloodSense(Player vampire) {
        CooldownKey cooldown = bloodSenseCooldown(vampire.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    vampire, "Blood Sense", environment.cooldowns().remaining(cooldown));
            return;
        }

        List<Player> targets = Bukkit.getOnlinePlayers().stream()
                .filter(target -> isBloodSenseTarget(vampire, target))
                .map(Player.class::cast)
                .toList();
        finishSense(vampire.getUniqueId());
        int durationTicks = durationTicks(settings.bloodSenseDuration());
        SenseSession session = new SenseSession(new PrivateGlowingSession(
                vampire, targets, durationTicks, glowingPresenter));
        senseSessions.put(vampire.getUniqueId(), session);
        session.runtimeResource = environment.players().runtime(vampire.getUniqueId()).track(
                ResourceLifetime.ACTIVE_CLASS,
                () -> finishSense(vampire.getUniqueId()));
        session.expiryTask = environment.scheduler().runLater(
                durationTicks,
                () -> finishSense(vampire.getUniqueId()));
        environment.cooldowns().start(cooldown, settings.bloodSenseCooldown());
        vampire.sendActionBar(Component.text(
                targets.isEmpty()
                        ? "Blood Sense found no enemies."
                        : "Blood Sense revealed " + targets.size() + " enem"
                        + (targets.size() == 1 ? "y." : "ies."),
                NamedTextColor.DARK_RED));
    }

    private void activateDispatch(Player vampire) {
        CooldownKey cooldown = dispatchCooldown(vampire.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    vampire, "Insidious Dispatch", environment.cooldowns().remaining(cooldown));
            return;
        }
        if (environment.movementStatuses().isImmobilized(vampire.getUniqueId())) {
            vampire.sendActionBar(Component.text(
                    "You cannot dispatch while immobilized.", NamedTextColor.RED));
            return;
        }

        Optional<Player> selected = targetResolver.findTarget(
                vampire, settings.dispatchRangeBlocks());
        if (selected.isEmpty()) {
            vampire.sendActionBar(Component.text("No enemy in sight.", NamedTextColor.RED));
            return;
        }
        Player target = selected.orElseThrow();
        if (!isEligibleEnemy(vampire, target)) {
            vampire.sendActionBar(Component.text(
                    "That player cannot be dispatched.", NamedTextColor.RED));
            return;
        }
        if (!VampireRules.isBehindTarget(
                vampire.getLocation(),
                target.getLocation(),
                settings.dispatchMaximumRearAngleDegrees())) {
            vampire.sendActionBar(Component.text(
                    "The enemy must be facing away from you.", NamedTextColor.RED));
            return;
        }

        Optional<Location> landing = landingValidator.destination(
                vampire, target, settings.dispatchBehindDistance());
        if (landing.isEmpty()) {
            vampire.sendActionBar(Component.text(
                    "There is no safe space behind that enemy.", NamedTextColor.RED));
            return;
        }
        if (!vampire.teleport(landing.orElseThrow(), PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            vampire.sendActionBar(Component.text(
                    "Insidious Dispatch was prevented.", NamedTextColor.RED));
            return;
        }

        environment.cooldowns().start(cooldown, settings.dispatchCooldown());
        vampire.sendActionBar(Component.text(
                "Dispatched behind " + target.getName() + ".", NamedTextColor.DARK_RED));
    }

    private boolean isBloodSenseTarget(Player vampire, Player target) {
        return isEligibleEnemy(vampire, target)
                && vampire.canSee(target)
                && !target.hasPotionEffect(PotionEffectType.INVISIBILITY)
                && VampireRules.withinBloodSense(
                vampire.getLocation(),
                target.getLocation(),
                settings.bloodSenseHorizontalRange(),
                settings.bloodSenseVerticalRange());
    }

    private boolean isEligibleEnemy(Player vampire, Player target) {
        return !vampire.equals(target)
                && target.isOnline()
                && target.isValid()
                && !target.isDead()
                && target.getHealth() > 0.0D
                && target.getGameMode() != GameMode.SPECTATOR
                && environment.teams().areEnemies(
                vampire.getUniqueId(), target.getUniqueId());
    }

    private void finishSense(UUID playerId) {
        SenseSession session = senseSessions.remove(playerId);
        if (session == null) {
            return;
        }
        if (session.expiryTask != null) {
            session.expiryTask.cancel();
        }
        session.glowing.close();
        if (session.runtimeResource != null && !session.runtimeResource.isClosed()) {
            session.runtimeResource.close();
        }
    }

    private void spawnDeathBat(Player vampire) {
        Bat bat = vampire.getWorld().spawn(vampire.getLocation(), Bat.class);
        bat.customName(Component.text(vampire.getName()));
        bat.setCustomNameVisible(true);
        bat.setPersistent(false);
        BatSession session = new BatSession(bat);
        deathBats.put(bat.getUniqueId(), session);
        session.expiryTask = environment.scheduler().runLater(
                durationTicks(settings.deathBatDuration()),
                () -> finishBat(bat.getUniqueId()));
    }

    private void finishBat(UUID batId) {
        BatSession session = deathBats.remove(batId);
        if (session == null) {
            return;
        }
        if (session.expiryTask != null) {
            session.expiryTask.cancel();
        }
        if (session.bat.isValid()) {
            session.bat.remove();
        }
    }

    private static CooldownKey bloodSenseCooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.VAMPIRE,
                BLOOD_SENSE_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static double maximumHealth(Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.MAX_HEALTH);
        return attribute == null ? 20.0D : attribute.getValue();
    }

    private static CooldownKey dispatchCooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.VAMPIRE,
                DISPATCH_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static int durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        return Math.toIntExact(Math.max(
                1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L));
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.VAMPIRE);
        ClassItemDefinition stoneSword = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.VAMPIRE, "sword"),
                "minecraft:stone_sword",
                1,
                "Stone Sword",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition nightVision = new ClassItemDefinition(
                ClassItemId.of(OfficialClassIds.VAMPIRE, "night_vision"),
                "minecraft:potion",
                1,
                "Potion of Night Vision",
                List.of(),
                Map.of(),
                false,
                Optional.of(new PotionItemData("minecraft:night_vision")),
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition bloodSense = ClassItemDefinition.simple(
                BLOOD_SENSE,
                "minecraft:music_disc_blocks",
                1,
                "Blood Sense",
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition dispatch = ClassItemDefinition.simple(
                INSIDIOUS_DISPATCH,
                "minecraft:black_dye",
                1,
                "Insidious Dispatch",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.VAMPIRE,
                List.of(
                        new LoadoutEntry(stoneSword, new InventoryPosition(0)),
                        new LoadoutEntry(nightVision, new InventoryPosition(4)),
                        new LoadoutEntry(bloodSense, new InventoryPosition(5)),
                        new LoadoutEntry(dispatch, new InventoryPosition(6)))));
    }

    private final class VampireListener implements Listener {
        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onDamage(EntityDamageByEntityEvent event) {
            if (!(event.getDamager() instanceof Player vampire)
                    || !(event.getEntity() instanceof Player target)
                    || !environment.activeClassGuard().isActive(
                    vampire, OfficialClassIds.VAMPIRE)) {
                return;
            }
            tryTransferHealth(event, vampire, target);
        }

        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.VAMPIRE)) {
                return;
            }
            Action action = event.getAction();
            if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
                return;
            }
            boolean bloodSense = environment.itemTagger().is(event.getItem(), BLOOD_SENSE);
            boolean dispatch = environment.itemTagger().is(event.getItem(), INSIDIOUS_DISPATCH);
            if (!bloodSense && !dispatch) {
                return;
            }
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            if (bloodSense) {
                activateBloodSense(event.getPlayer());
            } else {
                activateDispatch(event.getPlayer());
            }
        }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onPlayerDeath(PlayerDeathEvent event) {
            Player player = event.getPlayer();
            if (environment.activeClassGuard().isActive(
                    player, OfficialClassIds.VAMPIRE)) {
                spawnDeathBat(player);
            }
            finishSense(player.getUniqueId());
        }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onPlayerQuit(PlayerQuitEvent event) {
            finishSense(event.getPlayer().getUniqueId());
        }
    }

    private static final class SenseSession {
        private final PrivateGlowingSession glowing;
        private RuntimeResource runtimeResource;
        private ScheduledTask expiryTask;

        private SenseSession(PrivateGlowingSession glowing) {
            this.glowing = glowing;
        }
    }

    private static final class BatSession {
        private final Bat bat;
        private ScheduledTask expiryTask;

        private BatSession(Bat bat) {
            this.bat = bat;
        }
    }
}
