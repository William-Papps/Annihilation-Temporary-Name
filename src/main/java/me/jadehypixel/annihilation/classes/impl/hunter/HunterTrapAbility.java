package me.jadehypixel.annihilation.classes.impl.hunter;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Owns Hunter's four independently placed, visually private ground traps. */
final class HunterTrapAbility implements Listener {
    private final ClassEnvironment environment;
    private final HunterSettings settings;
    private final ClassItemId trapSnareId;
    private final Map<UUID, HunterTrapType> selections = new HashMap<>();
    private final Map<UUID, EnumMap<HunterTrapType, HunterTrap>> trapsByOwner =
            new HashMap<>();
    private final Map<BlockPosition, Set<HunterTrap>> trapsByBlock = new HashMap<>();

    HunterTrapAbility(
            ClassEnvironment environment,
            HunterSettings settings,
            ClassItemId trapSnareId
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.trapSnareId = Objects.requireNonNull(trapSnareId, "trapSnareId");
        environment.scheduler().runRepeating(
                settings.trapParticlePeriodTicks(),
                settings.trapParticlePeriodTicks(),
                this::renderFriendlyMarkers);
    }

    void onUnequip(UUID ownerId) {
        selections.remove(Objects.requireNonNull(ownerId, "ownerId"));
        removeOwnedTraps(ownerId);
    }

    void onRoundEnd() {
        selections.clear();
        trapsByOwner.clear();
        trapsByBlock.clear();
    }

    HunterTrapType selection(UUID ownerId) {
        return selections.getOrDefault(
                Objects.requireNonNull(ownerId, "ownerId"), HunterTrapType.FREEZE);
    }

    int trapCount() {
        return trapsByOwner.values().stream().mapToInt(Map::size).sum();
    }

    int occupiedBlockCount() {
        return trapsByBlock.size();
    }

