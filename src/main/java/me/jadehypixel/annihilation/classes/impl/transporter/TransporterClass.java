package me.jadehypixel.annihilation.classes.impl.transporter;

import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.ClassSource;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.command.ClassCommandContributor;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemPolicy;
import me.jadehypixel.annihilation.classes.item.ClassLoadout;
import me.jadehypixel.annihilation.classes.item.CommonLoadoutFactory;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.LoadoutEntry;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.object.TerrainMutationProtection;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.resource.ResourceRegenerationAware;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Current Shotbow Transporter: a persistent, team-owned, named portal connection. */
public final class TransporterClass implements AnnihilationClass,
        ClassCommandContributor, ResourceRegenerationAware, TerrainMutationProtection {
    public static final ClassItemId PORTAL_MAKER =
            ClassItemId.of(OfficialClassIds.TRANSPORTER, "portal_maker");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.TRANSPORTER,
            "Transporter",
            "minecraft:quartz",
            "Create a persistent portal connection for your team.",
            List.of(
                    "Right-click two legal blocks with the Portal Maker.",
                    "Allies sneak over either endpoint to traverse the connection.",
                    "The pair shares a 0.4-second cooldown and survives its owner's death."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/index.php?title=Transporter&oldid=100204"),
                    ClassSource.of(
                            "Official 2017 Class Update",
                            "https://shotbow.net/forum/threads/class-update.373123/"),
                    ClassSource.of(
                            "Official Nexus update",
                            "https://shotbow.net/forum/threads/nexus-update.378994/"),
                    ClassSource.of(
                            "Official update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official 2020 balance update",
                            "https://shotbow.net/forum/threads/annihilation-balancing-bug-fixes-update.399553/"),
                    ClassSource.of(
                            "Official Optimistic Hydrogen 2.5.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-optimistic-hydrogen-2-5-0.400321/"),
                    ClassSource.of(
                            "Official Gentle Iridium 2.12.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-gentle-iridium-2-12-0.410923/"),
                    ClassSource.of(
                            "Official Obvious Osmium 2.16.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-obvious-osmium-2-16-0.415696/"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/")));
    private final ClassLoadout loadout = createLoadout();
    private ClassEnvironment environment;
    private TransporterPortalAbility portals;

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
        return Map.of("portal_quartz", PORTAL_MAKER.itemId());
    }

    @Override
    public Collection<? extends Listener> listeners(ClassEnvironment supplied) {
        initialize(supplied);
        return List.of(portals);
    }

    @Override
    public Set<String> classCommands() {
        return Set.of("portal", "kill");
    }

    @Override
    public boolean handleClassCommand(
            Player player,
            String commandName,
            String[] arguments
    ) {
        if (portals == null) {
            return false;
        }
        if (commandName.equals("portal")) {
            return portals.namePortal(player, arguments);
        }
        if (commandName.equals("kill") && portals.blocksSelfKill(player)) {
            player.sendMessage(Component.text(
                    "You cannot use /kill while setting the second portal endpoint.",
                    NamedTextColor.RED));
            return true;
        }
        return false;
    }

    @Override
    public void onResourceRegeneration(Location location) {
        if (portals != null) {
            portals.onResourceRegeneration(location);
        }
    }

    @Override
    public boolean isProtected(Location location) {
        return portals != null && portals.hasEndpointAt(location);
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        if (portals != null && reason == UnequipReason.DEATH) {
            portals.onOwnerDeath(context.playerId());
        }
    }

    @Override
    public void onRoundEnd() {
        if (portals != null) {
            portals.onRoundEnd();
        }
    }

    int pairCount() {
        return portals == null ? 0 : portals.pairCount();
    }

    int endpointCount() {
        return portals == null ? 0 : portals.endpointCount();
    }

    boolean hasCompletePair(UUID ownerId) {
        return portals != null && portals.hasCompletePair(ownerId);
    }

    boolean attemptTravel(Player player) {
        return portals != null && portals.attemptTravel(player);
    }

    boolean hasEndpointAtPlayer(Player player) {
        return portals != null && portals.hasEndpointAtPlayer(player);
    }

    Optional<String> portalNameAt(Location location) {
        return portals == null ? Optional.empty() : portals.portalNameAt(location);
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException(
                    "Transporter is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        portals = new TransporterPortalAbility(
                checked,
                TransporterSettings.from(
                        checked.configs().forClass(OfficialClassIds.TRANSPORTER)),
                PORTAL_MAKER);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(
                OfficialClassIds.TRANSPORTER);
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.TRANSPORTER,
                List.of(new LoadoutEntry(
                        ClassItemDefinition.simple(
                                PORTAL_MAKER,
                                "minecraft:quartz",
                                1,
                                "Portal Maker",
                                ClassItemPolicy.standardSoulbound()),
                        new InventoryPosition(4)))));
    }
}
