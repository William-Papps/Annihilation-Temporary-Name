package me.jadehypixel.annihilation.classes.impl.alchemist;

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
import me.jadehypixel.annihilation.classes.unlock.RankOrPurchase;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

public final class AlchemistClass implements AnnihilationClass {
    public static final ClassItemId BREWING_STAND =
            ClassItemId.of(OfficialClassIds.ALCHEMIST, "brewing_stand");
    public static final ClassItemId TOME =
            ClassItemId.of(OfficialClassIds.ALCHEMIST, "tome");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.ALCHEMIST,
            "Alchemist",
            "minecraft:brewing_stand",
            "Create ingredients, brew privately, and upgrade dusted potions.",
            List.of(
                    "Open the Alchemist's Tome for one to three weighted ingredients every 90 seconds.",
                    "Use a private brewing stand that brews in half the normal time.",
                    "Upgrade dusted potions into soulbound, class-bound Enhanced Potions."),
            new RankOrPurchase(5_000, 15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/Alchemist"),
                    ClassSource.of(
                            "Official Nexus Update",
                            "https://shotbow.net/forum/threads/nexus-update.378994/"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official 2020 balance and bug-fix update",
                            "https://shotbow.net/forum/threads/annihilation-balancing-bug-fixes-update.399553/"),
                    ClassSource.of(
                            "Official Annihilation shop and enhanced-potion costs",
                            "https://wiki.shotbow.net/Annihilation_Shops"))
    );
    private final ClassLoadout loadout = createLoadout();
    private ClassEnvironment environment;
    private AlchemistTomeAbility tomeAbility;
    private AlchemistPrivateStandAbility standAbility;
    private AlchemistEnhancedBrewing enhancedBrewing;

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
        return List.of(tomeAbility, standAbility, enhancedBrewing);
    }

    @Override
    public void onUnequip(ClassPlayerContext player, UnequipReason reason) {
        if (environment == null) {
            return;
        }
        tomeAbility.onUnequip(player.playerId());
        standAbility.onUnequip(player.playerId());
        enhancedBrewing.onUnequip(player.playerId());
    }

    @Override
    public void onRoundEnd() {
        if (environment == null) {
            return;
        }
        tomeAbility.onRoundEnd();
        standAbility.onRoundEnd();
    }

    int placedStandCount() {
        return standAbility == null ? 0 : standAbility.placedStandCount();
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException(
                    "Alchemist is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        AlchemistSettings settings = AlchemistSettings.from(
                checked.configs().forClass(OfficialClassIds.ALCHEMIST));
        tomeAbility = new AlchemistTomeAbility(checked, settings, TOME);
        ClassItemDefinition stand = loadout.require(BREWING_STAND).item();
        standAbility = new AlchemistPrivateStandAbility(checked, settings, stand);
        enhancedBrewing = new AlchemistEnhancedBrewing(checked, settings);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.ALCHEMIST);
        ClassItemDefinition stand = ClassItemDefinition.simple(
                BREWING_STAND,
                "minecraft:brewing_stand",
                1,
                "Alchemist's Brewing Stand",
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition tome = ClassItemDefinition.simple(
                TOME,
                "minecraft:enchanted_book",
                1,
                "Alchemist's Tome",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.ALCHEMIST,
                List.of(
                        new LoadoutEntry(stand, new InventoryPosition(4)),
                        new LoadoutEntry(tome, new InventoryPosition(5)))));
    }
}
