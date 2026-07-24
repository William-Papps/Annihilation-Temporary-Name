package me.jadehypixel.annihilation.classes.impl.engineer;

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
import me.jadehypixel.annihilation.classes.object.RoundBlockOwnership;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.resource.ResourceRegenerationAware;
import org.bukkit.Location;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/** Current Shotbow Engineer: ownership-filtered explosives, Martyrdom, and Evertool. */
public final class EngineerClass implements AnnihilationClass, ResourceRegenerationAware {
    public static final ClassItemId BUNKER_BUSTER =
            ClassItemId.of(OfficialClassIds.ENGINEER, "bunker_buster");
    public static final ClassItemId EVERTOOL =
            ClassItemId.of(OfficialClassIds.ENGINEER, "evertool");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.ENGINEER,
            "Engineer",
            "minecraft:tnt",
            "Breach enemy construction with controlled demolition tools.",
            List.of(
                    "Throw Dynamite, C4, or a Nuke with increasing fuse and radius.",
                    "Bunker Buster destroys enemy-placed blocks while sparing the map.",
                    "Transform the everlasting Evertool and explode on death."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Current official Shotbow Wiki",
                            "https://wiki.shotbow.net/Engineer"),
                    ClassSource.of(
                            "Official Nexus Update",
                            "https://shotbow.net/forum/threads/nexus-update.378994/"),
                    ClassSource.of(
                            "Official Winter 2019 update",
                            "https://shotbow.net/forum/threads/annihilation-winter-update.398344/"),
                    ClassSource.of(
                            "Official Nifty Boron 2.8.0 changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Obvious Osmium 2.16.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-obvious-osmium-2-16-0.415696/"),
                    ClassSource.of(
                            "Maintained AnniWiki-JP reference for unpublished blast behavior",
                            "https://w.atwiki.jp/anni-ja/pages/64.html")));
    private final ClassLoadout loadout = createLoadout();
    private final Predicate<UUID> suppressedMartyrdomDeath;
    private final EngineerChargeDefense chargeDefense;
    private final EngineerChargeLauncher chargeLauncher;
    private ClassEnvironment environment;
    private RoundBlockOwnership ownership;
    private EngineerBunkerBusterAbility bunkerBuster;
    private EngineerEvertoolAbility evertool;
    private EngineerMartyrdomAbility martyrdom;

    public EngineerClass() {
        this(ignored -> false, EngineerChargeDefense.unavailable());
    }

    public EngineerClass(
            Predicate<UUID> suppressedMartyrdomDeath,
            EngineerChargeDefense chargeDefense
    ) {
        this(suppressedMartyrdomDeath, chargeDefense, EngineerChargeLauncher.paper());
    }

    EngineerClass(
            Predicate<UUID> suppressedMartyrdomDeath,
            EngineerChargeDefense chargeDefense,
            EngineerChargeLauncher chargeLauncher
    ) {
        this.suppressedMartyrdomDeath = Objects.requireNonNull(
                suppressedMartyrdomDeath, "suppressedMartyrdomDeath");
        this.chargeDefense = Objects.requireNonNull(chargeDefense, "chargeDefense");
        this.chargeLauncher = Objects.requireNonNull(chargeLauncher, "chargeLauncher");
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
        return List.of(ownership, bunkerBuster, evertool, martyrdom);
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (bunkerBuster != null) {
            bunkerBuster.onUnequip(context.playerId());
        }
    }

    @Override
    public void onResourceRegeneration(Location location) {
        if (ownership != null) {
            ownership.remove(Objects.requireNonNull(location, "location"));
        }
    }

    @Override
    public void onRoundEnd() {
        if (bunkerBuster != null) {
            bunkerBuster.onRoundEnd();
        }
        if (ownership != null) {
            ownership.clear();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.ENGINEER);
        }
    }

    EngineerChargeType selectedCharge(UUID playerId) {
        return bunkerBuster == null
                ? EngineerChargeType.DYNAMITE
                : bunkerBuster.selection(playerId);
    }

    int activeChargeCount() {
        return bunkerBuster == null ? 0 : bunkerBuster.chargeCount();
    }

    int ownedBlockCount() {
        return ownership == null ? 0 : ownership.size();
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Engineer is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        EngineerSettings settings = EngineerSettings.from(
                checked.configs().forClass(OfficialClassIds.ENGINEER));
        ownership = new RoundBlockOwnership(checked.teams());
        bunkerBuster = new EngineerBunkerBusterAbility(
                checked,
                settings,
                BUNKER_BUSTER,
                ownership,
                chargeLauncher,
                chargeDefense);
        evertool = new EngineerEvertoolAbility(checked, EVERTOOL);
        martyrdom = new EngineerMartyrdomAbility(
                checked, settings, suppressedMartyrdomDeath);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout retainedCommon = new ClassLoadout(
                OfficialClassIds.ENGINEER,
                CommonLoadoutFactory.create(OfficialClassIds.ENGINEER).entries().stream()
                        .filter(entry -> !SetHolder.REPLACED_COMMON_IDS.contains(
                                entry.item().id().itemId()))
                        .toList());
        ClassItemDefinition sword = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.ENGINEER, "sword"),
                "minecraft:stone_sword",
                1,
                "Stone Sword",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition bunkerBuster = new ClassItemDefinition(
                BUNKER_BUSTER,
                "minecraft:tnt",
                1,
                "Bunker Buster",
                List.of(
                        "Left-click to select Dynamite, C4, or Nuke.",
                        "Right-click to throw the selected charge."),
                Map.of(),
                false,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition evertool = new ClassItemDefinition(
                EVERTOOL,
                "minecraft:blaze_rod",
                1,
                "Evertool",
                List.of("Mine a block to transform into its required stone tool."),
                Map.of(),
                true,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(retainedCommon, new ClassLoadout(
                OfficialClassIds.ENGINEER,
                List.of(
                        new LoadoutEntry(sword, new InventoryPosition(0)),
                        new LoadoutEntry(bunkerBuster, new InventoryPosition(1)),
                        new LoadoutEntry(evertool, new InventoryPosition(2)))));
    }

    private static final class SetHolder {
        private static final java.util.Set<String> REPLACED_COMMON_IDS =
                java.util.Set.of("sword", "pickaxe", "axe", "shovel");

        private SetHolder() {
        }
    }
}
