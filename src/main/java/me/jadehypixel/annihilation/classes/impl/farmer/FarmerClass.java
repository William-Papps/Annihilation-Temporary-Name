package me.jadehypixel.annihilation.classes.impl.farmer;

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
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/** Current Shotbow Farmer: renewable crops, harvest rewards, Feast, and Famine. */
public final class FarmerClass implements AnnihilationClass {
    public static final ClassItemId FAMINE =
            ClassItemId.of(OfficialClassIds.FARMER, "famine");
    public static final ClassItemId FEAST =
            ClassItemId.of(OfficialClassIds.FARMER, "feast");
    public static final ClassItemId BONE_MEAL =
            ClassItemId.of(OfficialClassIds.FARMER, "bone_meal");
    public static final ClassItemId CHEST =
            ClassItemId.of(OfficialClassIds.FARMER, "chest");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.FARMER,
            "Farmer",
            "minecraft:golden_carrot",
            "Cultivate renewable crops, feed allies, and starve nearby enemies.",
            List.of(
                    "Mature crops replant themselves and can yield rare materials.",
                    "Feast fills nearby allies' hunger; Famine drains nearby enemies.",
                    "Eating food can restore 2 health and 2 saturation."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/index.php?title=Farmer&oldid=100966"),
                    ClassSource.of(
                            "Official Nexus Update",
                            "https://shotbow.net/forum/threads/nexus-update.378994/"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Gentle Iridium 2.12.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-gentle-iridium-2-12-0.410923/")));
    private final ClassLoadout loadout = createLoadout();
    private ClassEnvironment environment;
    private FarmerAbility ability;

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
        return List.of(ability);
    }

    @Override
    public void onRoundEnd() {
        if (ability != null) {
            ability.onRoundEnd();
        }
    }

    boolean activateFeast(Player player) {
        return ability != null && ability.activateFeast(Objects.requireNonNull(player, "player"));
    }

    boolean activateFamine(Player player) {
        return ability != null && ability.activateFamine(Objects.requireNonNull(player, "player"));
    }

    int protectedCropCount() {
        return ability == null ? 0 : ability.protectedCropCount();
    }

    int famineVictimCount() {
        return ability == null ? 0 : ability.famineVictimCount();
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Farmer is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        FarmerSettings settings = FarmerSettings.from(
                checked.configs().forClass(OfficialClassIds.FARMER));
        ability = new FarmerAbility(checked, settings, FEAST, FAMINE);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.FARMER);
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.FARMER,
                List.of(
                        entry(FAMINE, "minecraft:dead_bush", 1, "Famine", 4,
                                ClassItemPolicy.standardSoulbound()),
                        entry(FEAST, "minecraft:golden_carrot", 1, "Feast", 5,
                                ClassItemPolicy.standardSoulbound()),
                        entry(ClassItemId.of(OfficialClassIds.FARMER, "hoe"),
                                "minecraft:stone_hoe", 1, "Stone Hoe", 6,
                                ClassItemPolicy.passiveSoulbound()),
                        entry(BONE_MEAL, "minecraft:bone_meal", 15, "Bone Meal", 7,
                                ClassItemPolicy.standardSoulbound()),
                        entry(CHEST, "minecraft:chest", 1, "Farmer's Chest", 9,
                                ClassItemPolicy.standardSoulbound()))));
    }

    private static LoadoutEntry entry(
            ClassItemId id,
            String material,
            int amount,
            String name,
            int slot,
            ClassItemPolicy policy
    ) {
        return new LoadoutEntry(
                ClassItemDefinition.simple(id, material, amount, name, policy),
                new InventoryPosition(slot));
    }
}
