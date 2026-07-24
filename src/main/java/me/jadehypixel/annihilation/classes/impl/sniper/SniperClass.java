package me.jadehypixel.annihilation.classes.impl.sniper;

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
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/** Current Shotbow Sniper: convertible Compound Bows and straight full-draw shots. */
public final class SniperClass implements AnnihilationClass {
    public static final ClassItemId COMPOUND_BOW =
            ClassItemId.of(OfficialClassIds.SNIPER, "compound_bow");
    public static final ClassItemId ARROWS =
            ClassItemId.of(OfficialClassIds.SNIPER, "arrows");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.SNIPER,
            "Sniper",
            "minecraft:arrow",
            "Convert Bows into Compound Bows for fast, perfectly straight shots.",
            List.of(
                    "Left-click a Bow to convert it and toggle Normal or Sniper mode.",
                    "Sniper shots require a full draw, travel at 2.5x velocity, and do not drop.",
                    "Each shot has heavy deterministic durability cost and slight recoil."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/Sniper"),
                    ClassSource.of(
                            "Official 2017 Class Update",
                            "https://shotbow.net/forum/threads/class-update.373123/"),
                    ClassSource.of(
                            "Official Winter 2019 update",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Gentle Iridium 2.12.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-gentle-iridium-2-12-0.410923/")));
    private final ClassLoadout loadout = createLoadout();
    private ClassEnvironment environment;
    private SniperBowAbility bowAbility;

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
        return List.of(bowAbility);
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (bowAbility != null) {
            bowAbility.onUnequip(context.playerId());
        }
    }

    @Override
    public void onRoundEnd() {
        if (bowAbility != null) {
            bowAbility.onRoundEnd();
        }
    }

    SniperBowMode mode(ItemStack bow) {
        return Objects.requireNonNull(bowAbility, "Sniper is not initialized").mode(bow);
    }

    int trackedProjectileCount() {
        return bowAbility == null ? 0 : bowAbility.trackedProjectileCount();
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Sniper is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        bowAbility = new SniperBowAbility(
                checked,
                SniperSettings.from(checked.configs().forClass(OfficialClassIds.SNIPER)),
                COMPOUND_BOW);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.SNIPER);
        ClassItemDefinition bow = new ClassItemDefinition(
                COMPOUND_BOW,
                "minecraft:bow",
                1,
                "Compound Bow",
                List.of("Left-click to toggle Sniper mode."),
                java.util.Map.of(),
                false,
                java.util.Optional.empty(),
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition arrows = ClassItemDefinition.simple(
                ARROWS,
                "minecraft:arrow",
                32,
                "Arrows",
                ClassItemPolicy.passiveSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.SNIPER,
                List.of(
                        new LoadoutEntry(bow, new InventoryPosition(4)),
                        new LoadoutEntry(arrows, new InventoryPosition(5)))));
    }
}
