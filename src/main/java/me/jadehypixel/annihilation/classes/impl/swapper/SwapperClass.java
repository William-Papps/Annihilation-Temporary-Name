package me.jadehypixel.annihilation.classes.impl.swapper;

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
import me.jadehypixel.annihilation.movement.PlayerPositionSwapService;
import me.jadehypixel.annihilation.movement.TimedFallDamageImmunityTracker;
import me.jadehypixel.annihilation.targeting.PlayerTargetResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.Sound;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;

public final class SwapperClass implements AnnihilationClass {
    public static final ClassItemId SWAPPER =
            ClassItemId.of(OfficialClassIds.SWAPPER, "swapper");

    private static final String ABILITY_COOLDOWN_ID = "swap";
    private static final String TARGET_IMMUNITY_ID = "target_immunity";
    private static final int ABSORPTION_AMPLIFIER = 1;
    private static final int SLOWNESS_AMPLIFIER = 1;
    private static final long KNOCKBACK_IMMUNITY_NANOS = Duration.ofSeconds(1).toNanos();

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.SWAPPER,
            "Swapper",
            "minecraft:music_disc_cat",
            "Exchange positions with an enemy and turn their footing against them.",
            List.of(
                    "Right-click a visible enemy within 20 blocks to exchange positions.",
                    "Both gain Absorption II; the target is slowed and protected from falls.",
                    "The origin must satisfy Shotbow's trap-safety rules."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Swapper"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Annihilation 5.0.0 update",
                            "https://shotbow.net/forum/threads/annihilation-base-1-21-10-update-5-0-0.432382/")));
    private final ClassLoadout loadout = createLoadout();
    private final PlayerTargetResolver targetResolver;
    private final SwapperOriginValidator originValidator;
    private final PlayerPositionSwapService swapService;
    private TimedFallDamageImmunityTracker fallProtections;
    private ClassEnvironment environment;
    private SwapperSettings settings;
    private final Map<UUID, Long> knockbackImmunityUntil = new HashMap<>();

    public SwapperClass() {
        this(
                PlayerTargetResolver.lineOfSight(),
                SwapperOriginValidator.paper(),
                new PlayerPositionSwapService());
    }

    SwapperClass(
            PlayerTargetResolver targetResolver,
            SwapperOriginValidator originValidator,
            PlayerPositionSwapService swapService
    ) {
        this.targetResolver = Objects.requireNonNull(targetResolver, "targetResolver");
        this.originValidator = Objects.requireNonNull(originValidator, "originValidator");
        this.swapService = Objects.requireNonNull(swapService, "swapService");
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
    public boolean ownsCooldown(
            ClassItemId itemId,
            String cooldownId,
            UUID playerId
    ) {
        return AnnihilationClass.super.ownsCooldown(
                itemId, cooldownId, playerId)
                || itemId.equals(SWAPPER)
                && cooldownId.equals("swap");
    }

    @Override
    public Collection<? extends Listener> listeners(ClassEnvironment environment) {
        initialize(environment);
        return List.of(new SwapperListener());
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        // Successful swap benefits belong to their recipients and survive class changes.
    }

    @Override
    public void onRoundEnd() {
        if (fallProtections != null) {
            fallProtections.clear();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.SWAPPER);
        }
        knockbackImmunityUntil.clear();
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Swapper is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = SwapperSettings.from(
                    checked.configs().forClass(OfficialClassIds.SWAPPER));
            fallProtections = new TimedFallDamageImmunityTracker(
                    checked.fallDamageImmunities(), checked.scheduler());
        }
    }

    private void activate(Player caster) {
        CooldownKey abilityCooldown = abilityCooldown(caster.getUniqueId());
        if (!environment.cooldowns().isReady(abilityCooldown)) {
            environment.cooldownDisplay().show(
                    caster, "Swapper", environment.cooldowns().remaining(abilityCooldown));
            return;
        }
        if (!originValidator.isLegal(caster)) {
            caster.sendActionBar(Component.text(
                    "You cannot swap from this position.", NamedTextColor.RED));
            return;
        }

        Optional<Player> selected = targetResolver.findTarget(
                caster, settings.targetRangeBlocks());
        if (selected.isEmpty()) {
            caster.sendActionBar(Component.text(
                    "No enemy in sight.", NamedTextColor.RED));
            return;
        }
        Player target = selected.orElseThrow();
        if (!target.isValid()
                || target.isDead()
                || !environment.teams().areEnemies(
                caster.getUniqueId(), target.getUniqueId())) {
            caster.sendActionBar(Component.text(
                    "That player cannot be swapped.", NamedTextColor.RED));
            return;
        }
        if (target.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
            caster.sendActionBar(Component.text(
                    "Invisible enemies cannot be swapped.", NamedTextColor.RED));
            return;
        }
        if (environment.movementStatuses().isMovementImmune(target.getUniqueId())) {
            caster.sendActionBar(Component.text(
                    "That enemy is immune to movement abilities.", NamedTextColor.RED));
            return;
        }
        CooldownKey targetImmunity = targetImmunity(target.getUniqueId());
        if (!environment.cooldowns().isReady(targetImmunity)) {
            caster.sendActionBar(Component.text(
                    "That enemy was just swapped.", NamedTextColor.RED));
            return;
        }

        PlayerPositionSwapService.SwapResult result = swapService.swap(caster, target);
        if (result != PlayerPositionSwapService.SwapResult.SUCCESS) {
            caster.sendActionBar(Component.text(
                    result == PlayerPositionSwapService.SwapResult.ROLLBACK_FAILED
                            ? "The swap was interrupted and could not be rolled back safely."
                            : "The swap was interrupted.",
                    NamedTextColor.RED));
            return;
        }

        environment.cooldowns().start(abilityCooldown, settings.abilityCooldown());
        environment.cooldowns().start(targetImmunity, settings.targetSwapImmunity());
        applyEffect(caster, PotionEffectType.ABSORPTION,
                settings.absorptionDuration(), ABSORPTION_AMPLIFIER);
        applyEffect(target, PotionEffectType.ABSORPTION,
                settings.absorptionDuration(), ABSORPTION_AMPLIFIER);
        applyEffect(target, PotionEffectType.SLOWNESS,
                settings.targetSlownessDuration(), SLOWNESS_AMPLIFIER);
        startFallProtection(target.getUniqueId());
        long immunityDeadline = System.nanoTime() + KNOCKBACK_IMMUNITY_NANOS;
        knockbackImmunityUntil.put(caster.getUniqueId(), immunityDeadline);
        knockbackImmunityUntil.put(target.getUniqueId(), immunityDeadline);

        caster.playSound(caster.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.9F, 1.25F);
        target.playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.9F, 0.8F);

        caster.sendActionBar(Component.text(
                "Swapped with " + target.getName() + ".", NamedTextColor.GREEN));
        target.sendActionBar(Component.text(
                "You were swapped by " + caster.getName() + ".", NamedTextColor.RED));
    }

    private void applyEffect(
            Player player,
            PotionEffectType type,
            Duration duration,
            int amplifier
    ) {
        player.addPotionEffect(new PotionEffect(
                type,
                durationTicks(duration),
                amplifier,
                false,
                true,
                true));
    }

    private void startFallProtection(UUID playerId) {
        fallProtections.grant(
                playerId, durationTicks(settings.targetFallImmunity()));
    }

    private void finishFallProtection(UUID playerId) {
        fallProtections.revoke(playerId);
    }

    private static int durationTicks(Duration duration) {
        return Math.toIntExact(duration.toMillis() / 50L);
    }

    private static CooldownKey abilityCooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.SWAPPER,
                ABILITY_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static CooldownKey targetImmunity(UUID targetId) {
        return new CooldownKey(
                OfficialClassIds.SWAPPER,
                TARGET_IMMUNITY_ID,
                CooldownScope.TARGET,
                targetId.toString());
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.SWAPPER);
        ClassItemDefinition item = ClassItemDefinition.simple(
                SWAPPER,
                "minecraft:music_disc_cat",
                1,
                "Swapper",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.SWAPPER,
                List.of(new LoadoutEntry(item, new InventoryPosition(4)))));
    }

    private final class SwapperListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.SWAPPER)
                    || !environment.itemTagger().is(event.getItem(), SWAPPER)) {
                return;
            }
            Action action = event.getAction();
            if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
                return;
            }
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            activate(event.getPlayer());
        }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onPlayerDeath(PlayerDeathEvent event) {
            finishFallProtection(event.getPlayer().getUniqueId());
        }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onPlayerQuit(PlayerQuitEvent event) {
            finishFallProtection(event.getPlayer().getUniqueId());
            knockbackImmunityUntil.remove(event.getPlayer().getUniqueId());
        }

        @EventHandler(priority = EventPriority.HIGHEST)
        public void onVelocity(PlayerVelocityEvent event) {
            Long deadline = knockbackImmunityUntil.get(event.getPlayer().getUniqueId());
            if (deadline == null) {
                return;
            }
            if (deadline - System.nanoTime() <= 0L) {
                knockbackImmunityUntil.remove(event.getPlayer().getUniqueId(), deadline);
                return;
            }
            event.setCancelled(true);
        }
    }

}
