package me.jadehypixel.annihilation.classes.impl.robinhood;

import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.ClassSource;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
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
import org.bukkit.entity.Horse;
import org.bukkit.event.Listener;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/** Current Shotbow Robin Hood: persistent-health Steed and Aerial Agility. */
public final class RobinHoodClass implements AnnihilationClass {
    public static final ClassItemId STEED =
            ClassItemId.of(OfficialClassIds.ROBIN_HOOD, "steed");
    public static final ClassItemId AERIAL_AGILITY =
            ClassItemId.of(OfficialClassIds.ROBIN_HOOD, "aerial_agility");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.ROBIN_HOOD,
            "Robin Hood",
            "minecraft:leather_horse_armor",
            "Lead the charge on a resilient steed and glide safely from heights.",
            List.of(
                    "Summon and dismiss a fast, high-jumping steed whose health carries over.",
                    "Only enemies can harm the steed, and only its Robin Hood can ride it.",
                    "Use Aerial Agility for ten seconds of cancellable Slow Falling."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/Robin_Hood"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/")));
    private final ClassLoadout loadout = createLoadout();
    private final Predicate<PotionEffectType> negativeEffect;
    private ClassEnvironment environment;
    private RobinHoodSteedAbility steed;
    private RobinHoodAerialAgilityAbility aerialAgility;

    public RobinHoodClass() {
        this(type -> RobinHoodRules.isNegativeEffect(type.getCategory()));
    }

    RobinHoodClass(Predicate<PotionEffectType> negativeEffect) {
        this.negativeEffect = Objects.requireNonNull(negativeEffect, "negativeEffect");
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
            java.util.UUID playerId
    ) {
        return AnnihilationClass.super.ownsCooldown(
                itemId, cooldownId, playerId)
                || itemId.equals(STEED)
                && (cooldownId.equals("steed_death")
                || cooldownId.equals("steed_remount"));
    }

    @Override
    public Collection<? extends Listener> listeners(ClassEnvironment supplied) {
        initialize(supplied);
        return List.of(steed, aerialAgility);
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (steed != null) {
            steed.onUnequip(context.playerId());
        }
        if (aerialAgility != null) {
            aerialAgility.onUnequip(context.playerId(), reason);
        }
    }

    @Override
    public void onRoundEnd() {
        if (steed != null) {
            steed.onRoundEnd();
        }
        if (aerialAgility != null) {
            aerialAgility.onRoundEnd();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.ROBIN_HOOD);
        }
    }

    Optional<Horse> activeSteed(UUID ownerId) {
        return steed == null ? Optional.empty() : steed.activeSteed(ownerId);
    }

    double retainedSteedHealth(UUID ownerId) {
        return Objects.requireNonNull(steed, "Steed is not initialized")
                .retainedHealth(ownerId);
    }

    Duration steedDeathCooldownRemaining(UUID ownerId) {
        return Objects.requireNonNull(steed, "Steed is not initialized")
                .deathCooldownRemaining(ownerId);
    }

    boolean aerialAgilityActive(UUID playerId) {
        return aerialAgility != null && aerialAgility.isActive(playerId);
    }

    Duration aerialAgilityCooldownRemaining(UUID playerId) {
        return Objects.requireNonNull(aerialAgility, "Aerial Agility is not initialized")
                .cooldownRemaining(playerId);
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException(
                    "Robin Hood is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        RobinHoodSettings settings = RobinHoodSettings.from(
                checked.configs().forClass(OfficialClassIds.ROBIN_HOOD));
        steed = new RobinHoodSteedAbility(checked, settings, STEED, negativeEffect);
        aerialAgility = new RobinHoodAerialAgilityAbility(
                checked, settings, AERIAL_AGILITY);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.ROBIN_HOOD);
        ClassItemDefinition steed = new ClassItemDefinition(
                STEED,
                "minecraft:leather_horse_armor",
                1,
                "Steed",
                List.of("Right-click to summon or dismiss your steed."),
                Map.of(),
                false,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition aerialAgility = new ClassItemDefinition(
                AERIAL_AGILITY,
                "minecraft:paper",
                1,
                "Aerial Agility",
                List.of("Right-click to gain or cancel Slow Falling."),
                Map.of(),
                false,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.ROBIN_HOOD,
                List.of(
                        new LoadoutEntry(steed, new InventoryPosition(4)),
                        new LoadoutEntry(aerialAgility, new InventoryPosition(5)))));
    }
}
