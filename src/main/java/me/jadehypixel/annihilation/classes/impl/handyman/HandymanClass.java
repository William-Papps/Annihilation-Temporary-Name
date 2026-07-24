package me.jadehypixel.annihilation.classes.impl.handyman;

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
import me.jadehypixel.annihilation.classes.unlock.RankUnlock;
import me.jadehypixel.annihilation.nexus.NexusDamageContext;
import me.jadehypixel.annihilation.nexus.NexusDamageContributor;
import me.jadehypixel.annihilation.nexus.NexusDamageHandler;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class HandymanClass implements AnnihilationClass, NexusDamageContributor {
    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.HANDYMAN,
            "Handyman",
            "minecraft:anvil",
            "Repair your Nexus while damaging an enemy Nexus.",
            List.of(
                    "Each enemy Nexus hit can restore one health to your own Nexus.",
                    "The repair chance falls from 25% in Phase 2 to 10% in Phase 5.",
                    "Repairs can raise your Nexus above its starting 75 health."),
            new RankUnlock(40_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Handyman"),
                    ClassSource.of(
                            "Official 2020 balance update",
                            "https://shotbow.net/forum/threads/annihilation-balancing-bug-fixes-update.399553/"),
                    ClassSource.of(
                            "Official Obvious Osmium 2.16.0 changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-obvious-osmium-2-16-0.415696/"))
    );
    private final ClassLoadout loadout = createLoadout();
    private ClassEnvironment environment;
    private HandymanSettings settings;

    @Override
    public ClassMetadata metadata() {
        return metadata;
    }

    @Override
    public ClassLoadout loadout() {
        return loadout;
    }

    @Override
    public NexusDamageHandler createNexusDamageHandler(ClassEnvironment environment) {
        initialize(environment);
        return this::afterNexusDamage;
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Handyman is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = HandymanSettings.from(
                    checked.configs().forClass(OfficialClassIds.HANDYMAN));
        }
    }

    private void afterNexusDamage(NexusDamageContext context) {
        double chance = settings.chance(context.phase());
        if (chance == 0.0D || !environment.random().roll(chance)) {
            return;
        }
        environment.teams().teamOf(context.attacker().getUniqueId())
                .filter(team -> team != context.targetTeam())
                .ifPresent(team -> environment.nexuses().repair(context.attacker(), team, 1));
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.HANDYMAN);
        ClassItemDefinition pickaxe = new ClassItemDefinition(
                ClassItemId.of(OfficialClassIds.HANDYMAN, "pickaxe"),
                "minecraft:wooden_pickaxe",
                1,
                "Wooden Pickaxe",
                List.of(),
                Map.of("minecraft:efficiency", 1),
                false,
                Optional.empty(),
                ClassItemPolicy.passiveSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.HANDYMAN,
                List.of(new LoadoutEntry(pickaxe, new InventoryPosition(1)))));
    }
}
