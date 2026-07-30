package me.jadehypixel.annihilation.classes.impl.riftwalker;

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

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Current Shotbow Rift Walker: destination rifts with sneaking allied passengers. */
public final class RiftWalkerClass implements AnnihilationClass {
    public static final ClassItemId RIFT_OPENER =
            ClassItemId.of(OfficialClassIds.RIFT_WALKER, "rift_opener");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.RIFT_WALKER,
            "Rift Walker",
            "minecraft:blaze_rod",
            "Open a rift to an ally, your base, or enemy territory.",
            List.of(
                    "Choose a destination and remain inside the green rift for 10 seconds.",
                    "Bring up to three sneaking allies standing inside the rift.",
                    "Every traveler receives Weakness II for five seconds."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/Rift_Walker"),
                    ClassSource.of(
                            "Official May 2014 introduction",
                            "https://shotbow.net/forum/goto/post?id=1572514"),
                    ClassSource.of(
                            "Official 2017 Class Update",
                            "https://shotbow.net/forum/threads/class-update.373123/"),
                    ClassSource.of(
                            "Official 2017 Nexus Update",
                            "https://shotbow.net/forum/threads/nexus-update.378994/"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Rising Radium 4.2.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-rising-radium-4-2-0.431767/")));
    private final ClassLoadout loadout = createLoadout();
    private final RiftLandingResolver landingResolver;
    private ClassEnvironment environment;
    private RiftWalkerAbility ability;

    public RiftWalkerClass() {
        this(RiftLandingResolver.paper());
    }

    RiftWalkerClass(RiftLandingResolver landingResolver) {
        this.landingResolver = Objects.requireNonNull(landingResolver, "landingResolver");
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
                || itemId.equals(RIFT_OPENER)
                && cooldownId.equals("rift");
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

    boolean startRift(org.bukkit.entity.Player player, RiftDestination destination) {
        return Objects.requireNonNull(ability, "Rift Walker is not initialized")
                .startRift(player, destination);
    }

    boolean hasSession(UUID playerId) {
        return ability != null && ability.hasSession(playerId);
    }

    int sessionCount() {
        return ability == null ? 0 : ability.sessionCount();
    }

    Duration cooldownRemaining(UUID playerId) {
        return ability == null ? Duration.ZERO : ability.cooldownRemaining(playerId);
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException(
                    "Rift Walker is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        RiftWalkerSettings settings = RiftWalkerSettings.from(
                checked.configs().forClass(OfficialClassIds.RIFT_WALKER));
        ability = new RiftWalkerAbility(checked, settings, RIFT_OPENER, landingResolver);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.RIFT_WALKER);
        ClassItemDefinition rift = new ClassItemDefinition(
                RIFT_OPENER,
                "minecraft:blaze_rod",
                1,
                "Rift",
                List.of(
                        "Right-click to choose a destination.",
                        "Left-click to cancel an active rift."),
                Map.of(),
                false,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.RIFT_WALKER,
                List.of(new LoadoutEntry(rift, new InventoryPosition(4)))));
    }
}
