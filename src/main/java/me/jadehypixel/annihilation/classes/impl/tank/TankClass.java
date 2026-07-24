package me.jadehypixel.annihilation.classes.impl.tank;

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
import me.jadehypixel.annihilation.classes.item.EquipmentPosition;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.ItemHand;
import me.jadehypixel.annihilation.classes.item.LoadoutEntry;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Current Shotbow Tank: stamina stance, phalanx, Devastating Edge, and charge. */
public final class TankClass implements AnnihilationClass {
    public static final ClassItemId DEFENSIVE_SHIELD =
            ClassItemId.of(OfficialClassIds.TANK, "shield");
    public static final ClassItemId SHIELD_CHARGE =
            ClassItemId.of(OfficialClassIds.TANK, "shield_charge");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.TANK,
            "Tank",
            "minecraft:shield",
            "Absorb incoming damage, shelter allies, and break enemy lines.",
            List.of(
                    "Block with a sword and Defensive Shield to negate damage using stamina.",
                    "Your phalanx protects nearby teammates from arrows and their flames.",
                    "Hold the stance for five seconds to charge a double-damage melee hit.",
                    "Shield Charge drives through, damages, and confuses enemies."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/Tank"),
                    ClassSource.of(
                            "Official Obvious Osmium 2.16.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-obvious-osmium-2-16-0.415696/"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/")));
    private final ClassLoadout loadout = createLoadout();
    private final Predicate<Player> blockingProbe;
    private ClassEnvironment environment;
    private TankDefensiveStanceAbility defensiveStance;
    private TankShieldChargeAbility shieldCharge;

    public TankClass() {
        this(Player::isHandRaised);
    }

    TankClass(Predicate<Player> blockingProbe) {
        this.blockingProbe = Objects.requireNonNull(blockingProbe, "blockingProbe");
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
    public Collection<? extends Listener> listeners(ClassEnvironment supplied) {
        initialize(supplied);
        return List.of(defensiveStance, shieldCharge);
    }

    @Override
    public void onEquip(ClassPlayerContext context) {
        if (defensiveStance != null) {
            defensiveStance.onEquip(context.playerId());
        }
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (defensiveStance != null) {
            defensiveStance.onUnequip(context.playerId());
        }
        if (shieldCharge != null) {
            shieldCharge.onUnequip(context.playerId());
        }
    }

    @Override
    public void onRoundEnd() {
        if (defensiveStance != null) {
            defensiveStance.onRoundEnd();
        }
        if (shieldCharge != null) {
            shieldCharge.onRoundEnd();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.TANK);
        }
    }

    double stamina(UUID playerId) {
        return Objects.requireNonNull(defensiveStance, "Defensive stance is not initialized")
                .stamina(playerId);
    }

    boolean isDefending(UUID playerId) {
        return defensiveStance != null && defensiveStance.isDefending(playerId);
    }

    boolean isDevastatingEdgeReady(UUID playerId) {
        return defensiveStance != null
                && defensiveStance.isDevastatingEdgeReady(playerId);
    }

    boolean isExhausted(UUID playerId) {
        return defensiveStance != null && defensiveStance.isExhausted(playerId);
    }

    boolean isCharging(UUID playerId) {
        return shieldCharge != null && shieldCharge.isCharging(playerId);
    }

    Duration shieldChargeCooldownRemaining(UUID playerId) {
        return Objects.requireNonNull(shieldCharge, "Shield Charge is not initialized")
                .cooldownRemaining(playerId);
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Tank is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        TankSettings settings = TankSettings.from(
                checked.configs().forClass(OfficialClassIds.TANK));
        defensiveStance = new TankDefensiveStanceAbility(
                checked, settings, DEFENSIVE_SHIELD, blockingProbe);
        shieldCharge = new TankShieldChargeAbility(
                checked, settings, SHIELD_CHARGE);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.TANK);
        ClassItemDefinition sword = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.TANK, "sword"),
                "minecraft:stone_sword",
                1,
                "Stone Sword",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition shield = new ClassItemDefinition(
                DEFENSIVE_SHIELD,
                "minecraft:shield",
                1,
                "Defensive Shield",
                List.of("Hold with a sword to enter your defensive stance."),
                Map.of(),
                false,
                Optional.empty(),
                new ClassItemPolicy(
                        true,
                        true,
                        true,
                        Set.of(ItemHand.OFF_HAND)));
        ClassItemDefinition charge = new ClassItemDefinition(
                SHIELD_CHARGE,
                "minecraft:turtle_scute",
                1,
                "Shield Charge",
                List.of("Right-click to drive through enemies."),
                Map.of(),
                false,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.TANK,
                List.of(
                        new LoadoutEntry(sword, new InventoryPosition(0)),
                        new LoadoutEntry(shield, new EquipmentPosition(
                                EquipmentPosition.EquipmentSlot.OFF_HAND)),
                        new LoadoutEntry(charge, new InventoryPosition(4)))));
    }
}
