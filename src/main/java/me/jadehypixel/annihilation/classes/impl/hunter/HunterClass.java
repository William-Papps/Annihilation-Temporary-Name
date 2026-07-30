package me.jadehypixel.annihilation.classes.impl.hunter;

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
import me.jadehypixel.annihilation.visibility.PrivateGlowingSession;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/** Current Shotbow Hunter: four persistent traps and target-seeking Flurry missiles. */
public final class HunterClass implements AnnihilationClass {
    public static final ClassItemId TRAP_SNARE =
            ClassItemId.of(OfficialClassIds.HUNTER, "trap_snare");
    public static final ClassItemId FLURRY =
            ClassItemId.of(OfficialClassIds.HUNTER, "flurry");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.HUNTER,
            "Hunter",
            "minecraft:lead",
            "Hide four persistent traps and scatter nearby enemies with Flurry.",
            List.of(
                    "Place Freeze, Blast, Decay, and Levitation traps on the terrain.",
                    "Only teammates can see a placed trap's marker particles.",
                    "Flurry launches one seeking missile for every nearby enemy."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Hunter"),
                    ClassSource.of(
                            "Official Nexus Update",
                            "https://shotbow.net/forum/threads/nexus-update.378994/"),
                    ClassSource.of(
                            "Official 1.12 Base Update",
                            "https://shotbow.net/forum/threads/1-12-1-16-support-annihilation-base-update.404965/"),
                    ClassSource.of(
                            "Official Tender Titanium 2.13.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-tender-titanium-2-13-0.412894/"),
                    ClassSource.of(
                            "Maintained AnniWiki-JP live reference for unpublished details",
                            "https://w.atwiki.jp/anni-ja/pages/64.html")));
    private final ClassLoadout loadout = createLoadout();
    private final HunterMissileLauncher missileLauncher;
    private final HunterTeamDoorBreaker teamDoorBreaker;
    private final PrivateGlowingSession.Presenter glowingPresenter;
    private ClassEnvironment environment;
    private HunterTrapAbility traps;
    private HunterFlurryAbility flurry;

    public HunterClass() {
        this(
                HunterMissileLauncher.paper(),
                HunterTeamDoorBreaker.unavailable(),
                PrivateGlowingSession.Presenter.paper());
    }

    HunterClass(
            HunterMissileLauncher missileLauncher,
            HunterTeamDoorBreaker teamDoorBreaker,
            PrivateGlowingSession.Presenter glowingPresenter
    ) {
        this.missileLauncher = Objects.requireNonNull(missileLauncher, "missileLauncher");
        this.teamDoorBreaker = Objects.requireNonNull(teamDoorBreaker, "teamDoorBreaker");
        this.glowingPresenter = Objects.requireNonNull(glowingPresenter, "glowingPresenter");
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
    public boolean ownsCooldown(
            ClassItemId itemId,
            String cooldownId,
            java.util.UUID playerId
    ) {
        return AnnihilationClass.super.ownsCooldown(
                itemId, cooldownId, playerId)
                || itemId.equals(TRAP_SNARE)
                && cooldownId.equals(
                "trap_" + selectedTrap(playerId).id());
    }

    @Override
    public Collection<? extends Listener> listeners(ClassEnvironment supplied) {
        initialize(supplied);
        return List.of(traps, flurry);
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (traps != null) {
            traps.onUnequip(context.playerId());
        }
        if (flurry != null) {
            flurry.onUnequip(context.playerId());
        }
    }

    @Override
    public void onRoundEnd() {
        if (traps != null) {
            traps.onRoundEnd();
        }
        if (flurry != null) {
            flurry.onRoundEnd();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.HUNTER);
        }
    }

    HunterTrapType selectedTrap(java.util.UUID ownerId) {
        return traps == null ? HunterTrapType.FREEZE : traps.selection(ownerId);
    }

    int trapCount() {
        return traps == null ? 0 : traps.trapCount();
    }

    int occupiedTrapBlockCount() {
        return traps == null ? 0 : traps.occupiedBlockCount();
    }

    boolean isTrapBlock(org.bukkit.block.Block block) {
        return traps != null && traps.occupiesBlock(block);
    }

    int missileCount() {
        return flurry == null ? 0 : flurry.missileCount();
    }

    int glowCount() {
        return flurry == null ? 0 : flurry.glowCount();
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Hunter is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        HunterSettings settings = HunterSettings.from(
                checked.configs().forClass(OfficialClassIds.HUNTER));
        traps = new HunterTrapAbility(checked, settings, TRAP_SNARE);
        flurry = new HunterFlurryAbility(
                checked,
                settings,
                FLURRY,
                missileLauncher,
                teamDoorBreaker,
                glowingPresenter);
    }

    private static ClassLoadout createLoadout() {
        ClassItemDefinition trapSnare = new ClassItemDefinition(
                TRAP_SNARE,
                "minecraft:lead",
                1,
                "Trap Snare",
                List.of(
                        "Right-click to select a trap.",
                        "Left-click a surface to place it."),
                java.util.Map.of(),
                false,
                java.util.Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition flurry = new ClassItemDefinition(
                FLURRY,
                "minecraft:shulker_shell",
                1,
                "Flurry",
                List.of("Right-click to launch one missile per nearby enemy."),
                java.util.Map.of(),
                false,
                java.util.Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(
                CommonLoadoutFactory.create(OfficialClassIds.HUNTER),
                new ClassLoadout(
                        OfficialClassIds.HUNTER,
                        List.of(
                                new LoadoutEntry(trapSnare, new InventoryPosition(4)),
                                new LoadoutEntry(flurry, new InventoryPosition(5)))));
    }
}
