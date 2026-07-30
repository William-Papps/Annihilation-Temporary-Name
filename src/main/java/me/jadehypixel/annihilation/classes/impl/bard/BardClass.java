package me.jadehypixel.annihilation.classes.impl.bard;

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
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Current Shotbow Bard: a persistent Buffbox with four looping area songs. */
public final class BardClass implements AnnihilationClass, ResourceRegenerationAware {
    public static final ClassItemId BUFFBOX =
            ClassItemId.of(OfficialClassIds.BARD, "buffbox");
    public static final ClassItemId RECALL =
            ClassItemId.of(OfficialClassIds.BARD, "recall");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.BARD,
            "Bard",
            "minecraft:jukebox",
            "Play a looping song that strengthens allies or hinders enemies.",
            List.of(
                    "Place a persistent Buffbox and right-click it to choose one of four songs.",
                    "Songs affect players through walls in a 15-block radius.",
                    "Recall or break your box to replace it after a short cooldown."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/index.php?title=Bard&oldid=93949"),
                    ClassSource.of(
                            "Official update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Gentle Iridium 2.12.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-gentle-iridium-2-12-0.410923/"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/")));
    private final ClassLoadout loadout = createLoadout();
    private ClassEnvironment environment;
    private BardBoxAbility boxes;
    private BardWeaknessCompensation weaknessCompensation;

    @Override
    public ClassMetadata metadata() {
        return metadata;
    }

    @Override
    public ClassLoadout loadout() {
        return loadout;
    }

    @Override
    public Map<String, String> legacyItemIdAliases() {
        return Map.of();
    }

    @Override
    public Collection<? extends Listener> listeners(ClassEnvironment supplied) {
        initialize(supplied);
        return List.of(boxes, weaknessCompensation);
    }

    @Override
    public void onResourceRegeneration(Location location) {
        if (boxes != null) {
            boxes.onResourceRegeneration(location);
        }
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (boxes != null && reason == UnequipReason.CLASS_CHANGE) {
            boxes.removeOwnedBy(context.playerId());
        }
    }

    @Override
    public void onSelectionChangedAway(ClassPlayerContext context) {
        if (boxes != null) {
            boxes.removeOwnedBy(context.playerId());
        }
    }

    @Override
    public void onRoundEnd() {
        if (boxes != null) {
            boxes.onRoundEnd();
        }
    }

    int boxCount() {
        return boxes == null ? 0 : boxes.boxCount();
    }

    Optional<BardSong> activeSong(UUID ownerId) {
        return boxes == null ? Optional.empty() : boxes.activeSong(ownerId);
    }

    boolean selectSong(Player player, BardSong song) {
        return boxes != null && boxes.selectSong(player, song);
    }

    void pulseEffects() {
        if (boxes != null) {
            boxes.pulseEffects();
        }
    }

    double weaknessCompensation(UUID playerId) {
        return weaknessCompensation != null && weaknessCompensation.isTracking(playerId)
                ? weaknessCompensation.compensationAmount()
                : 0.0D;
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Bard is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        BardSettings settings = BardSettings.from(
                checked.configs().forClass(OfficialClassIds.BARD));
        weaknessCompensation = new BardWeaknessCompensation(checked, settings);
        boxes = new BardBoxAbility(
                checked,
                settings,
                buffboxDefinition(),
                RECALL,
                weaknessCompensation);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.BARD);
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.BARD,
                List.of(
                        new LoadoutEntry(
                                buffboxDefinition(),
                                new InventoryPosition(3)),
                        new LoadoutEntry(
                                new ClassItemDefinition(
                                        RECALL,
                                        "minecraft:ender_eye",
                                        1,
                                        "Recall Buffbox",
                                        List.of("Right-click to recall your placed Buffbox."),
                                        Map.of(),
                                        false,
                                        Optional.empty(),
                                        ClassItemPolicy.utilitySoulbound()),
                                new InventoryPosition(4)))));
    }

    private static ClassItemDefinition buffboxDefinition() {
        return new ClassItemDefinition(
                BUFFBOX,
                "minecraft:jukebox",
                1,
                "Buffbox",
                List.of("Place and right-click it to select a song."),
                Map.of(),
                true,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
    }
}