    boolean occupiesBlock(Block block) {
        return trapsByBlock.containsKey(BlockPosition.from(
                Objects.requireNonNull(block, "block").getLocation()));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || event.useItemInHand() == Event.Result.DENY
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.HUNTER)
                || !environment.itemTagger().is(event.getItem(), trapSnareId)) {
            return;
        }

        Action action = event.getAction();
        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            event.setCancelled(true);
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            openSelectionMenu(event.getPlayer());
            return;
        }
        if (action != Action.LEFT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }

        event.setCancelled(true);
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        place(event.getPlayer(), event.getClickedBlock());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof HunterTrapMenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || !player.getUniqueId().equals(holder.ownerId())
                || event.getRawSlot() >= event.getView().getTopInventory().getSize()) {
            return;
        }
        int[] slots = {1, 3, 5, 7};
        HunterTrapType[] types = HunterTrapType.values();
        for (int index = 0; index < slots.length; index++) {
            if (event.getRawSlot() == slots[index]) {
                selections.put(player.getUniqueId(), types[index]);
                player.closeInventory();
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7F, 1.3F);
                player.sendActionBar(Component.text(
                        types[index].displayName() + " Trap selected.", NamedTextColor.GOLD));
                return;
            }
        }
    }

    private void openSelectionMenu(Player player) {
        try {
            Inventory inventory = environment.menus().openChest(
                    player,
                    new HunterTrapMenuHolder(player.getUniqueId()),
                    9,
                    Component.text("Select Hunter Trap", NamedTextColor.DARK_GREEN));
            int[] slots = {1, 3, 5, 7};
            HunterTrapType[] types = HunterTrapType.values();
            for (int index = 0; index < types.length; index++) {
                ItemStack item = new ItemStack(types[index].markerMaterial());
                ItemMeta meta = item.getItemMeta();
                meta.displayName(Component.text(types[index].displayName() + " Trap",
                                selection(player.getUniqueId()) == types[index]
                                        ? NamedTextColor.GREEN : NamedTextColor.GOLD)
                        .decoration(TextDecoration.ITALIC, false));
                item.setItemMeta(meta);
                inventory.setItem(slots[index], item);
            }
        } catch (UnsupportedOperationException unsupportedTestMenu) {
            cycle(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        BlockPosition from = supportPosition(event.getFrom());
        BlockPosition to = supportPosition(event.getTo());
        if (from.equals(to)) {
            return;
        }
        Set<HunterTrap> present = trapsByBlock.get(to);
        if (present == null || present.isEmpty()) {
            return;
        }

        Player target = event.getPlayer();
        for (HunterTrap trap : List.copyOf(present)) {
            if (environment.teams().areEnemies(trap.ownerId(), target.getUniqueId())) {
                trigger(trap, target);
            }
        }
    }

    private void cycle(Player player) {
        HunterTrapType next = selection(player.getUniqueId()).next();
        selections.put(player.getUniqueId(), next);
        player.sendActionBar(Component.text(
                next.displayName() + " Trap selected. Left-click a surface to place it.",
                NamedTextColor.GOLD));
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6F, 1.25F);
    }

    private void place(Player player, Block center) {
        HunterTrapType type = selection(player.getUniqueId());
        CooldownKey cooldown = trapCooldown(player.getUniqueId(), type);
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    player,
                    type.displayName() + " Trap",
                    environment.cooldowns().remaining(cooldown));
            return;
        }
        if (!environment.regions().isInsidePlayableMap(center.getLocation())
                || environment.regions().isProtectedFor(
                player.getUniqueId(), center.getLocation())
                || environment.regions().isInsideBossArena(center.getLocation())) {
            player.sendActionBar(Component.text(
                    "You cannot place a trap here.", NamedTextColor.RED));
            return;
        }
        TeamId ownerTeam = environment.teams().teamOf(player.getUniqueId()).orElse(null);
        if (ownerTeam == null) {
            player.sendActionBar(Component.text(
                    "Join a team before placing a trap.", NamedTextColor.RED));
            return;
        }

        Set<BlockPosition> footprint = new LinkedHashSet<>();
        for (HunterRules.Offset offset : HunterRules.footprintOffsets(
                settings.trapFootprintRadius())) {
            Block candidate = center.getRelative(offset.x(), 0, offset.z());
            if (isTrapSurface(candidate)
                    && environment.regions().isInsidePlayableMap(candidate.getLocation())) {
                footprint.add(BlockPosition.from(candidate.getLocation()));
            }
        }
        if (footprint.isEmpty()) {
            player.sendActionBar(Component.text(
                    "A trap needs at least one solid surface block.", NamedTextColor.RED));
            return;
        }

        EnumMap<HunterTrapType, HunterTrap> owned = trapsByOwner.computeIfAbsent(
                player.getUniqueId(), ignored -> new EnumMap<>(HunterTrapType.class));
        HunterTrap previous = owned.get(type);
        if (previous != null) {
            unregister(previous);
        }
        HunterTrap trap = new HunterTrap(
                player.getUniqueId(), ownerTeam, type, footprint);
        register(trap);
        environment.cooldowns().start(cooldown, settings.trapCooldown());
        renderPlacement(trap);
        player.sendActionBar(Component.text(
                type.displayName() + " Trap placed over " + footprint.size()
                        + (footprint.size() == 1 ? " block." : " blocks."),
                NamedTextColor.GOLD));
    }

    private void trigger(HunterTrap trap, Player target) {
        unregister(trap);
        Player owner = Bukkit.getPlayer(trap.ownerId());
        Location center = center(trap);
        World world = target.getWorld();
        world.spawnParticle(Particle.FIREWORK, center, 18, 0.45D, 0.35D, 0.45D, 0.03D);
        world.playSound(center, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.8F, 1.15F);

        switch (trap.type()) {
            case FREEZE -> apply(target, PotionEffectType.SLOWNESS,
                    settings.freezeSlownessLevel(), settings.freezeDuration());
            case BLAST -> blast(owner, target, center);
            case DECAY -> apply(target, PotionEffectType.WITHER,
                    settings.decayWitherLevel(), settings.decayDuration());
            case LEVITATION -> {
                apply(target, PotionEffectType.LEVITATION,
                        settings.levitationLevel(), settings.levitationDuration());
                apply(target, PotionEffectType.SLOWNESS,
                        settings.levitationSlownessLevel(), settings.levitationDuration());
            }
        }
        if (owner != null && owner.isOnline()) {
            owner.sendActionBar(Component.text(
                    target.getName() + " triggered your "
                            + trap.type().displayName() + " Trap.",
                    NamedTextColor.GOLD));
        }
    }

    private void blast(Player owner, Player target, Location center) {
        target.getWorld().spawnParticle(
                Particle.EXPLOSION, center, 2, 0.15D, 0.1D, 0.15D, 0.0D);
        target.getWorld().playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1.0F, 1.0F);
        if (owner != null && owner.isOnline() && settings.blastDamage() > 0.0D) {
            environment.combat().damage(owner, target, new ClassDamage(
                    settings.blastDamage(), DamageKind.EXPLOSION, false, false, true));
        }
        Vector direction = target.getLocation().toVector().subtract(center.toVector());
        if (direction.setY(0.0D).lengthSquared() == 0.0D && owner != null) {
            direction = target.getLocation().toVector().subtract(owner.getLocation().toVector());
        }
        target.setVelocity(HunterRules.knockback(
                direction,
                settings.blastHorizontalKnockback(),
                settings.blastVerticalKnockback()));
    }

    private static void apply(
            Player target,
            PotionEffectType type,
            int level,
            Duration duration
    ) {
        target.addPotionEffect(new PotionEffect(
                type,
                durationTicks(duration),
                level - 1,
                false,
                true,
                true));
    }

    private void renderPlacement(HunterTrap trap) {
        World world = world(trap);
        if (world == null) {
            return;
        }
        for (BlockPosition position : trap.blocks()) {
            world.spawnParticle(
                    Particle.BLOCK,
                    markerLocation(world, position),
                    8,
                    0.35D,
                    0.2D,
                    0.35D,
                    0.02D,
                    trap.type().markerMaterial().createBlockData());
        }
    }

    private void renderFriendlyMarkers() {
        for (EnumMap<HunterTrapType, HunterTrap> traps : trapsByOwner.values()) {
            for (HunterTrap trap : traps.values()) {
                World world = world(trap);
                if (world == null) {
                    continue;
                }
                for (Player viewer : Bukkit.getOnlinePlayers()) {
                    if (!viewer.getWorld().equals(world)
                            || !environment.teams().areAllies(
                            trap.ownerId(), viewer.getUniqueId())) {
                        continue;
                    }
                    for (BlockPosition position : trap.blocks()) {
                        viewer.spawnParticle(
                                Particle.BLOCK,
                                markerLocation(world, position),
                                2,
                                0.18D,
                                0.12D,
                                0.18D,
                                0.01D,
                                trap.type().markerMaterial().createBlockData());
                    }
                }
            }
        }
    }

    private void register(HunterTrap trap) {
        trapsByOwner.computeIfAbsent(
                        trap.ownerId(), ignored -> new EnumMap<>(HunterTrapType.class))
                .put(trap.type(), trap);
        for (BlockPosition position : trap.blocks()) {
            trapsByBlock.computeIfAbsent(position, ignored -> new LinkedHashSet<>()).add(trap);
        }
    }

    private void unregister(HunterTrap trap) {
        EnumMap<HunterTrapType, HunterTrap> owned = trapsByOwner.get(trap.ownerId());
        if (owned != null) {
            owned.remove(trap.type(), trap);
            if (owned.isEmpty()) {
                trapsByOwner.remove(trap.ownerId());
            }
        }
        for (BlockPosition position : trap.blocks()) {
            Set<HunterTrap> present = trapsByBlock.get(position);
            if (present != null) {
                present.remove(trap);
                if (present.isEmpty()) {
                    trapsByBlock.remove(position);
                }
            }
        }
    }

    private void removeOwnedTraps(UUID ownerId) {
        EnumMap<HunterTrapType, HunterTrap> owned = trapsByOwner.get(ownerId);
        if (owned != null) {
            new ArrayList<>(owned.values()).forEach(this::unregister);
        }
    }

    private static boolean isTrapSurface(Block block) {
        Material type = block.getType();
        return !type.isAir() && !block.isLiquid();
    }

    private static BlockPosition supportPosition(Location location) {
        return BlockPosition.from(location.clone().subtract(0.0D, 0.05D, 0.0D));
    }

    private static Location markerLocation(World world, BlockPosition position) {
        return new Location(
                world,
                position.x() + 0.5D,
                position.y() + 1.08D,
                position.z() + 0.5D);
    }

    private static World world(HunterTrap trap) {
        return Bukkit.getWorld(trap.blocks().iterator().next().worldId());
    }

    private static Location center(HunterTrap trap) {
        World world = world(trap);
        if (world == null) {
            throw new IllegalStateException("Trap world is no longer loaded");
        }
        double x = trap.blocks().stream().mapToDouble(BlockPosition::x).average().orElseThrow();
        double y = trap.blocks().stream().mapToDouble(BlockPosition::y).average().orElseThrow();
        double z = trap.blocks().stream().mapToDouble(BlockPosition::z).average().orElseThrow();
        return new Location(world, x + 0.5D, y + 1.0D, z + 0.5D);
    }

    private static int durationTicks(Duration duration) {
        return Math.toIntExact(duration.toMillis() / 50L);
    }

    private static CooldownKey trapCooldown(UUID ownerId, HunterTrapType type) {
        return new CooldownKey(
                OfficialClassIds.HUNTER,
                "trap_" + type.id(),
                CooldownScope.PLAYER,
                ownerId.toString());
    }
}
