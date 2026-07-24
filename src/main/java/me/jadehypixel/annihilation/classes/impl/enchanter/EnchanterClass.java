package me.jadehypixel.annihilation.classes.impl.enchanter;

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
import me.jadehypixel.annihilation.resource.ResourceExperienceContributor;
import me.jadehypixel.annihilation.resource.ResourceExperienceModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Current Shotbow Enchanter: resource XP mastery, Intensifier, and an XP shield. */
public final class EnchanterClass implements AnnihilationClass, ResourceExperienceContributor {
    public static final ClassItemId INTENSIFIER =
            ClassItemId.of(OfficialClassIds.ENCHANTER, "intensifier");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.ENCHANTER,
            "Enchanter",
            "minecraft:enchanting_table",
            "Gather experience rapidly and spend it to strengthen gear or survive.",
            List.of(
                    "Gain twice the normal experience from gathering resources.",
                    "Intensifier boosts nearby teammates' resource experience for 30 seconds.",
                    "At 7 health, experience levels absorb incoming damage."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/index.php?title=Enchanter&oldid=100960"),
                    ClassSource.of(
                            "Official Annihilation 1.6.3 patch notes",
                            "https://shotbow.net/forum/threads/annihilation-patch-notes-1-6-3.282310/"),
                    ClassSource.of(
                            "Official Autumn Anni update",
                            "https://shotbow.net/forum/threads/autumn-anni-update.397054/"),
                    ClassSource.of(
                            "Official update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/")));
    private final ClassLoadout loadout = createLoadout();
    private ClassEnvironment environment;
    private EnchanterAbility ability;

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
    public ResourceExperienceModifier createResourceExperienceModifier(
            ClassEnvironment supplied
    ) {
        initialize(supplied);
        return ability::resourceExperienceMultiplier;
    }

    @Override
    public Collection<? extends Listener> listeners(ClassEnvironment supplied) {
        initialize(supplied);
        return List.of(ability);
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (ability != null) {
            ability.onUnequip(context.playerId());
        }
    }

    @Override
    public void onRoundEnd() {
        if (ability != null) {
            ability.onRoundEnd();
        }
    }

    boolean activateIntensifier(Player player) {
        return ability != null && ability.activate(Objects.requireNonNull(player, "player"));
    }

    int activeAuraCount() {
        return ability == null ? 0 : ability.activeAuraCount();
    }

    double resourceExperienceMultiplier(Player player) {
        return ability == null ? 1.0D : ability.resourceExperienceMultiplier(player);
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException(
                    "Enchanter is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        EnchanterSettings settings = EnchanterSettings.from(
                checked.configs().forClass(OfficialClassIds.ENCHANTER));
        ability = new EnchanterAbility(checked, settings, INTENSIFIER);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.ENCHANTER);
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.ENCHANTER,
                List.of(
                        new LoadoutEntry(
                                ClassItemDefinition.simple(
                                        ClassItemId.of(OfficialClassIds.ENCHANTER, "sword"),
                                        "minecraft:golden_sword",
                                        1,
                                        "Golden Sword",
                                        ClassItemPolicy.passiveSoulbound()),
                                new InventoryPosition(0)),
                        new LoadoutEntry(
                                ClassItemDefinition.simple(
                                        INTENSIFIER,
                                        "minecraft:lapis_lazuli",
                                        1,
                                        "Intensifier",
                                        ClassItemPolicy.standardSoulbound()),
                                new InventoryPosition(3)))));
    }
}
