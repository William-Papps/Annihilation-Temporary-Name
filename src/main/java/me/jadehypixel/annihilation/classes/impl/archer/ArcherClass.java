package me.jadehypixel.annihilation.classes.impl.archer;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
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
import me.jadehypixel.annihilation.classes.item.PotionItemData;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.classes.unlock.RankUnlock;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.potion.PotionType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class ArcherClass implements AnnihilationClass {
    public static final ClassItemId INFINITY_ARROW =
            ClassItemId.of(OfficialClassIds.ARCHER, "infinity_arrow");

    private static final String RAIN_ABILITY_ID = "rain_of_arrows";
    private static final String POISON_ABILITY_ID = "poison_shot";

    private final ArcherRainTargetResolver rainTargetResolver;
    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.ARCHER,
            "Archer",
            "minecraft:bow",
            "Master ranged combat with endless arrows and selectable special shots.",
            List.of(
                    "Deal +1 base damage with any Bow and never run out of arrows.",
                    "Cycle between Rain of Arrows and Poison Shot by left-clicking a Bow.",
                    "Craft three arrows from Flint and a Stick without a Feather."),
            new RankUnlock(500),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Archer"),
                    ClassSource.of(
                            "Official Chunky Arsenic 4.1.0 changelog",
                            "https://shotbow.net/forum/portal/?page=11"))
    );
    private final ClassLoadout loadout = createLoadout();
    private final Map<UUID, ArcherShotMode> modes = new HashMap<>();
    private final Map<UUID, ScheduledTask> indicatorTasks = new HashMap<>();
    private final Map<UUID, UUID> archerProjectiles = new HashMap<>();
    private final Map<UUID, UUID> rainProjectiles = new HashMap<>();
    private final Map<UUID, UUID> poisonProjectiles = new HashMap<>();
    private final Map<UUID, UUID> poisonClouds = new HashMap<>();
    private ClassEnvironment environment;
    private ArcherSettings settings;

    public ArcherClass() {
        this(ArcherClass::rayTraceRainTarget);
    }

    ArcherClass(ArcherRainTargetResolver rainTargetResolver) {
        this.rainTargetResolver = java.util.Objects.requireNonNull(
                rainTargetResolver, "rainTargetResolver");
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
        registerFeatherlessArrowRecipe();
        return List.of(new ArcherListener());
    }

    @Override
    public void onUnequip(ClassPlayerContext player, UnequipReason reason) {
        clearMode(player.playerId());
    }

    @Override
    public void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(indicatorTasks.keySet())) {
            stopIndicator(playerId);
        }
        modes.clear();
        removeTrackedEntities(rainProjectiles);
        removeTrackedEntities(poisonClouds);
        archerProjectiles.clear();
        poisonProjectiles.clear();
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.ARCHER);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        if (environment != null) {
            if (environment != supplied) {
                throw new IllegalStateException("Archer is already attached to another class environment");
            }
            return;
        }
        environment = supplied;
        settings = ArcherSettings.from(environment.configs().forClass(OfficialClassIds.ARCHER));
    }

    private void registerFeatherlessArrowRecipe() {
        NamespacedKey key = new NamespacedKey(environment.plugin(), "archer_featherless_arrows");
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, new ItemStack(Material.ARROW, 3));
        recipe.shape("F", "S");
        recipe.setIngredient('F', Material.FLINT);
        recipe.setIngredient('S', Material.STICK);
        Bukkit.addRecipe(recipe);
    }

    private void cycleMode(Player player) {
        UUID playerId = player.getUniqueId();
        ArcherShotMode next = modes.getOrDefault(playerId, ArcherShotMode.NONE).next();
        if (next == ArcherShotMode.NONE) {
            clearMode(playerId);
            player.sendActionBar(Component.text("Standard Shot selected", NamedTextColor.GRAY));
            return;
        }

        modes.put(playerId, next);
        if (next == ArcherShotMode.RAIN_OF_ARROWS) {
            startIndicator(player);
            player.sendActionBar(Component.text("Rain of Arrows selected", NamedTextColor.AQUA));
        } else {
            stopIndicator(playerId);
            player.sendActionBar(Component.text("Poison Shot selected", NamedTextColor.GREEN));
        }
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7F, 1.4F);
    }

    private void clearMode(UUID playerId) {
        modes.remove(playerId);
        stopIndicator(playerId);
    }

    private void startIndicator(Player player) {
        UUID playerId = player.getUniqueId();
        stopIndicator(playerId);
        ScheduledTask task = environment.scheduler().runRepeating(
                0L,
                settings.indicatorPeriodTicks(),
                () -> showRainIndicator(playerId));
        indicatorTasks.put(playerId, task);
    }

    private void stopIndicator(UUID playerId) {
        ScheduledTask task = indicatorTasks.remove(playerId);
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private void showRainIndicator(UUID playerId) {
        Player player = Bukkit.getPlayer(playerId);
        if (player == null
                || !player.isOnline()
                || modes.get(playerId) != ArcherShotMode.RAIN_OF_ARROWS
                || !environment.activeClassGuard().isActive(player, OfficialClassIds.ARCHER)) {
            stopIndicator(playerId);
            return;
        }
        if (player.getInventory().getItemInMainHand().getType() != Material.BOW) {
            return;
        }
        Location target = rainTarget(player);
        if (target != null) {
            drawCircle(target, settings.rainRadius(), 28, Color.fromRGB(60, 180, 255));
        }
    }

    private Location rainTarget(Player player) {
        return rainTargetResolver.resolve(player, settings.rainTargetRange());
    }

    private static Location rayTraceRainTarget(Player player, double maximumRange) {
        RayTraceResult result = player.rayTraceBlocks(
                maximumRange, FluidCollisionMode.NEVER);
        if (result == null || result.getHitBlock() == null) {
            return null;
        }
        return result.getHitBlock().getLocation().add(0.5D, 1.04D, 0.5D);
    }

    private void drawCircle(Location center, double radius, int points, Color color) {
        Particle.DustOptions dust = new Particle.DustOptions(color, 1.0F);
        for (int point = 0; point < points; point++) {
            double angle = 2.0D * Math.PI * point / points;
            Location location = center.clone().add(
                    Math.cos(angle) * radius,
                    0.0D,
                    Math.sin(angle) * radius);
            center.getWorld().spawnParticle(Particle.DUST, location, 1, 0.0D, 0.0D, 0.0D, 0.0D, dust);
        }
    }

    private void shootRain(Player shooter, Location target) {
        List<Location> landingPoints = new ArrayList<>();
        for (Player nearby : target.getWorld().getNearbyPlayers(target, settings.rainRadius())) {
            if (environment.teams().areEnemies(shooter.getUniqueId(), nearby.getUniqueId())) {
                landingPoints.add(nearby.getLocation().add(0.0D, 0.2D, 0.0D));
            }
        }
        int ringArrows = Math.max(0, settings.rainArrowCount() - landingPoints.size());
        for (int arrow = 0; arrow < ringArrows; arrow++) {
            double angle = 2.0D * Math.PI * arrow / ringArrows;
            landingPoints.add(target.clone().add(
                    Math.cos(angle) * settings.rainRadius(),
                    0.0D,
                    Math.sin(angle) * settings.rainRadius()));
        }

        drawCircle(target, settings.rainRadius(), 28, Color.WHITE);
        for (Location landing : landingPoints) {
            Location spawn = landing.clone().add(0.0D, settings.rainSpawnHeight(), 0.0D);
            Vector direction = landing.clone().add(0.0D, 0.8D, 0.0D).toVector()
                    .subtract(spawn.toVector())
                    .normalize();
            Arrow arrow = spawn.getWorld().spawn(spawn, Arrow.class, spawned -> {
                spawned.setVelocity(direction.multiply(1.8D));
                spawned.setDamage(2.0D);
                spawned.setShooter(shooter);
                spawned.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            });
            rainProjectiles.put(arrow.getUniqueId(), shooter.getUniqueId());
            archerProjectiles.put(arrow.getUniqueId(), shooter.getUniqueId());
            scheduleProjectileCleanup(arrow, 120L);
        }
        shooter.getWorld().playSound(target, Sound.ENTITY_ARROW_SHOOT, 1.0F, 0.7F);
    }

    private void createPoisonCloud(UUID shooterId, Location location) {
        Player shooter = Bukkit.getPlayer(shooterId);
        World world = location.getWorld();
        AreaEffectCloud cloud = world.spawn(location, AreaEffectCloud.class, spawned -> {
            spawned.setOwnerUniqueId(shooterId);
            if (shooter != null) {
                spawned.setSource(shooter);
            }
            spawned.setBasePotionType(PotionType.WATER);
            spawned.addCustomEffect(new PotionEffect(
                    PotionEffectType.POISON,
                    durationTicks(settings.poisonEffectDuration()),
                    0,
                    false,
                    true,
                    true), true);
            spawned.setRadius((float) settings.poisonCloudRadius());
            spawned.setWaitTime(settings.poisonCloudWaitTicks());
            spawned.setDuration(durationTicks(settings.poisonCloudDuration()));
            spawned.setReapplicationDelay(20);
            spawned.setRadiusOnUse(-0.5F);
            spawned.setRadiusPerTick((float) (-settings.poisonCloudRadius()
                    / durationTicks(settings.poisonCloudDuration())));
        });
        poisonClouds.put(cloud.getUniqueId(), shooterId);
        world.playSound(location, Sound.ENTITY_SPLASH_POTION_BREAK, 1.0F, 1.0F);
        environment.scheduler().runLater(
                durationTicks(settings.poisonCloudDuration()) + 20L,
                () -> poisonClouds.remove(cloud.getUniqueId()));
    }

    private void scheduleProjectileCleanup(Entity projectile, long delayTicks) {
        UUID projectileId = projectile.getUniqueId();
        environment.scheduler().runLater(delayTicks, () -> {
            archerProjectiles.remove(projectileId);
            rainProjectiles.remove(projectileId);
            poisonProjectiles.remove(projectileId);
            if (projectile.isValid()) {
                projectile.remove();
            }
        });
    }

    private CooldownKey cooldownKey(Player player, String abilityId) {
        return new CooldownKey(
                OfficialClassIds.ARCHER,
                abilityId,
                CooldownScope.PLAYER,
                player.getUniqueId().toString());
    }

    private void removeTrackedEntities(Map<UUID, UUID> tracked) {
        for (UUID entityId : new ArrayList<>(tracked.keySet())) {
            Entity entity = Bukkit.getEntity(entityId);
            if (entity != null) {
                entity.remove();
            }
        }
        tracked.clear();
    }

    private static int durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        long ticks = Math.max(1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L);
        return Math.toIntExact(ticks);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.ARCHER);
        ClassItemDefinition bow = new ClassItemDefinition(
                ClassItemId.of(OfficialClassIds.ARCHER, "bow"),
                "minecraft:bow",
                1,
                "Bow",
                List.of(),
                Map.of("minecraft:punch", 1),
                false,
                Optional.empty(),
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition infinityArrow = ClassItemDefinition.simple(
                INFINITY_ARROW,
                "minecraft:arrow",
                1,
                "Arrow of Infinity",
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition healingPotion = new ClassItemDefinition(
                ClassItemId.of(OfficialClassIds.ARCHER, "healing_potion"),
                "minecraft:potion",
                1,
                "Potion of Healing",
                List.of(),
                Map.of(),
                false,
                Optional.of(new PotionItemData("minecraft:healing")),
                ClassItemPolicy.utilitySoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(OfficialClassIds.ARCHER, List.of(
                new LoadoutEntry(bow, new InventoryPosition(4)),
                new LoadoutEntry(infinityArrow, new InventoryPosition(5)),
                new LoadoutEntry(healingPotion, new InventoryPosition(6)))));
    }

    private final class ArcherListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.getHand() != EquipmentSlot.HAND
                    || (event.getAction() != Action.LEFT_CLICK_AIR
                    && event.getAction() != Action.LEFT_CLICK_BLOCK)
                    || event.getItem() == null
                    || event.getItem().getType() != Material.BOW
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.ARCHER)) {
                return;
            }
            cycleMode(event.getPlayer());
        }

        @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
        public void onShootBow(EntityShootBowEvent event) {
            if (!(event.getEntity() instanceof Player player)
                    || event.getBow() == null
                    || event.getBow().getType() != Material.BOW
                    || !environment.activeClassGuard().isActive(player, OfficialClassIds.ARCHER)) {
                return;
            }

            if (event.getProjectile() instanceof AbstractArrow arrow) {
                archerProjectiles.put(arrow.getUniqueId(), player.getUniqueId());
                scheduleProjectileCleanup(arrow, 1_200L);
            }
            if (environment.itemTagger().is(
                    event.getConsumable(), INFINITY_ARROW)) {
                environment.scheduler().runLater(
                        1L,
                        () -> normalizeInfinityArrow(
                                player.getUniqueId()));
            }

            ArcherShotMode mode = modes.getOrDefault(player.getUniqueId(), ArcherShotMode.NONE);
            if (mode == ArcherShotMode.NONE) {
                return;
            }

            String abilityId = mode == ArcherShotMode.RAIN_OF_ARROWS
                    ? RAIN_ABILITY_ID : POISON_ABILITY_ID;
            String abilityName = mode == ArcherShotMode.RAIN_OF_ARROWS
                    ? "Rain of Arrows" : "Poison Shot";
            Duration cooldown = mode == ArcherShotMode.RAIN_OF_ARROWS
                    ? settings.rainCooldown() : settings.poisonCooldown();
            CooldownKey key = cooldownKey(player, abilityId);
            if (!environment.cooldowns().isReady(key)) {
                environment.cooldownDisplay().show(
                        player, abilityName, environment.cooldowns().remaining(key));
                return;
            }

            Location rainTarget = mode == ArcherShotMode.RAIN_OF_ARROWS ? rainTarget(player) : null;
            if (mode == ArcherShotMode.RAIN_OF_ARROWS && rainTarget == null) {
                player.sendActionBar(Component.text("Aim at a block for Rain of Arrows", NamedTextColor.RED));
                return;
            }

            environment.cooldowns().start(key, cooldown);
            clearMode(player.getUniqueId());
            if (mode == ArcherShotMode.RAIN_OF_ARROWS) {
                environment.scheduler().runLater(1L, () -> shootRain(player, rainTarget));
            } else {
                poisonProjectiles.put(event.getProjectile().getUniqueId(), player.getUniqueId());
            }
        }

        @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
        public void onLaunchProjectile(PlayerLaunchProjectileEvent event) {
            if (!(event.getProjectile() instanceof AbstractArrow arrow)
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.ARCHER)
                    || !environment.itemTagger().is(
                    event.getItemStack(), INFINITY_ARROW)) {
                return;
            }
            event.setShouldConsume(false);
            arrow.getPersistentDataContainer().set(
                    new NamespacedKey(environment.plugin(),
                            "archer_infinity_arrow"),
                    PersistentDataType.BYTE,
                    (byte) 1);
            arrow.getPersistentDataContainer().set(
                    new NamespacedKey(environment.plugin(),
                            "archer_infinity_owner"),
                    PersistentDataType.STRING,
                    event.getPlayer().getUniqueId().toString());
            arrow.getPersistentDataContainer().set(
                    new NamespacedKey(environment.plugin(),
                            "archer_infinity_throw"),
                    PersistentDataType.STRING,
                    UUID.randomUUID().toString());
            UUID ownerId = event.getPlayer().getUniqueId();
            environment.scheduler().runLater(
                    1L, () -> normalizeInfinityArrow(ownerId));
        }

        @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
        public void onProjectileDamage(EntityDamageByEntityEvent event) {
            if (!(event.getDamager() instanceof AbstractArrow arrow)) {
                return;
            }
            UUID projectileId = arrow.getUniqueId();
            UUID ownerId = archerProjectiles.get(projectileId);
            if (ownerId != null) {
                event.setDamage(event.getDamage() + 1.0D);
            }
            UUID rainOwner = rainProjectiles.get(projectileId);
            if (rainOwner != null
                    && event.getEntity() instanceof Player target
                    && !environment.teams().areEnemies(rainOwner, target.getUniqueId())) {
                event.setCancelled(true);
            }
        }

        @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
        public void onProjectileHit(ProjectileHitEvent event) {
            UUID ownerId = poisonProjectiles.remove(event.getEntity().getUniqueId());
            if (ownerId != null) {
                createPoisonCloud(ownerId, event.getEntity().getLocation());
            }
        }

        @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
        public void onCloudApply(AreaEffectCloudApplyEvent event) {
            UUID ownerId = poisonClouds.get(event.getEntity().getUniqueId());
            if (ownerId == null) {
                return;
            }
            event.getAffectedEntities().removeIf(entity -> !(entity instanceof Player player)
                    || !environment.teams().areEnemies(ownerId, player.getUniqueId()));
        }

        @EventHandler(priority = EventPriority.NORMAL)
        public void onPrepareCraft(PrepareItemCraftEvent event) {
            if (!(event.getRecipe() instanceof ShapedRecipe recipe)
                    || !recipe.getKey().equals(new NamespacedKey(
                    environment.plugin(), "archer_featherless_arrows"))) {
                return;
            }
            if (!(event.getView().getPlayer() instanceof Player player)
                    || !environment.activeClassGuard().isActive(player, OfficialClassIds.ARCHER)) {
                event.getInventory().setResult(null);
            }
        }
    }

    private void normalizeInfinityArrow(UUID playerId) {
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline()
                || !environment.activeClassGuard().isActive(
                player, OfficialClassIds.ARCHER)) {
            return;
        }
        int retainedSlot = -1;
        ItemStack[] storage =
                player.getInventory().getStorageContents();
        for (int slot = 0; slot < storage.length; slot++) {
            ItemStack item = storage[slot];
            if (!environment.itemTagger().is(
                    item, INFINITY_ARROW)) {
                continue;
            }
            if (retainedSlot < 0) {
                retainedSlot = slot;
                item.setAmount(1);
            } else {
                player.getInventory().setItem(slot, null);
            }
        }
        if (retainedSlot >= 0) {
            return;
        }
        ClassItemDefinition definition = loadout.find(INFINITY_ARROW)
                .orElseThrow().item();
        player.getInventory().addItem(
                environment.itemFactory().create(definition));
    }
}
