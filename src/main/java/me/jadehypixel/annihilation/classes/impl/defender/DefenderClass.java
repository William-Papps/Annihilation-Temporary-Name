package me.jadehypixel.annihilation.classes.impl.defender;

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
import me.jadehypixel.annihilation.classes.item.EquipmentPosition;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.LoadoutEntry;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Current Shotbow Defender: Nexus-local sustain, Guardian's Warp, and dropped alerts. */
public final class DefenderClass implements AnnihilationClass {
    public static final ClassItemId GUARDIANS_WARP =
            ClassItemId.of(OfficialClassIds.DEFENDER, "guardians_warp");
    public static final ClassItemId ALERT_ITEM =
            ClassItemId.of(OfficialClassIds.DEFENDER, "alert_item");

    private static final String WARP_COOLDOWN_ID = "guardians_warp";

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.DEFENDER,
            "Defender",
            "minecraft:prismarine_shard",
            "Become stronger near your damaged Nexus and detect approaching enemies.",
            List.of(
                    "Regeneration I and bonus maximum health apply within 50 blocks of your Nexus.",
                    "Guardian's Warp returns you near your Nexus every 20 seconds.",
                    "Place an Alert Item that sounds when an empty-handed enemy picks it up."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki",
                            "https://wiki.shotbow.net/index.php?title=Defender&oldid=97216"),
                    ClassSource.of(
                            "Official Annihilation 1.6.3 patch notes",
                            "https://shotbow.net/forum/threads/annihilation-patch-notes-1-6-3.282310/"),
                    ClassSource.of(
                            "Official update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Obvious Osmium 2.16.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-obvious-osmium-2-16-0.415696/"),
                    ClassSource.of(
                            "Official localized Tender Titanium 2.13.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-tender-titanium-2-13-0-%E6%97%A5%E6%9C%AC%E8%AA%9E%E7%89%88.412900/")));
    private final ClassLoadout loadout = createLoadout();
    private ClassEnvironment environment;
    private DefenderSettings settings;
    private DefenderPassiveAbility passive;
    private DefenderAlertAbility alerts;
    private DefenderListener listener;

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
            UUID playerId
    ) {
        return AnnihilationClass.super.ownsCooldown(
                itemId, cooldownId, playerId)
                || itemId.equals(ALERT_ITEM)
                && cooldownId.equals("alert_placement");
    }

    @Override
    public Map<String, String> legacyItemIdAliases() {
        return Map.of();
    }

    @Override
    public Collection<? extends Listener> listeners(ClassEnvironment supplied) {
        initialize(supplied);
        return List.of(listener, passive, alerts);
    }

    @Override
    public void onEquip(ClassPlayerContext context) {
        Player player = Bukkit.getPlayer(context.playerId());
        if (player != null && passive != null) {
            passive.synchronize(player);
        }
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        Player player = Bukkit.getPlayer(context.playerId());
        if (player != null && passive != null) {
            passive.clear(player);
        }
        if (alerts != null) {
            alerts.removeOwnedBy(context.playerId());
        }
    }

    @Override
    public void onRoundEnd() {
        if (passive != null) {
            passive.clearRound();
        }
        if (alerts != null) {
            alerts.clearRound();
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.DEFENDER);
        }
    }

    void synchronizePassive(Player player) {
        if (passive != null) {
            passive.synchronize(player);
        }
    }

    double appliedHealthBonus(UUID playerId) {
        return passive == null ? 0.0D : passive.appliedBonus(playerId);
    }

    boolean activateWarp(Player player) {
        return environment != null && warp(Objects.requireNonNull(player, "player"));
    }

    int alertCount() {
        return alerts == null ? 0 : alerts.alertCount();
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException(
                    "Defender is already attached to another class environment");
        }
        if (environment != null) {
            return;
        }
        environment = checked;
        settings = DefenderSettings.from(
                checked.configs().forClass(OfficialClassIds.DEFENDER));
        passive = new DefenderPassiveAbility(checked, settings);
        alerts = new DefenderAlertAbility(checked, settings, ALERT_ITEM);
        listener = new DefenderListener();
    }

    private boolean warp(Player player) {
        Optional<NexusSnapshot> target = environment.teams().teamOf(player.getUniqueId())
                .flatMap(environment.nexuses()::snapshot)
                .filter(nexus -> nexus.currentHealth() > 0);
        if (target.isEmpty()) {
            player.sendActionBar(Component.text(
                    "Your team has no active Nexus.", NamedTextColor.RED));
            return false;
        }
        NexusSnapshot nexus = target.orElseThrow();
        if (!DefenderRules.isWithinNexusRadius(
                player.getLocation(), nexus, settings.nexusRadius())) {
            player.sendActionBar(Component.text(
                    "Guardian's Warp only works near your Nexus.",
                    NamedTextColor.RED));
            return false;
        }

        CooldownKey cooldown = warpCooldown(player.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    player, "Guardian's Warp", environment.cooldowns().remaining(cooldown));
            return false;
        }

        Location destination = nexus.warpDestination();
        destination.setYaw(player.getYaw());
        destination.setPitch(player.getPitch());
        if (!player.teleport(destination, PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            player.sendActionBar(Component.text(
                    "Guardian's Warp was blocked.", NamedTextColor.RED));
            return false;
        }
        environment.cooldowns().tryStart(cooldown, settings.warpCooldown());
        player.sendActionBar(Component.text("Warped to your Nexus.", NamedTextColor.AQUA));
        return true;
    }

    private static CooldownKey warpCooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.DEFENDER,
                WARP_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.DEFENDER);
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.DEFENDER,
                List.of(
                        new LoadoutEntry(
                                ClassItemDefinition.simple(
                                        GUARDIANS_WARP,
                                        "minecraft:lime_dye",
                                        1,
                                        "Guardian's Warp",
                                        ClassItemPolicy.standardSoulbound()),
                                new InventoryPosition(4)),
                        new LoadoutEntry(
                                new ClassItemDefinition(
                                        ALERT_ITEM,
                                        "minecraft:prismarine_shard",
                                        1,
                                        "Alert Item",
                                        List.of("Place it at your feet to detect an enemy."),
                                        Map.of(),
                                        false,
                                        Optional.empty(),
                                        ClassItemPolicy.standardSoulbound()),
                                new InventoryPosition(5)),
                        new LoadoutEntry(
                                ClassItemDefinition.simple(
                                        ClassItemId.of(OfficialClassIds.DEFENDER, "chestplate"),
                                        "minecraft:chainmail_chestplate",
                                        1,
                                        "Chainmail Chestplate",
                                        ClassItemPolicy.passiveSoulbound()),
                                new EquipmentPosition(
                                        EquipmentPosition.EquipmentSlot.CHEST)))));
    }

    private final class DefenderListener implements Listener {
        @EventHandler(priority = EventPriority.HIGHEST)
        public void onWarp(PlayerInteractEvent event) {
            if (event.getHand() != EquipmentSlot.HAND
                    || (event.getAction() != Action.RIGHT_CLICK_AIR
                    && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                    || !environment.itemTagger().is(event.getItem(), GUARDIANS_WARP)) {
                return;
            }
            event.setCancelled(true);
            if (environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.DEFENDER)) {
                warp(event.getPlayer());
            }
        }
    }
}
