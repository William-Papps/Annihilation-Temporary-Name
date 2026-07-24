package me.jadehypixel.annihilation.classes.impl.farmer;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

final class FarmerAbility implements Listener {
    private static final String FEAST_COOLDOWN_ID = "feast";
    private static final String FAMINE_COOLDOWN_ID = "famine";
    private static final int HUNGER_TWENTY_AMPLIFIER = 19;
    private static final Set<Material> CROPS = Set.of(
            Material.WHEAT,
            Material.CARROTS,
            Material.POTATOES,
            Material.BEETROOTS,
            Material.NETHER_WART);
    private static final Set<Material> TALL_GRASS = Set.of(
            Material.SHORT_GRASS,
            Material.TALL_GRASS);

    private final ClassEnvironment environment;
    private final FarmerSettings settings;
    private final ClassItemId feastId;
    private final ClassItemId famineId;
    private final Map<BlockPosition, ProtectedCrop> protectedCrops = new HashMap<>();
    private final Map<UUID, FamineSession> famineVictims = new HashMap<>();
    private long roundGeneration;

    FarmerAbility(
            ClassEnvironment environment,
            FarmerSettings settings,
            ClassItemId feastId,
            ClassItemId famineId
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.feastId = Objects.requireNonNull(feastId, "feastId");
        this.famineId = Objects.requireNonNull(famineId, "famineId");
    }

    boolean activateFeast(Player farmer) {
        Player checkedFarmer = Objects.requireNonNull(farmer, "farmer");
        if (!isFarmer(checkedFarmer)) {
            return false;
        }
        CooldownKey key = cooldown(checkedFarmer.getUniqueId(), FEAST_COOLDOWN_ID);
        if (!environment.cooldowns().isReady(key)) {
            environment.cooldownDisplay().show(
                    checkedFarmer, "Feast", environment.cooldowns().remaining(key));
            return false;
        }

        for (Player recipient : environment.plugin().getServer().getOnlinePlayers()) {
            UUID recipientId = recipient.getUniqueId();
            if ((!recipientId.equals(checkedFarmer.getUniqueId())
                    && !environment.teams().areAllies(
                    checkedFarmer.getUniqueId(), recipientId))
                    || !FarmerRules.isWithinRadius(
                    checkedFarmer.getLocation(), recipient.getLocation(), settings.abilityRadius())) {
                continue;
            }
            recipient.setFoodLevel(20);
            recipient.setSaturation(Math.max(recipient.getSaturation(), settings.feastSaturation()));
            clearFamine(recipientId, true);
            recipient.removePotionEffect(PotionEffectType.HUNGER);
            recipient.sendActionBar(Component.text(
                    checkedFarmer.equals(recipient)
                            ? "You shared a Feast."
                            : checkedFarmer.getName() + " shared a Feast with you.",
                    NamedTextColor.GOLD));
            recipient.spawnParticle(
                    Particle.COMPOSTER,
                    recipient.getLocation().add(0.0D, 1.0D, 0.0D),
                    12,
                    0.35D,
                    0.45D,
                    0.35D,
                    0.0D);
            recipient.playSound(
                    recipient.getLocation(), Sound.ENTITY_GENERIC_EAT, 0.8F, 1.1F);
        }
        environment.cooldowns().start(key, settings.feastCooldown());
        return true;
    }

    boolean activateFamine(Player farmer) {
        Player checkedFarmer = Objects.requireNonNull(farmer, "farmer");
        if (!isFarmer(checkedFarmer)) {
            return false;
        }
        CooldownKey key = cooldown(checkedFarmer.getUniqueId(), FAMINE_COOLDOWN_ID);
        if (!environment.cooldowns().isReady(key)) {
            environment.cooldownDisplay().show(
                    checkedFarmer, "Famine", environment.cooldowns().remaining(key));
            return false;
        }

        for (Player victim : environment.plugin().getServer().getOnlinePlayers()) {
            if (!environment.teams().areEnemies(
                    checkedFarmer.getUniqueId(), victim.getUniqueId())
                    || !FarmerRules.isWithinRadius(
                    checkedFarmer.getLocation(), victim.getLocation(), settings.abilityRadius())) {
                continue;
            }
            applyFamine(victim);
            victim.sendActionBar(Component.text(
                    checkedFarmer.getName() + " inflicted Famine on you.",
                    NamedTextColor.DARK_RED));
            victim.spawnParticle(
                    Particle.ANGRY_VILLAGER,
                    victim.getLocation().add(0.0D, 1.0D, 0.0D),
                    8,
                    0.35D,
                    0.45D,
                    0.35D,
                    0.0D);
            victim.playSound(
                    victim.getLocation(), Sound.ENTITY_HUSK_AMBIENT, 0.7F, 0.8F);
        }
        environment.cooldowns().start(key, settings.famineCooldown());
        return true;
    }

