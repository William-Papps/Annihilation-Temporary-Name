package me.jadehypixel.annihilation.classes.impl.tinkerer;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.object.BlockObjectIndex;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Owns Tinkerer pads independently of the owner's current life and selected class. */
final class TinkererPadAbility implements Listener {
    private final ClassEnvironment environment;
    private final TinkererSettings settings;
    private final BlockObjectIndex<TinkererPad> bases = new BlockObjectIndex<>();
    private final BlockObjectIndex<TinkererPad> plates = new BlockObjectIndex<>();
    private final Set<TinkererPad> pads = new LinkedHashSet<>();
    private final Map<UUID, List<ItemStack>> pendingItems = new HashMap<>();
    private final Map<UUID, Integer> pendingExperience = new HashMap<>();

    TinkererPadAbility(ClassEnvironment environment, TinkererSettings settings) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.TINKERER)) {
            return;
        }
        Optional<TinkererPadType> selected = TinkererPadType.fromBase(
                event.getBlockPlaced().getType());
        if (selected.isEmpty()) {
            return;
        }

        TeamId team = environment.teams().teamOf(event.getPlayer().getUniqueId())
                .orElse(null);
        if (team == null) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text(
                    "Join a team before placing a PowerPad.", NamedTextColor.RED));
            return;
        }

        Block base = event.getBlockPlaced();
        Block plate = base.getRelative(BlockFace.UP);
        if (!plate.getType().isAir()) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text(
                    "A PowerPad needs one clear block above it.", NamedTextColor.RED));
            return;
        }

        TinkererPad pad = new TinkererPad(
                event.getPlayer().getUniqueId(),
                team,
                selected.orElseThrow(),
                BlockPosition.from(base.getLocation()),
                BlockPosition.from(plate.getLocation()),
                event.getBlockReplacedState().getBlockData(),
                plate.getBlockData());
        plate.setType(Material.STONE_PRESSURE_PLATE, false);
        bases.put(pad.base(), pad.ownerId(), pad);
        plates.put(pad.plate(), pad.ownerId(), pad);
        pads.add(pad);
        event.getPlayer().sendActionBar(Component.text(
                "PowerPad placed.", NamedTextColor.LIGHT_PURPLE));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        TinkererPad pad = find(event.getBlock()).orElse(null);
        if (pad == null) {
            return;
        }

        event.setCancelled(true);
        TeamId breakerTeam = environment.teams()
                .teamOf(event.getPlayer().getUniqueId())
                .orElse(null);
        if (breakerTeam == null) {
            event.getPlayer().sendActionBar(Component.text(
                    "Join a team before breaking a PowerPad.", NamedTextColor.RED));
            return;
        }

        remove(pad);
        if (breakerTeam == pad.ownerTeam()) {
            deliver(pad.ownerId(), new ItemStack(pad.type().baseMaterial()));
            notifyOwner(pad.ownerId(), "Your PowerPad was returned.");
            return;
        }

        deliver(pad.ownerId(), new ItemStack(pad.type().fragmentMaterial(), 4));
        deliver(event.getPlayer(), new ItemStack(pad.type().fragmentMaterial(), 4));
        notifyOwner(pad.ownerId(), "An enemy fragmented your PowerPad.");
        event.getPlayer().sendActionBar(Component.text(
                "Enemy PowerPad fragmented.", NamedTextColor.LIGHT_PURPLE));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.PHYSICAL || event.getClickedBlock() == null) {
            return;
        }
        TinkererPad pad = plates.find(BlockPosition.from(
                        event.getClickedBlock().getLocation()))
                .map(object -> object.value())
                .orElse(null);
        if (pad == null || !environment.teams().teamOf(event.getPlayer().getUniqueId())
                .filter(pad.ownerTeam()::equals)
                .isPresent()) {
            return;
        }

        Player recipient = event.getPlayer();
        PotionEffect current = recipient.getPotionEffect(pad.type().effectType());
        TinkererEffectRules.Decision decision = TinkererEffectRules.decide(
                pad.type().amplifier(),
                pad.type().durationTicks(settings),
                current == null ? null : current.getAmplifier(),
                current == null ? null : current.getDuration());
        if (!decision.apply()
                || !recipient.addPotionEffect(pad.type().effect(settings))) {
            return;
        }

        if (decision.newlyGranted() && settings.experiencePerNewBuff() > 0) {
            awardExperience(pad.ownerId(), settings.experiencePerNewBuff());
        }
        recipient.sendActionBar(Component.text(
                pad.type().effectType().getKey().getKey() + " "
                        + (pad.type().amplifier() + 1),
                NamedTextColor.LIGHT_PURPLE));
        recipient.playSound(
                recipient.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.55F,
                0.9F + (pad.type().amplifier() * 0.12F));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPhysics(BlockPhysicsEvent event) {
        if (isTracked(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(this::isTracked)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(this::isTracked)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isTracked);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isTracked);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        List<ItemStack> items = pendingItems.remove(playerId);
        if (items != null) {
            items.forEach(item -> deliver(event.getPlayer(), item));
        }
        Integer experience = pendingExperience.remove(playerId);
        if (experience != null && experience > 0) {
            event.getPlayer().giveExp(experience);
        }
    }

    void onRoundEnd() {
        for (TinkererPad pad : new ArrayList<>(pads)) {
            remove(pad);
        }
        pendingItems.clear();
        pendingExperience.clear();
    }

    void removeOwnedBy(UUID ownerId) {
        for (TinkererPad pad : new ArrayList<>(pads)) {
            if (pad.ownerId().equals(ownerId)) {
                remove(pad);
            }
        }
    }

    int padCount() {
        return pads.size();
    }

    private Optional<TinkererPad> find(Block block) {
        BlockPosition position = BlockPosition.from(block.getLocation());
        return bases.find(position)
                .or(() -> plates.find(position))
                .map(object -> object.value());
    }

    private boolean isTracked(Block block) {
        return find(block).isPresent();
    }

    private void remove(TinkererPad pad) {
        if (!pads.remove(pad)) {
            return;
        }
        bases.remove(pad.base());
        plates.remove(pad.plate());
        restore(pad.plate(), pad.originalPlate());
        restore(pad.base(), pad.originalBase());
    }

    private static void restore(
            BlockPosition position,
            org.bukkit.block.data.BlockData data
    ) {
        World world = Bukkit.getWorld(position.worldId());
        if (world != null) {
            world.getBlockAt(position.x(), position.y(), position.z())
                    .setBlockData(data, false);
        }
    }

    private void awardExperience(UUID ownerId, int amount) {
        Player owner = Bukkit.getPlayer(ownerId);
        if (owner != null && owner.isOnline()) {
            owner.giveExp(amount);
            return;
        }
        pendingExperience.merge(ownerId, amount, Integer::sum);
    }

    private void deliver(UUID recipientId, ItemStack item) {
        Player recipient = Bukkit.getPlayer(recipientId);
        if (recipient != null && recipient.isOnline()) {
            deliver(recipient, item);
            return;
        }
        pendingItems.computeIfAbsent(recipientId, ignored -> new ArrayList<>())
                .add(item.clone());
    }

    private static void deliver(Player recipient, ItemStack item) {
        recipient.getInventory().addItem(item.clone()).values().forEach(leftover ->
                recipient.getWorld().dropItemNaturally(recipient.getLocation(), leftover));
    }

    private static void notifyOwner(UUID ownerId, String message) {
        Player owner = Bukkit.getPlayer(ownerId);
        if (owner != null && owner.isOnline()) {
            owner.sendActionBar(Component.text(message, NamedTextColor.LIGHT_PURPLE));
        }
    }
}
