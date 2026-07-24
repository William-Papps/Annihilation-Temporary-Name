package me.jadehypixel.annihilation.classes.impl.ninja;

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
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Current Shotbow Ninja: silent movement, smoke control, shurikens, and Ascension. */
public final class NinjaClass implements AnnihilationClass {
    public static final ClassItemId SMOKE_BOMB =
            ClassItemId.of(OfficialClassIds.NINJA, "smoke_bomb");
    public static final ClassItemId SHURIKEN =
            ClassItemId.of(OfficialClassIds.NINJA, "shuriken");
    public static final ClassItemId MASTERFUL_ASCENSION =
            ClassItemId.of(OfficialClassIds.NINJA, "masterful_ascension");

    private static final ClassItemDefinition RETURNED_SHURIKEN = shurikenDefinition(1);

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.NINJA,
            "Ninja",
            "minecraft:firework_star",
            "Ambush groups with smoke and pressure fleeing enemies with Shurikens.",
            List.of(
                    "Your footsteps cannot be heard by nearby players.",
                    "Smoke blinds and slows enemies while granting teammates Speed II.",
                    "Throw physical or magic Shuriken volleys and toggle Jump Boost II."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Ninja"),
                    ClassSource.of(
                            "Official Nexus Update",
                            "https://shotbow.net/forum/threads/nexus-update.378994/"),
                    ClassSource.of(
                            "Official Winter 2019 update",
                            "https://shotbow.net/forum/threads/annihilation-winter-update.398344/"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/"),
                    ClassSource.of(
                            "Maintained AnniWiki-JP live reference for unpublished values",
                            "https://w.atwiki.jp/anni-ja/pages/64.html")));
    private final ClassLoadout loadout = createLoadout();
    private final NinjaSilentStepsAbility silentSteps = new NinjaSilentStepsAbility();
    private final NinjaProjectileLauncher projectileLauncher;
    private ClassEnvironment environment;
    private NinjaShurikenAbility shurikens;
    private NinjaSmokeBombAbility smokeBomb;
    private NinjaAscensionAbility ascension;

    public NinjaClass() {
        this(NinjaProjectileLauncher.paper());
    }

    NinjaClass(NinjaProjectileLauncher projectileLauncher) {
        this.projectileLauncher = Objects.requireNonNull(
                projectileLauncher, "projectileLauncher");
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
        return List.of(shurikens, smokeBomb, ascension);
    }

    @Override
    public void onEquip(ClassPlayerContext context) {
        Player player = Bukkit.getPlayer(context.playerId());
        if (player != null) {
            silentSteps.onEquip(player);
        }
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        UUID playerId = context.playerId();
        silentSteps.onUnequip(playerId);
        if (shurikens != null) {
            shurikens.onUnequip(playerId);
        }
        if (ascension != null) {
            ascension.onUnequip(playerId);
        }
    }

    @Override
    public void onRoundEnd() {
        silentSteps.onRoundEnd();
        if (shurikens != null) {
            shurikens.onRoundEnd();
        }
        if (smokeBomb != null) {
            smokeBomb.onRoundEnd();
        }
        if (ascension != null) {
            ascension.onRoundEnd();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.NINJA);
        }
    }

    boolean isAscensionEnabled(UUID playerId) {
        return ascension != null && ascension.isEnabled(playerId);
    }

    int trackedShurikenCount() {
        return shurikens == null ? 0 : shurikens.trackedProjectileCount();
    }

    int pendingShurikenReturnCount(UUID playerId) {
        return shurikens == null ? 0 : shurikens.pendingReturnCount(playerId);
    }

    int thrownSmokeBombCount() {
        return smokeBomb == null ? 0 : smokeBomb.thrownBombCount();
    }

    int activeSmokeFieldCount() {
        return smokeBomb == null ? 0 : smokeBomb.activeFieldCount();
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Ninja is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        NinjaSettings settings = NinjaSettings.from(
                checked.configs().forClass(OfficialClassIds.NINJA));
        shurikens = new NinjaShurikenAbility(
                checked, settings, SHURIKEN, RETURNED_SHURIKEN, projectileLauncher);
        smokeBomb = new NinjaSmokeBombAbility(
                checked, settings, SMOKE_BOMB, projectileLauncher);
        ascension = new NinjaAscensionAbility(
                checked, settings, MASTERFUL_ASCENSION);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.NINJA);
        ClassLoadout withoutShovel = new ClassLoadout(
                OfficialClassIds.NINJA,
                common.entries().stream()
                        .filter(entry -> !entry.item().id().itemId().equals("shovel"))
                        .toList());
        ClassItemDefinition sword = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.NINJA, "sword"),
                "minecraft:golden_sword",
                1,
                "Golden Sword",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition smoke = new ClassItemDefinition(
                SMOKE_BOMB,
                "minecraft:firework_star",
                1,
                "Smoke Bomb",
                List.of("Right-click to throw; left-click to cast instantly."),
                java.util.Map.of(),
                false,
                java.util.Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition shuriken = shurikenDefinition(4);
        ClassItemDefinition ascension = new ClassItemDefinition(
                MASTERFUL_ASCENSION,
                "minecraft:rabbit_foot",
                1,
                "Masterful Ascension",
                List.of("Right-click to toggle permanent Jump Boost II."),
                java.util.Map.of(),
                false,
                java.util.Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(withoutShovel, new ClassLoadout(
                OfficialClassIds.NINJA,
                List.of(
                        new LoadoutEntry(sword, new InventoryPosition(0)),
                        new LoadoutEntry(smoke, new InventoryPosition(3)),
                        new LoadoutEntry(shuriken, new InventoryPosition(4)),
                        new LoadoutEntry(ascension, new InventoryPosition(5)))));
    }

    private static ClassItemDefinition shurikenDefinition(int amount) {
        return new ClassItemDefinition(
                SHURIKEN,
                "minecraft:prismarine_crystals",
                amount,
                "Shuriken",
                List.of(
                        "Right-click for physical knockback.",
                        "Left-click for magic status effects."),
                java.util.Map.of(),
                false,
                java.util.Optional.empty(),
                ClassItemPolicy.standardSoulbound());
    }
}