    void onRoundEnd() {
        roundGeneration++;
        for (ProtectedCrop crop : List.copyOf(protectedCrops.values())) {
            crop.expiry().cancel();
        }
        protectedCrops.clear();
        for (UUID victimId : List.copyOf(famineVictims.keySet())) {
            clearFamine(victimId, true);
        }
        environment.cooldowns().clear(OfficialClassIds.FARMER);
    }

    int protectedCropCount() {
        return protectedCrops.size();
    }

    int famineVictimCount() {
        return famineVictims.size();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAbilityInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        if (environment.itemTagger().is(event.getItem(), feastId)) {
            event.setCancelled(true);
            activateFeast(event.getPlayer());
        } else if (environment.itemTagger().is(event.getItem(), famineId)) {
            event.setCancelled(true);
            activateFamine(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onProtectedCropBreak(BlockBreakEvent event) {
        ProtectedCrop crop = validProtectedCrop(event.getBlock());
        if (crop == null) {
            return;
        }
        Player player = event.getPlayer();
        boolean teammate = environment.teams().teamOf(player.getUniqueId())
                .filter(crop.team()::equals)
                .isPresent();
        if (teammate && !isFarmer(player)) {
            event.setCancelled(true);
            player.sendActionBar(Component.text(
                    "This crop is growing for a Farmer. Let a Farmer harvest it.",
                    NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onImmatureCropBreak(BlockBreakEvent event) {
        if (!isFarmer(event.getPlayer())
                || !CROPS.contains(event.getBlock().getType())
                || FarmerRules.isMature(event.getBlock().getBlockData())) {
            return;
        }
        // Preserve the exact growth state: only fully mature crops may be harvested or replanted.
        event.setCancelled(true);
        event.setDropItems(false);
        event.setExpToDrop(0);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCropBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Material material = block.getType();
        Player player = event.getPlayer();

        if (TALL_GRASS.contains(material)) {
            if (isFarmer(player)) {
                FarmerDropTable.rollTallGrass(
                                environment.random(), settings.tallGrassDropChance())
                        .ifPresent(reward -> give(player, new ItemStack(reward)));
            }
            return;
        }
        if (!CROPS.contains(material)) {
            return;
        }

        ProtectedCrop crop = validProtectedCrop(block);
        if (crop != null) {
            boolean sameTeam = environment.teams().teamOf(player.getUniqueId())
                    .filter(crop.team()::equals)
                    .isPresent();
            if (!sameTeam) {
                removeProtectedCrop(BlockPosition.from(block.getLocation()), crop);
                return;
            }
        }
        if (!isFarmer(player)) {
            return;
        }

        boolean mature = FarmerRules.isMature(block.getBlockData());
        if (!mature) {
            return;
        }
        FarmerDropTable.rollHarvest(
                        environment.random(),
                        settings.usefulDropChance(),
                        settings.appleDropChance())
                .forEach(reward -> give(player, new ItemStack(reward)));
        scheduleReplant(block, material, player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFamineFoodChange(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || !famineVictims.containsKey(player.getUniqueId())
                || event.getFoodLevel() >= player.getFoodLevel()
                || event.getFoodLevel() > settings.famineMinimumFood()) {
            return;
        }
        event.setFoodLevel(FarmerRules.famineFoodLevel(
                event.getFoodLevel(), settings.famineMinimumFood()));
        UUID playerId = player.getUniqueId();
        environment.scheduler().runLater(0L, () -> clearFamine(playerId, true));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFoodConsumed(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        if (!event.getItem().getType().isEdible()
                || !isFarmer(player)
                || !environment.random().roll(settings.foodBonusChance())) {
            return;
        }
        UUID playerId = player.getUniqueId();
        environment.scheduler().runLater(1L, () -> applyFoodBonus(playerId));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        clearFamine(event.getEntity().getUniqueId(), true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        clearFamine(event.getPlayer().getUniqueId(), true);
    }

    private void applyFamine(Player victim) {
        UUID victimId = victim.getUniqueId();
        clearFamine(victimId, false);
        if (victim.getFoodLevel() <= settings.famineMinimumFood()) {
            victim.removePotionEffect(PotionEffectType.HUNGER);
            return;
        }
        victim.addPotionEffect(new PotionEffect(
                PotionEffectType.HUNGER,
                durationTicks(settings.famineDuration()),
                HUNGER_TWENTY_AMPLIFIER,
                true,
                true,
                true));
        ScheduledTask expiry = environment.scheduler().runLater(
                durationTicks(settings.famineDuration()),
                () -> clearFamine(victimId, true));
        famineVictims.put(victimId, new FamineSession(expiry));
    }

    private void clearFamine(UUID victimId, boolean removeEffect) {
        FamineSession removed = famineVictims.remove(victimId);
        if (removed != null) {
            removed.expiry().cancel();
        }
        if (!removeEffect) {
            return;
        }
        Player victim = environment.plugin().getServer().getPlayer(victimId);
        PotionEffect effect = victim == null
                ? null
                : victim.getPotionEffect(PotionEffectType.HUNGER);
        if (effect != null && effect.getAmplifier() == HUNGER_TWENTY_AMPLIFIER) {
            victim.removePotionEffect(PotionEffectType.HUNGER);
        }
    }

    private void applyFoodBonus(UUID playerId) {
        Player player = environment.plugin().getServer().getPlayer(playerId);
        if (player == null || player.isDead()) {
            return;
        }
        AttributeInstance maximumHealth = player.getAttribute(Attribute.MAX_HEALTH);
        double maximum = maximumHealth == null ? 20.0D : maximumHealth.getValue();
        player.setHealth(Math.min(maximum, player.getHealth() + settings.foodHealing()));
        player.setSaturation(FarmerRules.saturationAfterBonus(
                player.getSaturation(), player.getFoodLevel(), settings.foodSaturation()));
        player.spawnParticle(
                Particle.HEART,
                player.getLocation().add(0.0D, 1.0D, 0.0D),
                3,
                0.25D,
                0.3D,
                0.25D,
                0.0D);
    }

    private void scheduleReplant(Block block, Material material, Player farmer) {
        BlockPosition position = BlockPosition.from(block.getLocation());
        Optional<TeamId> team = environment.teams().teamOf(farmer.getUniqueId());
        ProtectedCrop protectedCrop = team.map(value -> protect(position, material, value))
                .orElse(null);
        long generation = roundGeneration;
        environment.scheduler().runLater(1L, () -> {
            if (generation != roundGeneration
                    || protectedCrop != null && protectedCrops.get(position) != protectedCrop) {
                return;
            }
            Material current = block.getType();
            if (!current.isAir() && current != material) {
                if (protectedCrop != null) {
                    removeProtectedCrop(position, protectedCrop);
                }
                return;
            }
            if (current.isAir()) {
                block.setType(material, false);
            }
            BlockData data = block.getBlockData();
            if (data instanceof Ageable ageable) {
                ageable.setAge(0);
                block.setBlockData(ageable, false);
            }
        });
    }

    private ProtectedCrop protect(BlockPosition position, Material material, TeamId team) {
        ProtectedCrop previous = protectedCrops.remove(position);
        if (previous != null) {
            previous.expiry().cancel();
        }
        ProtectedCrop[] holder = new ProtectedCrop[1];
        ScheduledTask expiry = environment.scheduler().runLater(
                durationTicks(settings.cropProtection()),
                () -> removeProtectedCrop(position, holder[0]));
        ProtectedCrop crop = new ProtectedCrop(material, team, expiry);
        holder[0] = crop;
        protectedCrops.put(position, crop);
        return crop;
    }

    private ProtectedCrop validProtectedCrop(Block block) {
        BlockPosition position = BlockPosition.from(block.getLocation());
        ProtectedCrop crop = protectedCrops.get(position);
        if (crop != null && block.getType() != crop.material()) {
            removeProtectedCrop(position, crop);
            return null;
        }
        return crop;
    }

    private void removeProtectedCrop(BlockPosition position, ProtectedCrop expected) {
        if (expected != null && protectedCrops.remove(position, expected)) {
            expected.expiry().cancel();
        }
    }

    private void give(Player player, ItemStack reward) {
        player.getInventory().addItem(reward).values().forEach(leftover ->
                player.getWorld().dropItemNaturally(player.getLocation(), leftover));
    }

    private boolean isFarmer(Player player) {
        return environment.activeClassGuard().isActive(player, OfficialClassIds.FARMER);
    }

    private static CooldownKey cooldown(UUID playerId, String ability) {
        return new CooldownKey(
                OfficialClassIds.FARMER,
                ability,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static int durationTicks(Duration duration) {
        return Math.toIntExact(Math.max(1L, (duration.toMillis() + 49L) / 50L));
    }

    private record ProtectedCrop(Material material, TeamId team, ScheduledTask expiry) {
        private ProtectedCrop {
            Objects.requireNonNull(material, "material");
            Objects.requireNonNull(team, "team");
            Objects.requireNonNull(expiry, "expiry");
        }
    }

    private record FamineSession(ScheduledTask expiry) {
        private FamineSession {
            Objects.requireNonNull(expiry, "expiry");
        }
    }
}
