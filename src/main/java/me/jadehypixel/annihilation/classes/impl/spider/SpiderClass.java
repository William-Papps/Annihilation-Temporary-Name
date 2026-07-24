package me.jadehypixel.annihilation.classes.impl.spider;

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
import org.bukkit.entity.Snowball;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Current Shotbow Spider: Wall Climb, Web, and Landing Grace. */
public final class SpiderClass implements AnnihilationClass, ResourceRegenerationAware {
    public static final ClassItemId WALL_CLIMB =
            ClassItemId.of(OfficialClassIds.SPIDER, "wall_climb");
    public static final ClassItemId WEB =
            ClassItemId.of(OfficialClassIds.SPIDER, "web");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.SPIDER,
            "Spider",
            "minecraft:cobweb",
            "Scale walls, spin temporary webs, and survive otherwise fatal falls.",
            List.of(
                    "Toggle Wall Climb to leave climbable vines for friends and foes.",
                    "Throw Web or place a cobweb pyramid directly behind you.",
                    "Landing Grace saves you at one heart from fatal fall damage."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Spider"),
                    ClassSource.of(
                            "Official 2017 Class Update",
                            "https://shotbow.net/forum/threads/class-update.373123/"),
                    ClassSource.of(
                            "Official 2019 Autumn Anni Update",
                            "https://shotbow.net/forum/threads/autumn-anni-update.397054/"),
                    ClassSource.of(
                            "Official Annihilation Base Update",
                            "https://shotbow.net/forum/threads/1-12-1-16-support-annihilation-base-update.404965/"),
                    ClassSource.of(
                            "Official Crispy Cobalt 2.15.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-crispy-cobalt-2-15-0.414475/"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/")));
    private final ClassLoadout loadout = createLoadout();
    private ClassEnvironment environment;
    private SpiderVineAbility vines;
    private SpiderWebAbility webs;
    private SpiderLandingGraceAbility landingGrace;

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
        return List.of(vines, webs, landingGrace);
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (vines != null) {
            vines.onUnequip(context.playerId());
        }
        if (webs != null) {
            webs.onUnequip(context.playerId());
        }
    }

    @Override
    public void onResourceRegeneration(Location location) {
        if (vines != null) {
            vines.onResourceRegeneration(location);
        }
        if (webs != null) {
            webs.onResourceRegeneration(location);
        }
    }

    @Override
    public void onRoundEnd() {
        if (vines != null) {
            vines.onRoundEnd();
        }
        if (webs != null) {
            webs.onRoundEnd();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.SPIDER);
        }
    }

    boolean wallClimbEnabled(UUID playerId) {
        return vines != null && vines.isEnabled(playerId);
    }

    int temporaryVineCount() {
        return vines == null ? 0 : vines.vineCount();
    }

    int activeWebCount(UUID playerId) {
        return webs == null ? 0 : webs.activeCount(playerId);
    }

    int trackedWebProjectileCount() {
        return webs == null ? 0 : webs.projectileCount();
    }

    int deployedWebBlockCount() {
        return webs == null ? 0 : webs.deployedBlockCount();
    }

    Snowball firstTrackedWebProjectile() {
        return webs == null ? null : webs.firstTrackedProjectile();
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Spider is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        SpiderSettings settings = SpiderSettings.from(
                checked.configs().forClass(OfficialClassIds.SPIDER));
        vines = new SpiderVineAbility(checked, settings, WALL_CLIMB);
        webs = new SpiderWebAbility(
                checked, settings, WEB, loadout.require(WEB).item());
        landingGrace = new SpiderLandingGraceAbility(checked, settings);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.SPIDER);
        ClassItemDefinition wallClimb = new ClassItemDefinition(
                WALL_CLIMB,
                "minecraft:vine",
                1,
                "Wall Cimb",
                List.of("Right-click to toggle temporary climbable vines."),
                Map.of(),
                false,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition web = new ClassItemDefinition(
                WEB,
                "minecraft:cobweb",
                5,
                "Web",
                List.of(
                        "Right-click to throw; left-click to place behind you.",
                        "Up to four web pyramids may be active."),
                Map.of(),
                false,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.SPIDER,
                List.of(
                        new LoadoutEntry(wallClimb, new InventoryPosition(4)),
                        new LoadoutEntry(web, new InventoryPosition(5)))));
    }
}
