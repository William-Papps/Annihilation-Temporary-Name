package me.jadehypixel.annihilation.classes.impl.builder;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

final class BuilderDelayingBlockAbility implements Listener {
    private final ClassEnvironment environment;
    private final BuilderSettings settings;
    private final ClassItemDefinition definition;
    private final ClassItemId itemId;
    private final Map<BlockPosition, DelayingBlock> blocks = new HashMap<>();

    BuilderDelayingBlockAbility(
            ClassEnvironment environment,
            BuilderSettings settings,
            ClassItemDefinition definition
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.definition = Objects.requireNonNull(definition, "definition");
        this.itemId = definition.id();
    }

    int blockCount() {
        return blocks.size();
    }

    boolean highlightsEngineerCharge(Location location, TeamId chargeTeam) {
        return nearest(
                location,
                settings.delayingRadius(),
                block -> block.team() != chargeTeam).isPresent();
    }

    boolean defusesEngineerCharge(
            Location location,
            TeamId chargeTeam,
            boolean dynamite
    ) {
        return !dynamite && highlightsEngineerCharge(location, chargeTeam);
    }

    void onResourceRegeneration(Location location) {
        DelayingBlock block = blocks.get(BlockPosition.from(location));
        if (block != null) {
            remove(block, ReturnMode.OWNER);
        }
    }

