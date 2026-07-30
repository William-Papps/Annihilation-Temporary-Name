package me.jadehypixel.annihilation.classes.impl.bloodmage;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.classes.object.TerrainMutationProtection;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Round-persistent cursed terrain with overlap-safe restoration. */
final class BloodmageTerraformAbility implements Listener {
    private static final String ABILITY_ID = "bloodcursed_terraform";

    private final ClassEnvironment environment;
    private final BloodmageSettings settings;
    private final ClassItemId itemId;
    private final TerrainMutationProtection objectProtection;
    private final Map<UUID, TerraformZone> zones = new HashMap<>();
    private final Map<BlockPosition, MutatedBlock> mutations = new HashMap<>();

    BloodmageTerraformAbility(
            ClassEnvironment environment,
            BloodmageSettings settings,
            ClassItemId itemId,
            TerrainMutationProtection objectProtection
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.itemId = Objects.requireNonNull(itemId, "itemId");
        this.objectProtection = Objects.requireNonNull(objectProtection, "objectProtection");
        environment.scheduler().runRepeating(
                settings.terraformPulsePeriodTicks(),
                settings.terraformPulsePeriodTicks(),
                this::pulseZones);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.useItemInHand() == Event.Result.DENY
                || event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.BLOODMAGE)
                || !environment.itemTagger().is(event.getItem(), itemId)) {
            return;
        }
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        activate(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (isMutated(event.getBlock())) {
            event.setCancelled(true);
            event.setDropItems(false);
            event.setExpToDrop(0);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (isMutated(event.getBlockPlaced())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        if (isMutated(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockFade(BlockFadeEvent event) {
        if (isMutated(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPhysics(BlockPhysicsEvent event) {
        if (isMutated(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFluidFlow(BlockFromToEvent event) {
        if (isMutated(event.getToBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(this::isMutated)
                || event.getBlocks().stream()
                .map(block -> block.getRelative(event.getDirection()))
                .anyMatch(this::isMutated)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(this::isMutated)
                || event.getBlocks().stream()
                .map(block -> block.getRelative(event.getDirection()))
                .anyMatch(this::isMutated)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isMutated);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isMutated);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (isMutated(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    void onResourceRegeneration(Location location) {
        BlockPosition position = BlockPosition.from(
                Objects.requireNonNull(location, "location"));
        MutatedBlock mutation = mutations.remove(position);
        if (mutation == null) {
            return;
        }
        for (UUID zoneId : Set.copyOf(mutation.zoneIds)) {
            TerraformZone zone = zones.get(zoneId);
            if (zone != null) {
                zone.blocks.remove(position);
            }
        }
        restore(mutation);
    }

    void onRoundEnd() {
        for (TerraformZone zone : zones.values()) {
            cancel(zone.expiry);
            cancel(zone.immunityExpiry);
        }
        zones.clear();
        for (MutatedBlock mutation : mutations.values()) {
            restore(mutation);
        }
        mutations.clear();
    }

    int zoneCount() {
        return zones.size();
    }

    int mutatedBlockCount() {
        return mutations.size();
    }

    private void activate(Player caster) {
        CooldownKey cooldown = cooldown(caster.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    caster, "Bloodcursed Terraform", environment.cooldowns().remaining(cooldown));
            return;
        }
        Location origin = caster.getLocation();
        if (!environment.regions().isInsidePlayableMap(origin)
                || environment.regions().isProtectedFor(caster.getUniqueId(), origin)) {
            caster.sendActionBar(Component.text(
                    "You cannot terraform this protected area.", NamedTextColor.RED));
            return;
        }
        if (environment.regions().isInsideBossArena(origin)) {
            caster.sendActionBar(Component.text(
                    "Bloodcursed Terraform cannot be used in the Boss world.",
                    NamedTextColor.RED));
            return;
        }

        UUID zoneId = UUID.randomUUID();
        TerraformZone zone = new TerraformZone(
                zoneId,
                caster.getUniqueId(),
                origin.clone(),
                settings.terraformHorizontalRadius(),
                settings.terraformVerticalSearch() + settings.terraformDepth());
        mutateTerrain(caster, zone);
        if (zone.blocks.isEmpty()) {
            caster.sendActionBar(Component.text(
                    "There is no terrain here to corrupt.", NamedTextColor.RED));
            return;
        }

        captureInitialImmunity(zone, caster.getWorld());
        zones.put(zoneId, zone);
        pulseZone(zone);
        zone.immunityExpiry = environment.scheduler().runLater(
                durationTicks(settings.terraformInitialImmunity()),
                zone.initiallyImmune::clear);
        zone.expiry = environment.scheduler().runLater(
                durationTicks(settings.terraformLifetime()),
                () -> expireZone(zoneId));
        environment.cooldowns().start(cooldown, settings.terraformCooldown());

        caster.getWorld().spawnParticle(
                Particle.SOUL_FIRE_FLAME,
                origin.clone().add(0.0D, 0.5D, 0.0D),
                80,
                settings.terraformHorizontalRadius() * 0.55D,
                0.7D,
                settings.terraformHorizontalRadius() * 0.55D,
                0.025D);
        caster.getWorld().playSound(origin, Sound.ENTITY_WITHER_SPAWN, 0.45F, 1.65F);
        caster.sendActionBar(Component.text(
                "The land has been bloodcursed.", NamedTextColor.DARK_RED));
    }

    private void mutateTerrain(Player caster, TerraformZone zone) {
        Location origin = zone.origin;
        World world = origin.getWorld();
        if (world == null) {
            return;
        }
        for (BloodmageRules.HorizontalOffset offset
                : BloodmageRules.terraformOffsets(zone.horizontalRadius)) {
            Block surface = findSurface(
                    world,
                    origin.getBlockX() + offset.x(),
                    origin.getBlockY(),
                    origin.getBlockZ() + offset.z());
            if (surface == null) {
                continue;
            }
            for (int depth = 0; depth < settings.terraformDepth(); depth++) {
                Block block = world.getBlockAt(
                        surface.getX(), surface.getY() - depth, surface.getZ());
                mutate(caster, zone, block, depth == 0);
            }
        }
    }

    private Block findSurface(World world, int x, int centerY, int z) {
        int maximum = Math.min(world.getMaxHeight() - 1,
                centerY + settings.terraformVerticalSearch());
        int minimum = Math.max(world.getMinHeight(),
                centerY - settings.terraformVerticalSearch());
        for (int y = maximum; y >= minimum; y--) {
            Block block = world.getBlockAt(x, y, z);
            if (block.getType().isSolid()
                    && (y == world.getMaxHeight() - 1
                    || !world.getBlockAt(x, y + 1, z).getType().isSolid())) {
                return block;
            }
        }
        return null;
    }

    private void mutate(Player caster, TerraformZone zone, Block block, boolean surface) {
        BlockPosition position = BlockPosition.from(block.getLocation());
        MutatedBlock existing = mutations.get(position);
        if (existing != null) {
            existing.zoneIds.add(zone.id);
            zone.blocks.add(position);
            return;
        }
        Material original = block.getType();
        if (!original.isSolid()
                || original == Material.BEDROCK
                || original == Material.BARRIER
                || block.getState() instanceof TileState
                || !environment.regions().isInsidePlayableMap(block.getLocation())
                || environment.regions().isProtectedFor(
                caster.getUniqueId(), block.getLocation())
                || objectProtection.isProtected(block.getLocation())) {
            return;
        }
        Material replacement = BloodmageRules.replacement(original, surface);
        MutatedBlock mutation = new MutatedBlock(
                block,
                block.getBlockData().clone(),
                replacement,
                new HashSet<>(Set.of(zone.id)));
        mutations.put(position, mutation);
        zone.blocks.add(position);
        block.setType(replacement, false);
    }

    private void captureInitialImmunity(TerraformZone zone, World world) {
        for (Player target : world.getNearbyPlayers(
                zone.origin,
                zone.horizontalRadius + 1.0D,
                zone.verticalRadius + 1.0D,
                zone.horizontalRadius + 1.0D)) {
            if (inside(zone, target) && environment.teams().areEnemies(
                    zone.casterId, target.getUniqueId())) {
                zone.initiallyImmune.add(target.getUniqueId());
            }
        }
    }

    private void pulseZones() {
        for (TerraformZone zone : zones.values()) {
            pulseZone(zone);
        }
    }

    private void pulseZone(TerraformZone zone) {
            World world = zone.origin.getWorld();
            if (world == null) {
                return;
            }
            Set<UUID> currentlyInside = new HashSet<>();
            for (Player target : world.getNearbyPlayers(
                    zone.origin,
                    zone.horizontalRadius + 1.0D,
                    zone.verticalRadius + 1.0D,
                    zone.horizontalRadius + 1.0D)) {
                UUID targetId = target.getUniqueId();
                if (!inside(zone, target)
                        || !environment.teams().areEnemies(zone.casterId, targetId)) {
                    continue;
                }
                currentlyInside.add(targetId);
                if (!zone.initiallyImmune.contains(targetId)
                        && zone.effectAppliedInside.add(targetId)) {
                    applyTerrainEffects(target);
                }
            }
            zone.effectAppliedInside.retainAll(currentlyInside);
    }

    private boolean inside(TerraformZone zone, Player target) {
        return BloodmageRules.isInsideTerraform(
                target.getX(), target.getY(), target.getZ(),
                zone.origin.getX(), zone.origin.getY(), zone.origin.getZ(),
                zone.horizontalRadius, zone.verticalRadius);
    }

    private void applyTerrainEffects(Player target) {
        int duration = durationTicks(settings.terraformEffectDuration());
        target.addPotionEffect(effect(PotionEffectType.WITHER, duration));
        target.addPotionEffect(effect(PotionEffectType.DARKNESS, duration));
        target.addPotionEffect(effect(PotionEffectType.HUNGER, duration));
        target.sendActionBar(Component.text(
                "The bloodcursed terrain is draining you.", NamedTextColor.DARK_RED));
    }

    private void expireZone(UUID zoneId) {
        TerraformZone zone = zones.remove(zoneId);
        if (zone == null) {
            return;
        }
        cancel(zone.expiry);
        cancel(zone.immunityExpiry);
        for (BlockPosition position : Set.copyOf(zone.blocks)) {
            MutatedBlock mutation = mutations.get(position);
            if (mutation == null || !mutation.zoneIds.remove(zoneId)) {
                continue;
            }
            if (mutation.zoneIds.isEmpty() && mutations.remove(position, mutation)) {
                restore(mutation);
            }
        }
    }

    private boolean isMutated(Block block) {
        return mutations.containsKey(BlockPosition.from(block.getLocation()));
    }

    private static void restore(MutatedBlock mutation) {
        Material current = mutation.block.getType();
        if (current == mutation.replacement || current.isAir()) {
            mutation.block.setBlockData(mutation.original, false);
        }
    }

    private static PotionEffect effect(PotionEffectType type, int durationTicks) {
        return new PotionEffect(type, durationTicks, 0, false, true, true);
    }

    private static CooldownKey cooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.BLOODMAGE,
                ABILITY_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static int durationTicks(Duration duration) {
        return Math.toIntExact(Math.max(1L, (duration.toMillis() + 49L) / 50L));
    }

    private static void cancel(ScheduledTask task) {
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private static final class TerraformZone {
        private final UUID id;
        private final UUID casterId;
        private final Location origin;
        private final int horizontalRadius;
        private final int verticalRadius;
        private final Set<BlockPosition> blocks = new HashSet<>();
        private final Set<UUID> initiallyImmune = new HashSet<>();
        private final Set<UUID> effectAppliedInside = new HashSet<>();
        private ScheduledTask expiry;
        private ScheduledTask immunityExpiry;

        private TerraformZone(
                UUID id,
                UUID casterId,
                Location origin,
                int horizontalRadius,
                int verticalRadius
        ) {
            this.id = id;
            this.casterId = casterId;
            this.origin = origin;
            this.horizontalRadius = horizontalRadius;
            this.verticalRadius = verticalRadius;
        }
    }

    private static final class MutatedBlock {
        private final Block block;
        private final BlockData original;
        private final Material replacement;
        private final Set<UUID> zoneIds;

        private MutatedBlock(
                Block block,
                BlockData original,
                Material replacement,
                Set<UUID> zoneIds
        ) {
            this.block = block;
            this.original = original;
            this.replacement = replacement;
            this.zoneIds = zoneIds;
        }
    }
}
