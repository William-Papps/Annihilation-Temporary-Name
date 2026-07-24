package me.jadehypixel.annihilation.classes.impl.dasher;

import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.ClassSource;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemPolicy;
import me.jadehypixel.annihilation.classes.item.ClassLoadout;
import me.jadehypixel.annihilation.classes.item.CommonLoadoutFactory;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.LoadoutEntry;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.ResourceLifetime;
import me.jadehypixel.annihilation.classes.lifecycle.RuntimeResource;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.visibility.PrivateBlockPreview;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Current Shotbow Dasher: a previewed, distance-cooled Blink with safe landings. */
public final class DasherClass implements AnnihilationClass {
    public static final ClassItemId BLINK = ClassItemId.of(OfficialClassIds.DASHER, "blink");
    private static final String BLINK_COOLDOWN_ID = "blink";

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.DASHER,
            "Dasher",
            "minecraft:purple_dye",
            "Blink to a previewed position up to twenty blocks away.",
            List.of(
                    "Hold Blink to preview a safe destination, then sneak and right-click.",
                    "Blink between 5 and 20 blocks without passing through intervening walls.",
                    "Cooldown is one second per block dashed."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Dasher"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official 2020 balancing update",
                            "https://shotbow.net/forum/threads/annihilation-balancing-bug-fixes-update.399553/"),
                    ClassSource.of(
                            "Official Kind Zinc 2.6.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-kind-zinc-2-6-0.401425/"),
                    ClassSource.of(
                            "Official Nifty Boron 2.8.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-nifty-boron-2-8-0.405589/")));
    private final ClassLoadout loadout = createLoadout();
    private final DasherDestinationResolver destinations;
    private final PrivateBlockPreview.Presenter previewPresenter;
    private final Map<UUID, PreviewSession> previews = new HashMap<>();
    private ClassEnvironment environment;
    private DasherSettings settings;

    public DasherClass() {
        this(DasherDestinationResolver.paper(), PrivateBlockPreview.Presenter.paper());
    }

    DasherClass(
            DasherDestinationResolver destinations,
            PrivateBlockPreview.Presenter previewPresenter
    ) {
        this.destinations = Objects.requireNonNull(destinations, "destinations");
        this.previewPresenter = Objects.requireNonNull(previewPresenter, "previewPresenter");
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
    public Collection<? extends Listener> listeners(ClassEnvironment environment) {
        initialize(environment);
        return List.of(new DasherListener());
    }

    @Override
    public void onEquip(ClassPlayerContext context) {
        Player player = Bukkit.getPlayer(context.playerId());
        if (player == null) {
            return;
        }
        finishPreview(context.playerId());
        PreviewSession session = new PreviewSession(
                new PrivateBlockPreview(player, previewPresenter));
        previews.put(context.playerId(), session);
        session.refreshTask = environment.scheduler().runRepeating(
                settings.previewRefreshTicks(),
                settings.previewRefreshTicks(),
                () -> refreshPreview(context.playerId()));
        session.runtimeResource = context.runtime().track(
                ResourceLifetime.ACTIVE_CLASS,
                () -> finishPreview(context.playerId()));
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        finishPreview(context.playerId());
    }

    @Override
    public void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(previews.keySet())) {
            finishPreview(playerId);
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.DASHER);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Dasher is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = DasherSettings.from(
                    checked.configs().forClass(OfficialClassIds.DASHER));
        }
    }

    private void refreshPreview(UUID playerId) {
        PreviewSession session = previews.get(playerId);
        Player player = Bukkit.getPlayer(playerId);
        if (session == null
                || player == null
                || !player.isOnline()
                || !environment.activeClassGuard().isActive(player, OfficialClassIds.DASHER)
                || environment.movementStatuses().isImmobilized(playerId)
                || !environment.itemTagger().is(
                player.getInventory().getItemInMainHand(), BLINK)) {
            if (session != null) {
                session.preview.hide();
            }
            return;
        }

        Optional<DasherDestination> selected = destination(player);
        if (selected.isEmpty()) {
            session.preview.hide();
            return;
        }
        DasherDestination target = selected.orElseThrow();
        session.preview.show(
                target.previewBlock(),
                DasherRules.previewMaterial(target.distance(), settings));
    }

    private void activateBlink(Player player) {
        if (!player.isSneaking()) {
            player.sendActionBar(Component.text(
                    "Sneak while using Blink.", NamedTextColor.RED));
            return;
        }
        CooldownKey cooldown = blinkCooldown(player.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    player, "Blink", environment.cooldowns().remaining(cooldown));
            return;
        }
        if (environment.movementStatuses().isImmobilized(player.getUniqueId())) {
            player.sendActionBar(Component.text(
                    "You cannot Blink while immobilized.", NamedTextColor.RED));
            return;
        }

        Optional<DasherDestination> selected = destination(player);
        if (selected.isEmpty()) {
            player.sendActionBar(Component.text(
                    "There is no safe Blink destination in range.", NamedTextColor.RED));
            return;
        }
        DasherDestination target = selected.orElseThrow();
        if (!player.teleport(target.landing(), PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            player.sendActionBar(Component.text("Blink was prevented.", NamedTextColor.RED));
            return;
        }

        player.setFallDistance(0.0F);
        environment.cooldowns().start(cooldown, DasherRules.cooldown(target.distance(), settings));
        PreviewSession session = previews.get(player.getUniqueId());
        if (session != null) {
            session.preview.hide();
        }
        player.sendActionBar(Component.text(
                "Blinked " + Math.round(target.distance()) + " blocks.",
                NamedTextColor.LIGHT_PURPLE));
    }

    private Optional<DasherDestination> destination(Player player) {
        return destinations.resolve(player, settings, environment.regions());
    }

    private void finishPreview(UUID playerId) {
        PreviewSession session = previews.remove(playerId);
        if (session == null) {
            return;
        }
        if (session.refreshTask != null) {
            session.refreshTask.cancel();
        }
        session.preview.close();
        if (session.runtimeResource != null && !session.runtimeResource.isClosed()) {
            session.runtimeResource.close();
        }
    }

    private static CooldownKey blinkCooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.DASHER,
                BLINK_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static ClassLoadout createLoadout() {
        ClassItemDefinition blink = ClassItemDefinition.simple(
                BLINK,
                "minecraft:purple_dye",
                1,
                "Blink",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(
                CommonLoadoutFactory.create(OfficialClassIds.DASHER),
                new ClassLoadout(
                        OfficialClassIds.DASHER,
                        List.of(new LoadoutEntry(blink, new InventoryPosition(4)))));
    }

    private final class DasherListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.DASHER)
                    || !environment.itemTagger().is(event.getItem(), BLINK)) {
                return;
            }
            Action action = event.getAction();
            if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
                return;
            }
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            activateBlink(event.getPlayer());
        }
    }

    private static final class PreviewSession {
        private final PrivateBlockPreview preview;
        private ScheduledTask refreshTask;
        private RuntimeResource runtimeResource;

        private PreviewSession(PrivateBlockPreview preview) {
            this.preview = preview;
        }
    }
}
