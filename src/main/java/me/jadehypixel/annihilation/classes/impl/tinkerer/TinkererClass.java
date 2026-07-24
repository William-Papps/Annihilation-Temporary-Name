package me.jadehypixel.annihilation.classes.impl.tinkerer;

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

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Current Shotbow Tinkerer: persistent team PowerPads and book extraction. */
public final class TinkererClass implements AnnihilationClass {
    public static final ClassItemId SPEED_PAD =
            ClassItemId.of(OfficialClassIds.TINKERER, "speed_pad");
    public static final ClassItemId HASTE_PAD =
            ClassItemId.of(OfficialClassIds.TINKERER, "haste_pad");
    public static final ClassItemId BOOKS =
            ClassItemId.of(OfficialClassIds.TINKERER, "books");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.TINKERER,
            "Tinkerer",
            "minecraft:redstone_block",
            "Build persistent team PowerPads and move enchantments into books.",
            List.of(
                    "Place five tiers of PowerPad for refreshable team effects.",
                    "Friendly breaks return a pad; enemy breaks split its components 4/4.",
                    "Craft one class book with a full-durability enchanted non-armor item."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/index.php?title=Tinkerer&oldid=95653"),
                    ClassSource.of(
                            "Official 2017 Class Update",
                            "https://shotbow.net/forum/threads/class-update.373123/"),
                    ClassSource.of(
                            "Official update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Autumn 2019 update",
                            "https://shotbow.net/forum/threads/autumn-anni-update.397054/"),
                    ClassSource.of(
                            "Official Winter 2019 update",
                            "https://shotbow.net/forum/threads/annihilation-winter-update.398344/"),
                    ClassSource.of(
                            "Official 2020 balance update",
                            "https://shotbow.net/forum/threads/annihilation-balancing-bug-fixes-update.399553/"),
                    ClassSource.of(
                            "Official Gentle Iridium 2.12.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-gentle-iridium-2-12-0.410923/")));
    private final ClassLoadout loadout = createLoadout();
    private ClassEnvironment environment;
    private TinkererPadAbility padAbility;
    private TinkererCraftingAbility craftingAbility;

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
        return Map.of(
                "tinker_books", BOOKS.itemId(),
                "redstone_block", SPEED_PAD.itemId(),
                "coal_block", HASTE_PAD.itemId());
    }

    @Override
    public Collection<? extends Listener> listeners(ClassEnvironment supplied) {
        initialize(supplied);
        return List.of(padAbility, craftingAbility);
    }

    @Override
    public void onRoundEnd() {
        if (padAbility != null) {
            padAbility.onRoundEnd();
        }
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (padAbility != null && reason == UnequipReason.CLASS_CHANGE) {
            padAbility.removeOwnedBy(context.playerId());
        }
    }

    @Override
    public void onSelectionChangedAway(ClassPlayerContext context) {
        if (padAbility != null) {
            padAbility.removeOwnedBy(context.playerId());
        }
    }

    int padCount() {
        return padAbility == null ? 0 : padAbility.padCount();
    }

    Optional<TinkererCraftingAbility.ParsedCraft> parseCraft(
            org.bukkit.entity.Player player,
            org.bukkit.inventory.ItemStack[] matrix
    ) {
        return craftingAbility == null
                ? Optional.empty()
                : craftingAbility.parse(player, matrix);
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException(
                    "Tinkerer is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        TinkererSettings settings = TinkererSettings.from(
                checked.configs().forClass(OfficialClassIds.TINKERER));
        padAbility = new TinkererPadAbility(checked, settings);
        craftingAbility = new TinkererCraftingAbility(checked, BOOKS);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.TINKERER);
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.TINKERER,
                List.of(
                        entry("sword", "minecraft:stone_sword", 1, "Stone Sword", 0,
                                ClassItemPolicy.passiveSoulbound()),
                        entry(SPEED_PAD.itemId(), "minecraft:redstone_block", 1,
                                "Speed I PowerPad", 4, ClassItemPolicy.standardSoulbound()),
                        entry(HASTE_PAD.itemId(), "minecraft:coal_block", 1,
                                "Haste I PowerPad", 5, ClassItemPolicy.standardSoulbound()),
                        entry(BOOKS.itemId(), "minecraft:book", 10,
                                "Tinkerer Book", 6, ClassItemPolicy.standardSoulbound()))));
    }

    private static LoadoutEntry entry(
            String id,
            String material,
            int amount,
            String name,
            int slot,
            ClassItemPolicy policy
    ) {
        return new LoadoutEntry(
                ClassItemDefinition.simple(
                        ClassItemId.of(OfficialClassIds.TINKERER, id),
                        material,
                        amount,
                        name,
                        policy),
                new InventoryPosition(slot));
    }
}
