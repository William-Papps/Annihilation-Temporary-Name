package me.jadehypixel.annihilation.classes.impl.miner;

import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.ClassSource;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import me.jadehypixel.annihilation.classes.cooldown.CooldownDefinition;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.cooldown.CooldownStart;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemPolicy;
import me.jadehypixel.annihilation.classes.item.ClassLoadout;
import me.jadehypixel.annihilation.classes.item.CommonLoadoutFactory;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.LoadoutEntry;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.classes.unlock.RankUnlock;
import me.jadehypixel.annihilation.resource.OreRewardContributor;
import me.jadehypixel.annihilation.resource.OreRewardDelivery;
import me.jadehypixel.annihilation.resource.OreRewardHandler;
import me.jadehypixel.annihilation.resource.OreRewardPlan;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Optional;

public final class MinerClass implements AnnihilationClass, OreRewardContributor {
    public static final ClassItemId GOLD_RUSH =
            ClassItemId.of(OfficialClassIds.MINER, "gold_rush");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.MINER,
            "Miner",
            "minecraft:gold_nugget",
            "Gather extra ore and trigger Gold Rush.",
            List.of(
                    "Eligible ores have a 67% chance to yield twice.",
                    "Gold Rush guarantees double ore and can yield triple ore and Coal.",
                    "Earn a Blast Furnace on the first ore and every 16 resources received."),
            new RankUnlock(250),
            List.of(ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Miner"))
    );
    private final ClassLoadout loadout = createLoadout();
    private final Map<UUID, MinerProgress> progress = new HashMap<>();
    private final Set<UUID> goldRushActive = new HashSet<>();
    private final Map<UUID, ScheduledTask> goldRushTasks = new HashMap<>();
    private ClassEnvironment environment;
    private MinerSettings settings;
    private MinerOreRules rules;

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
        return Map.of("miner_pickaxe", "pickaxe", "miners_luck", GOLD_RUSH.itemId());
    }

    @Override
    public Collection<? extends Listener> listeners(ClassEnvironment environment) {
        initialize(environment);
        return List.of(new GoldRushListener());
    }

    @Override
    public OreRewardHandler createOreRewardHandler(ClassEnvironment environment) {
        initialize(environment);
        return new MinerOreRewardHandler();
    }

    @Override
    public void onUnequip(ClassPlayerContext player, UnequipReason reason) {
        stopGoldRush(player.playerId());
    }

    @Override
    public void onRoundEnd() {
        goldRushTasks.values().forEach(ScheduledTask::cancel);
        goldRushTasks.clear();
        goldRushActive.clear();
        progress.clear();
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.MINER);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Miner is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            ClassConfig config = checked.configs().forClass(OfficialClassIds.MINER);
            settings = MinerSettings.from(config);
            rules = new MinerOreRules(settings, checked.random());
        }
    }

    private void startGoldRush(Player player) {
        UUID playerId = player.getUniqueId();
        CooldownDefinition cooldown = new CooldownDefinition(
                OfficialClassIds.MINER,
                "gold_rush",
                settings.goldRushCooldown(),
                CooldownStart.ON_ACTIVATION);
        CooldownKey key = cooldown.key(CooldownScope.PLAYER, playerId.toString());
        if (!environment.cooldowns().tryStart(key, cooldown.duration())) {
            environment.cooldownDisplay().show(
                    player, "Gold Rush", environment.cooldowns().remaining(key));
            return;
        }

        stopGoldRush(playerId);
        if (!settings.goldRushDuration().isZero()) {
            goldRushActive.add(playerId);
            ScheduledTask task = environment.scheduler().runLater(
                    durationTicks(settings.goldRushDuration()),
                    () -> {
                        goldRushActive.remove(playerId);
                        goldRushTasks.remove(playerId);
                    });
            goldRushTasks.put(playerId, task);
        }
        player.sendActionBar(Component.text("Gold Rush activated!", NamedTextColor.GOLD));
    }

    private void stopGoldRush(UUID playerId) {
        goldRushActive.remove(playerId);
        ScheduledTask task = goldRushTasks.remove(playerId);
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private static long durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        return Math.max(1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.MINER);
        ClassItemDefinition pickaxe = new ClassItemDefinition(
                ClassItemId.of(OfficialClassIds.MINER, "pickaxe"),
                "minecraft:stone_pickaxe",
                1,
                "Miner's Passion",
                List.of(),
                Map.of("minecraft:efficiency", 1, "minecraft:unbreaking", 1),
                false,
                Optional.empty(),
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition goldRush = ClassItemDefinition.simple(
                GOLD_RUSH,
                "minecraft:gold_nugget",
                1,
                "Gold Rush",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(OfficialClassIds.MINER, List.of(
                new LoadoutEntry(pickaxe, new InventoryPosition(1)),
                new LoadoutEntry(goldRush, new InventoryPosition(4)))));
    }

    private final class GoldRushListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || (event.getAction() != Action.RIGHT_CLICK_AIR
                    && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.MINER)
                    || !environment.itemTagger().is(event.getItem(), GOLD_RUSH)) {
                return;
            }
            event.setCancelled(true);
            startGoldRush(event.getPlayer());
        }
    }

    private final class MinerOreRewardHandler implements OreRewardHandler {
        @Override
        public OreRewardPlan prepare(Player player, Material sourceOre, OreRewardPlan baseReward) {
            if (!MinerOreRules.isYieldEligible(sourceOre)) {
                return baseReward;
            }
            MinerYield yield = rules.roll(goldRushActive.contains(player.getUniqueId()));
            Material primary = baseReward.rewards().keySet().iterator().next();
            OreRewardPlan changed = baseReward.withAmount(primary, yield.primaryAmount());
            return yield.bonusCoal() == 0 ? changed : changed.plus(Material.COAL, yield.bonusCoal());
        }

        @Override
        public void afterDelivery(Player player, Material sourceOre, OreRewardDelivery delivery) {
            if (!MinerOreRules.isTrackedOre(sourceOre)) {
                return;
            }
            int furnaces = progress.computeIfAbsent(
                            player.getUniqueId(), ignored -> new MinerProgress())
                    .recordOre(delivery.total(), settings.blastFurnaceInterval());
            if (furnaces == 0) {
                return;
            }
            ItemStack reward = new ItemStack(Material.BLAST_FURNACE, furnaces);
            player.getInventory().addItem(reward);
            player.sendActionBar(Component.text(
                    "+" + furnaces + " Blast Furnace" + (furnaces == 1 ? "" : "s"),
                    NamedTextColor.GOLD));
        }
    }
}
