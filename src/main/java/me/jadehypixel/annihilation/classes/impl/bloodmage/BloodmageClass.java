package me.jadehypixel.annihilation.classes.impl.bloodmage;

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
import me.jadehypixel.annihilation.classes.object.TerrainMutationProtection;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.resource.ResourceRegenerationAware;
import org.bukkit.Location;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/** Current Shotbow Bloodmage: poisonous melee, Corrupt, and cursed terrain. */
public final class BloodmageClass implements AnnihilationClass, ResourceRegenerationAware {
    public static final ClassItemId CORRUPT =
            ClassItemId.of(OfficialClassIds.BLOODMAGE, "corrupt");
    public static final ClassItemId BLOODCURSED_TERRAFORM =
            ClassItemId.of(OfficialClassIds.BLOODMAGE, "bloodcursed_terraform");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.BLOODMAGE,
            "Bloodmage",
            "minecraft:fermented_spider_eye",
            "Poison enemies, corrupt their vitality, and curse the land.",
            List.of(
                    "Melee hits have a 33% chance to Poison an enemy for two seconds.",
                    "Corrupt reduces nearby enemies' maximum health and applies Wither.",
                    "Bloodcursed Terraform afflicts enemies who enter the cursed terrain."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Current official Shotbow Wiki",
                            "https://wiki.shotbow.net/Bloodmage"),
                    ClassSource.of(
                            "Official Annihilation 1.6.3 patch notes",
                            "https://shotbow.net/forum/threads/annihilation-patch-notes-1-6-3.282310/"),
                    ClassSource.of(
                            "Official Nexus Update",
                            "https://shotbow.net/forum/threads/nexus-update.378994/"),
                    ClassSource.of(
                            "Official update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/"),
                    ClassSource.of(
                            "Official Rising Radium 4.2.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-rising-radium-4-2-0.431767/")));
    private final ClassLoadout loadout = createLoadout();
    private final TerrainMutationProtection terrainProtection;
    private ClassEnvironment environment;
    private BloodmagePoisonAbility poison;
    private BloodmageCorruptAbility corrupt;
    private BloodmageTerraformAbility terraform;

    public BloodmageClass() {
        this(TerrainMutationProtection.none());
    }

    public BloodmageClass(TerrainMutationProtection terrainProtection) {
        this.terrainProtection = Objects.requireNonNull(
                terrainProtection, "terrainProtection");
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
        return List.of(poison, corrupt, terraform);
    }

    @Override
    public void onResourceRegeneration(Location location) {
        if (terraform != null) {
            terraform.onResourceRegeneration(location);
        }
    }

    @Override
    public void onRoundEnd() {
        if (corrupt != null) {
            corrupt.onRoundEnd();
        }
        if (terraform != null) {
            terraform.onRoundEnd();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.BLOODMAGE);
        }
    }

    int activeCorruptionCount() {
        return corrupt == null ? 0 : corrupt.activeCount();
    }

    int terraformZoneCount() {
        return terraform == null ? 0 : terraform.zoneCount();
    }

    int mutatedBlockCount() {
        return terraform == null ? 0 : terraform.mutatedBlockCount();
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException(
                    "Bloodmage is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        BloodmageSettings settings = BloodmageSettings.from(
                checked.configs().forClass(OfficialClassIds.BLOODMAGE));
        poison = new BloodmagePoisonAbility(checked, settings);
        corrupt = new BloodmageCorruptAbility(checked, settings, CORRUPT);
        terraform = new BloodmageTerraformAbility(
                checked, settings, BLOODCURSED_TERRAFORM, terrainProtection);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.BLOODMAGE);
        ClassItemDefinition sword = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.BLOODMAGE, "sword"),
                "minecraft:stone_sword",
                1,
                "Stone Sword",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition corrupt = ClassItemDefinition.simple(
                CORRUPT,
                "minecraft:fermented_spider_eye",
                1,
                "Corrupt",
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition terraform = ClassItemDefinition.simple(
                BLOODCURSED_TERRAFORM,
                "minecraft:crimson_hyphae",
                1,
                "Bloodcursed Terraform",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.BLOODMAGE,
                List.of(
                        new LoadoutEntry(sword, new InventoryPosition(0)),
                        new LoadoutEntry(corrupt, new InventoryPosition(4)),
                        new LoadoutEntry(terraform, new InventoryPosition(5)))));
    }
}
