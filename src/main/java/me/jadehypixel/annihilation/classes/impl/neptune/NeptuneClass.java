package me.jadehypixel.annihilation.classes.impl.neptune;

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
import me.jadehypixel.annihilation.resource.ResourceRegenerationAware;
import org.bukkit.Location;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Current Shotbow Neptune: Ground Freeze, Tidebringer, and aquatic passives. */
public final class NeptuneClass implements AnnihilationClass, ResourceRegenerationAware {
    public static final ClassItemId GROUND_FREEZE =
            ClassItemId.of(OfficialClassIds.NEPTUNE, "ground_freeze");
    public static final ClassItemId TIDEBRINGER =
            ClassItemId.of(OfficialClassIds.NEPTUNE, "tidebringer");
    public static final ClassItemId LILY_PADS =
            ClassItemId.of(OfficialClassIds.NEPTUNE, "lily_pads");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.NEPTUNE,
            "Neptune",
            "minecraft:ice",
            "Rule the water with temporary ice paths and the Tidebringer trident.",
            List.of(
                    "Never lose air underwater and swim with enhanced control.",
                    "Toggle Ground Freeze to cross water and lava on temporary ice.",
                    "Use Tidebringer's Riptide or Curse of the Sea mode."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Neptune"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Gentle Iridium 2.12.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-gentle-iridium-2-12-0.410923/"),
                    ClassSource.of(
                            "Official Obvious Osmium 2.16.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-obvious-osmium-2-16-0.415696/"),
                    ClassSource.of(
                            "Official Chunky Arsenic 4.1.0 update",
                            "https://shotbow.net/forum/portal/?page=11"),
                    ClassSource.of(
                            "Official Annihilation Base 5.0.0 update",
                            "https://shotbow.net/forum/threads/annihilation-base-1-21-10-update-5-0-0.432382/")));
    private final NeptuneEnvironmentProbe probe;
    private final ClassLoadout loadout = createLoadout();
    private ClassEnvironment environment;
    private NeptuneGroundFreezeAbility groundFreeze;
    private NeptuneTidebringerAbility tidebringer;
    private NeptuneAquaticAbility aquatic;

    public NeptuneClass() {
        this(NeptuneEnvironmentProbe.paper());
    }

    NeptuneClass(NeptuneEnvironmentProbe probe) {
        this.probe = Objects.requireNonNull(probe, "probe");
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
        return List.of(groundFreeze, tidebringer, aquatic);
    }

    @Override
    public void onEquip(ClassPlayerContext context) {
        if (aquatic != null) {
            aquatic.onEquip(context.playerId());
        }
        if (tidebringer != null) {
            tidebringer.onEquip(context.playerId());
        }
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (groundFreeze != null) {
            groundFreeze.onUnequip(context.playerId());
        }
        if (tidebringer != null) {
            tidebringer.onUnequip(context.playerId());
        }
    }

    @Override
    public void onResourceRegeneration(Location location) {
        if (groundFreeze != null) {
            groundFreeze.onResourceRegeneration(location);
        }
    }

    @Override
    public void onRoundEnd() {
        if (groundFreeze != null) {
            groundFreeze.onRoundEnd();
        }
        if (tidebringer != null) {
            tidebringer.onRoundEnd();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.NEPTUNE);
        }
    }

    boolean groundFreezeEnabled(UUID playerId) {
        return groundFreeze != null && groundFreeze.isEnabled(playerId);
    }

    int frozenBlockCount() {
        return groundFreeze == null ? 0 : groundFreeze.frozenBlockCount();
    }

    NeptuneTidebringerAbility.TideMode tideMode(ItemStack item) {
        return Objects.requireNonNull(tidebringer, "Tidebringer is not initialized").mode(item);
    }

    int trackedProjectileCount() {
        return tidebringer == null ? 0 : tidebringer.trackedProjectileCount();
    }

    int activeCurseCount() {
        return tidebringer == null ? 0 : tidebringer.activeCurseCount();
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Neptune is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        NeptuneSettings settings = NeptuneSettings.from(
                checked.configs().forClass(OfficialClassIds.NEPTUNE));
        groundFreeze = new NeptuneGroundFreezeAbility(
                checked, settings, GROUND_FREEZE, probe);
        tidebringer = new NeptuneTidebringerAbility(
                checked, settings, TIDEBRINGER, probe);
        aquatic = new NeptuneAquaticAbility(checked, settings, probe);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.NEPTUNE);
        ClassItemDefinition sword = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.NEPTUNE, "sword"),
                "minecraft:stone_sword",
                1,
                "Stone Sword",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition groundFreeze = new ClassItemDefinition(
                GROUND_FREEZE,
                "minecraft:ice",
                1,
                "Ground Freeze",
                List.of("Right-click to toggle temporary ice paths."),
                Map.of(),
                false,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition tidebringer = new ClassItemDefinition(
                TIDEBRINGER,
                "minecraft:trident",
                1,
                "Tidebringer",
                List.of(
                        "Mode: Riptide",
                        "Left-click to change mode; right-click and hold to use."),
                Map.of("minecraft:riptide", 3),
                true,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition lilyPads = ClassItemDefinition.simple(
                LILY_PADS,
                "minecraft:lily_pad",
                10,
                "Lily Pads",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.NEPTUNE,
                List.of(
                        new LoadoutEntry(sword, new InventoryPosition(0)),
                        new LoadoutEntry(groundFreeze, new InventoryPosition(4)),
                        new LoadoutEntry(tidebringer, new InventoryPosition(5)),
                        new LoadoutEntry(lilyPads, new InventoryPosition(6)))));
    }
}