    void onRoundEnd() {
        for (DelayingBlock block : List.copyOf(blocks.values())) {
            remove(block, ReturnMode.NONE);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!environment.itemTagger().is(event.getItemInHand(), itemId)) {
            return;
        }
        Player player = event.getPlayer();
        TeamId team = environment.teams().teamOf(player.getUniqueId()).orElse(null);
        if (team == null) {
            event.setCancelled(true);
            player.sendActionBar(Component.text(
                    "Join a team before placing a Delaying Block.", NamedTextColor.RED));
            return;
        }
        Location location = event.getBlockPlaced().getLocation();
        Optional<DelayingBlock> conflict =
                nearestPlacementConflict(location);
        if (conflict.isPresent()) {
            event.setCancelled(true);
            player.sendActionBar(Component.text(
                    "Too close to another Delaying Block.", NamedTextColor.RED));
            showRadius(player, conflict.orElseThrow().location(), 1.0D);
            player.playSound(
                    player.getLocation(),
                    Sound.BLOCK_NOTE_BLOCK_BASS,
                    0.8F,
                    0.7F);
            return;
        }
        DelayingBlock block = new DelayingBlock(
                UUID.randomUUID(),
                BlockPosition.from(location),
                location.clone(),
                player.getUniqueId(),
                team,
                environment.gameInstanceId(location),
                event.getBlockReplacedState().getBlockData().clone());
        blocks.put(block.position(), block);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null) {
            return;
        }
        DelayingBlock block = blocks.get(BlockPosition.from(
                event.getClickedBlock().getLocation()));
        if (block == null) {
            return;
        }
        if (environment.teams().teamOf(event.getPlayer().getUniqueId())
                .filter(block.team()::equals)
                .isEmpty()) {
            return;
        }
        event.setCancelled(true);
        showRadius(event.getPlayer(), block.location(), settings.delayingRadius());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDelayingBlockBreak(BlockBreakEvent event) {
        DelayingBlock block = blocks.get(BlockPosition.from(event.getBlock().getLocation()));
        if (block == null) {
            return;
        }
        Player breaker = event.getPlayer();
        UUID breakerId = breaker.getUniqueId();
        boolean friendly = environment.teams().teamOf(breakerId)
                .filter(block.team()::equals)
                .isPresent();
        boolean enemy = environment.teams().teamOf(breakerId)
                .filter(team -> team != block.team())
                .isPresent();
        if (!friendly && !enemy) {
            event.setCancelled(true);
            return;
        }
        event.setCancelled(true);
        if (enemy) {
            remove(block, ReturnMode.DROP);
        } else {
            remove(block, ReturnMode.OWNER);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProtectedBlockBreak(BlockBreakEvent event) {
        Player breaker = event.getPlayer();
        Optional<DelayingBlock> field = nearest(
                event.getBlock().getLocation(),
                settings.delayingRadius(),
                block -> environment.teams().teamOf(breaker.getUniqueId())
                        .filter(team -> team != block.team())
                        .isPresent());
        field.ifPresent(block -> applyDelay(breaker, block.location()));
    }

    private Optional<DelayingBlock> nearestPlacementConflict(
            Location location
    ) {
        DelayingBlock closest = null;
        double closestDistance = Double.POSITIVE_INFINITY;
        for (DelayingBlock block : blocks.values()) {
            if (!sameWorld(location, block.location())) {
                continue;
            }
            double distance = location.distanceSquared(block.location());
            double spacing = settings.placementDistance();
            if (distance <= spacing * spacing && distance < closestDistance) {
                closest = block;
                closestDistance = distance;
            }
        }
        return Optional.ofNullable(closest);
    }

    private Optional<DelayingBlock> nearest(
            Location location,
            double radius,
            java.util.function.Predicate<DelayingBlock> filter
    ) {
        DelayingBlock closest = null;
        double closestDistance = Double.POSITIVE_INFINITY;
        double radiusSquared = radius * radius;
        for (DelayingBlock block : blocks.values()) {
            if (!sameWorld(location, block.location())
                    || filter != null && !filter.test(block)) {
                continue;
            }
            double distance = location.distanceSquared(block.location());
            if (distance <= radiusSquared && distance < closestDistance) {
                closest = block;
                closestDistance = distance;
            }
        }
        return Optional.ofNullable(closest);
    }

    private void applyDelay(Player enemy, Location source) {
        int amplifier = environment.activeClassGuard().isActive(
                enemy, OfficialClassIds.ENGINEER)
                ? settings.engineerDelayingAmplifier()
                : settings.delayingAmplifier();
        enemy.addPotionEffect(new PotionEffect(
                PotionEffectType.MINING_FATIGUE,
                durationTicks(settings.delayingDuration()),
                amplifier,
                true,
                true,
                true));
        enemy.getWorld().spawnParticle(
                Particle.ELECTRIC_SPARK,
                enemy.getLocation().add(0.0D, 1.0D, 0.0D),
                12,
                0.35D,
                0.45D,
                0.35D,
                0.02D);
        enemy.getWorld().playSound(
                source, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.7F, 1.4F);
    }

    private void showRadius(Player viewer, Location center, double radius) {
        int points = 48;
        for (int index = 0; index < points; index++) {
            double angle = Math.PI * 2.0D * index / points;
            viewer.spawnParticle(
                    Particle.ELECTRIC_SPARK,
                    center.clone().add(
                            Math.cos(angle) * radius,
                            0.6D,
                            Math.sin(angle) * radius),
                    1,
                    0.0D,
                    0.0D,
                    0.0D,
                    0.0D);
        }
    }

    private void remove(DelayingBlock block, ReturnMode returnMode) {
        if (!blocks.remove(block.position(), block)) {
            return;
        }
        Block worldBlock = block.location().getBlock();
        worldBlock.setBlockData(block.originalData(), false);
        if (returnMode == ReturnMode.NONE) {
            return;
        }
        ItemStack item = environment.itemFactory().create(definition);
        if (returnMode == ReturnMode.DROP) {
            worldBlock.getWorld().dropItemNaturally(block.location().add(0.5D, 0.5D, 0.5D), item);
            return;
        }
        environment.itemReturns().returnItem(
                block.ownerId(),
                item,
                "delaying-block:" + block.placedBlockId(),
                block.gameInstanceId());
    }

    private static boolean sameWorld(Location first, Location second) {
        return first.getWorld() != null && first.getWorld().equals(second.getWorld());
    }

    private static int durationTicks(java.time.Duration duration) {
        return Math.toIntExact(Math.max(1L, (duration.toMillis() + 49L) / 50L));
    }

    private enum ReturnMode {
        NONE,
        OWNER,
        DROP
    }

    private record DelayingBlock(
            UUID placedBlockId,
            BlockPosition position,
            Location location,
            UUID ownerId,
            TeamId team,
            String gameInstanceId,
            BlockData originalData
    ) {
        private DelayingBlock {
            Objects.requireNonNull(placedBlockId, "placedBlockId");
            Objects.requireNonNull(position, "position");
            location = Objects.requireNonNull(location, "location").clone();
            Objects.requireNonNull(ownerId, "ownerId");
            Objects.requireNonNull(team, "team");
            gameInstanceId = Objects.requireNonNull(
                    gameInstanceId, "gameInstanceId");
            originalData = Objects.requireNonNull(originalData, "originalData").clone();
        }
    }
}
