package me.jadehypixel.annihilation.classes.impl.builder;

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
import me.jadehypixel.annihilation.classes.item.ItemHand;
import me.jadehypixel.annihilation.classes.item.LoadoutEntry;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.classes.impl.engineer.EngineerChargeDefense;
import me.jadehypixel.annihilation.resource.ResourceRegenerationAware;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Builder resource packages, placement experience, and delaying fields. */
public final class BuilderClass implements
        AnnihilationClass,
        ResourceRegenerationAware,
        EngineerChargeDefense {
    public static final ClassItemId RESOURCE_DROP =
            ClassItemId.of(OfficialClassIds.BUILDER, "resource_drop");
    public static final ClassItemId REPLICATION_CACHE =
            ClassItemId.of(OfficialClassIds.BUILDER, "replication_cache");
    public static final ClassItemId DELAYING_BLOCK =
            ClassItemId.of(OfficialClassIds.BUILDER, "delaying_block");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.BUILDER,
            "Builder",
            "minecraft:bricks",
            "Build and reinforce defenses with renewable construction supplies.",
            List.of(
                    "Call a random Resource Drop every 90 seconds.",
                    "Earn experience while building and deploy rare Delaying Blocks."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/Builder"),
                    ClassSource.of(
                            "Official Nexus Update",
                            "https://shotbow.net/forum/threads/nexus-update.378994/"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Obvious Osmium 2.16.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-obvious-osmium-2-16-0.415696/"),
                    ClassSource.of(
                            "Official Chunky Arsenic 4.1.0 update",
                            "https://shotbow.net/forum/portal/?page=11"),
                    ClassSource.of(
                            "Official Rising Radium 4.2.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-rising-radium-4-2-0.431767/")));
    private final ClassItemDefinition resourceDropDefinition = resourceDropDefinition();
    private final ClassItemDefinition delayingBlockDefinition = delayingBlockDefinition();
    private final ClassLoadout loadout = createLoadout(resourceDropDefinition);
    private ClassEnvironment environment;
    private BuilderResourceDropAbility resourceDrop;
    private BuilderDelayingBlockAbility delayingBlocks;
    private BuilderPlacementExperience placementExperience;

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
        return List.of(resourceDrop, delayingBlocks, placementExperience);
    }

    @Override
    public void onEquip(ClassPlayerContext context) {
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (resourceDrop != null) {
            resourceDrop.onUnequip(context.playerId());
        }
    }

    @Override
    public void onResourceRegeneration(Location location) {
        if (delayingBlocks != null) {
            delayingBlocks.onResourceRegeneration(location);
        }
    }

    @Override
    public void onRoundEnd() {
        if (delayingBlocks != null) {
            delayingBlocks.onRoundEnd();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.BUILDER);
        }
    }

    boolean openResourceDrop(Player player) {
        return resourceDrop != null
                && resourceDrop.open(Objects.requireNonNull(player, "player"));
    }

    int cacheCount() {
        return 0;
    }

    int cacheStored(UUID ownerId) {
        return 0;
    }

    Material cacheMaterial(UUID ownerId) {
        return null;
    }

    int delayingBlockCount() {
        return delayingBlocks == null ? 0 : delayingBlocks.blockCount();
    }

    @Override
    public boolean highlightsEngineerCharge(Location location, TeamId chargeTeam) {
        return delayingBlocks != null
                && delayingBlocks.highlightsEngineerCharge(
                Objects.requireNonNull(location, "location"),
                Objects.requireNonNull(chargeTeam, "chargeTeam"));
    }

    @Override
    public boolean defusesEngineerCharge(
            Location location,
            TeamId chargeTeam,
            boolean dynamite
    ) {
        return delayingBlocks != null
                && delayingBlocks.defusesEngineerCharge(
                Objects.requireNonNull(location, "location"),
                Objects.requireNonNull(chargeTeam, "chargeTeam"),
                dynamite);
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Builder is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        BuilderSettings settings = BuilderSettings.from(
                checked.configs().forClass(OfficialClassIds.BUILDER));
        resourceDrop = new BuilderResourceDropAbility(
                checked, settings, RESOURCE_DROP, delayingBlockDefinition);
        delayingBlocks = new BuilderDelayingBlockAbility(
                checked, settings, delayingBlockDefinition);
        placementExperience = new BuilderPlacementExperience(checked, settings);
    }

    private static ClassLoadout createLoadout(ClassItemDefinition resourceDrop) {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.BUILDER);
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.BUILDER,
                List.of(new LoadoutEntry(resourceDrop, new InventoryPosition(4)))));
    }

    private static ClassItemDefinition resourceDropDefinition() {
        return new ClassItemDefinition(
                RESOURCE_DROP,
                "minecraft:book",
                1,
                "Resource Drop",
                List.of("Right-click to request a random package of building supplies."),
                Map.of(),
                false,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
    }

    private static ClassItemDefinition delayingBlockDefinition() {
        return new ClassItemDefinition(
                DELAYING_BLOCK,
                "minecraft:sea_lantern",
                1,
                "Delaying Block",
                List.of("Enemies breaking blocks within 5 blocks receive Mining Fatigue II."),
                Map.of(),
                false,
                Optional.empty(),
                new ClassItemPolicy(
                        false,
                        true,
                        false,
                        Set.of(ItemHand.MAIN_HAND)));
    }
}
