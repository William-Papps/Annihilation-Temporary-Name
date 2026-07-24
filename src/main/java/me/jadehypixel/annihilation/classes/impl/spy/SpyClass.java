package me.jadehypixel.annihilation.classes.impl.spy;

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
import me.jadehypixel.annihilation.classes.object.VanishProtection;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Current Shotbow Spy: charge-to-Vanish, rear Backstab, and Flee clone. */
public final class SpyClass implements AnnihilationClass {
    public static final ClassItemId FLEE = ClassItemId.of(OfficialClassIds.SPY, "flee");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.SPY,
            "Spy",
            "minecraft:potion",
            "Vanish from sight, backstab enemies, and escape behind a decoy.",
            List.of(
                    "Hold still and sneak for about two seconds to Vanish completely.",
                    "Backstabs deal +1 attack damage.",
                    "Flee leaves an attacking clone and conceals you for six seconds."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Current official Shotbow Wiki", "https://wiki.shotbow.net/Spy"),
                    ClassSource.of(
                            "Official Nexus Update",
                            "https://shotbow.net/forum/threads/nexus-update.378994/"),
                    ClassSource.of(
                            "Official Winter 2019 update",
                            "https://shotbow.net/forum/threads/annihilation-winter-update.398344/"),
                    ClassSource.of(
                            "Official update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/"),
                    ClassSource.of(
                            "Official 5.0.0 update",
                            "https://shotbow.net/forum/threads/annihilation-base-1-21-10-update-5-0-0.432382/"),
                    ClassSource.of(
                            "Maintained community presentation reference",
                            "https://w.atwiki.jp/anni-ja/pages/64.html")));
    private final ClassLoadout loadout = createLoadout();
    private final VanishProtection vanishProtection;
    private final SpyCloneSpawner cloneSpawner;
    private ClassEnvironment environment;
    private SpyVanishAbility vanish;
    private SpyFleeAbility flee;

    public SpyClass() {
        this(VanishProtection.none(), SpyCloneSpawner.mannequin());
    }

    public SpyClass(VanishProtection vanishProtection) {
        this(vanishProtection, SpyCloneSpawner.mannequin());
    }

    SpyClass(VanishProtection vanishProtection, SpyCloneSpawner cloneSpawner) {
        this.vanishProtection = Objects.requireNonNull(vanishProtection, "vanishProtection");
        this.cloneSpawner = Objects.requireNonNull(cloneSpawner, "cloneSpawner");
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
        return List.of(vanish, new SpyBackstabAbility(environment, settings()), flee);
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (vanish != null) {
            vanish.clear(context.playerId());
        }
        if (flee != null) {
            flee.clearOwner(context.playerId());
        }
    }

    @Override
    public void onRoundEnd() {
        if (vanish != null) {
            vanish.onRoundEnd();
        }
        if (flee != null) {
            flee.onRoundEnd();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.SPY);
        }
    }

    boolean isVanished(UUID playerId) {
        return vanish != null && vanish.isVanished(playerId);
    }

    int concealmentCount() {
        return vanish == null ? 0 : vanish.concealmentCount();
    }

    int cloneCount() {
        return flee == null ? 0 : flee.cloneCount();
    }

    private SpySettings settings() {
        return SpySettings.from(environment.configs().forClass(OfficialClassIds.SPY));
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Spy is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        SpySettings settings = settings();
        vanish = new SpyVanishAbility(checked, settings, vanishProtection, FLEE);
        flee = new SpyFleeAbility(checked, settings, FLEE, vanish, cloneSpawner);
    }

    private static ClassLoadout createLoadout() {
        Set<String> replaced = Set.of("sword", "shovel");
        ClassLoadout retainedCommon = new ClassLoadout(
                OfficialClassIds.SPY,
                CommonLoadoutFactory.create(OfficialClassIds.SPY).entries().stream()
                        .filter(entry -> !replaced.contains(entry.item().id().itemId()))
                        .toList());
        ClassItemDefinition sword = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.SPY, "golden_sword"),
                "minecraft:golden_sword",
                1,
                "Golden Sword",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition flee = ClassItemDefinition.simple(
                FLEE,
                "minecraft:sugar",
                1,
                "Flee",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(retainedCommon, new ClassLoadout(
                OfficialClassIds.SPY,
                List.of(
                        new LoadoutEntry(sword, new InventoryPosition(0)),
                        new LoadoutEntry(flee, new InventoryPosition(3)))));
    }
}
