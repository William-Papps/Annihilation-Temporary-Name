package me.jadehypixel.annihilation.classes.impl.lumberjack;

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
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.resource.LogRewardContributor;
import me.jadehypixel.annihilation.resource.LogRewardHandler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class LumberjackClass implements AnnihilationClass, LogRewardContributor {
    public static final ClassItemId AXE =
            ClassItemId.of(OfficialClassIds.LUMBERJACK, "axe");
    public static final ClassItemId BRUTE_FORCE =
            ClassItemId.of(OfficialClassIds.LUMBERJACK, "brute_force");

    private static final String BRUTE_FORCE_COOLDOWN_ID = "brute_force";

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.LUMBERJACK,
            "Lumberjack",
            "minecraft:stone_axe",
            "Harvest extra logs and tear through armor with axes.",
            List.of(
                    "Logs have an 80% chance to yield one extra matching log.",
                    "Deal 1 additional damage with any axe.",
                    "Brute Force tears enemy armor for 15 seconds every 45 seconds."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Lumberjack"),
                    ClassSource.of(
                            "Official 2013 Annihilation updates",
                            "https://shotbow.net/forum/threads/annihilation-updates.64243/"),
                    ClassSource.of(
                            "Official Nexus Update",
                            "https://shotbow.net/forum/threads/nexus-update.378994/"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/"),
                    ClassSource.of(
                            "Official Annihilation 5.0.0 base update",
                            "https://shotbow.net/forum/threads/annihilation-base-1-21-10-update-5-0-0.432382/"))
    );
    private final ClassLoadout loadout = createLoadout();
    private final Set<UUID> bruteForceActive = new HashSet<>();
    private final Map<UUID, ScheduledTask> bruteForceTasks = new HashMap<>();
    private ClassEnvironment environment;
    private LumberjackSettings settings;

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
        return List.of(new LumberjackListener());
    }

    @Override
    public LogRewardHandler createLogRewardHandler(ClassEnvironment environment) {
        initialize(environment);
        return (player, sourceLog, baseAmount) -> baseAmount
                + (this.environment.random().roll(settings.extraLogChance()) ? 1 : 0);
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        stopBruteForce(context.playerId(), false);
    }

    @Override
    public void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(bruteForceActive)) {
            stopBruteForce(playerId, false);
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.LUMBERJACK);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Lumberjack is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = LumberjackSettings.from(
                    checked.configs().forClass(OfficialClassIds.LUMBERJACK));
        }
    }

    private void activateBruteForce(Player player) {
        UUID playerId = player.getUniqueId();
        if (bruteForceActive.contains(playerId)) {
            player.sendActionBar(Component.text("Brute Force is already active", NamedTextColor.RED));
            return;
        }

        CooldownKey key = cooldownKey(playerId);
        if (!environment.cooldowns().tryStart(key, settings.bruteForceCooldown())) {
            environment.cooldownDisplay().show(
                    player, "Brute Force", environment.cooldowns().remaining(key));
            return;
        }

        bruteForceActive.add(playerId);
        ScheduledTask task = environment.scheduler().runLater(
                durationTicks(settings.bruteForceDuration()),
                () -> stopBruteForce(playerId, true));
        bruteForceTasks.put(playerId, task);
        player.getWorld().spawnParticle(
                Particle.CRIT,
                player.getLocation().add(0.0D, 1.0D, 0.0D),
                30,
                0.55D,
                0.8D,
                0.55D,
                0.12D);
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.8F, 1.4F);
        player.sendActionBar(Component.text("Brute Force activated!", NamedTextColor.RED));
    }

    private void stopBruteForce(UUID playerId, boolean naturalEnd) {
        if (!bruteForceActive.remove(playerId)) {
            return;
        }
        ScheduledTask task = bruteForceTasks.remove(playerId);
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
        if (!naturalEnd) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player != null && player.isOnline()) {
            player.sendActionBar(Component.text("Brute Force ended", NamedTextColor.GRAY));
        }
    }

    private void damageArmor(Player target, int amount) {
        if (amount <= 0) {
            return;
        }
        ItemStack[] armor = target.getInventory().getArmorContents();
        int damagedPieces = 0;
        for (int index = 0; index < armor.length; index++) {
            ItemStack piece = armor[index];
            if (piece == null || piece.getType().isAir() || piece.getType().getMaxDurability() <= 0) {
                continue;
            }
            if (!(piece.getItemMeta() instanceof Damageable damageable)) {
                continue;
            }
            int damage = Math.addExact(damageable.getDamage(), amount);
            if (damage >= piece.getType().getMaxDurability()) {
                armor[index] = null;
            } else {
                damageable.setDamage(damage);
                piece.setItemMeta(damageable);
            }
            damagedPieces++;
        }
        if (damagedPieces == 0) {
            return;
        }
        target.getInventory().setArmorContents(armor);
        target.playSound(target.getLocation(), Sound.ITEM_SHIELD_BREAK, 0.7F, 1.5F);
    }

    private static CooldownKey cooldownKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.LUMBERJACK,
                BRUTE_FORCE_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static long durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        return Math.max(1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.LUMBERJACK);
        ClassItemDefinition axe = new ClassItemDefinition(
                AXE,
                "minecraft:stone_axe",
                1,
                "Lumberjack's Axe",
                List.of(),
                Map.of("minecraft:efficiency", 1),
                false,
                Optional.empty(),
                ClassItemPolicy.passiveSoulbound());
        ClassItemDefinition bruteForce = ClassItemDefinition.simple(
                BRUTE_FORCE,
                "minecraft:bricks",
                1,
                "Brute Force",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.LUMBERJACK,
                List.of(
                        new LoadoutEntry(axe, new InventoryPosition(2)),
                        new LoadoutEntry(bruteForce, new InventoryPosition(4)))));
    }

    private final class LumberjackListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || (event.getAction() != Action.RIGHT_CLICK_AIR
                    && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.LUMBERJACK)
                    || !environment.itemTagger().is(event.getItem(), BRUTE_FORCE)) {
                return;
            }
            event.setUseItemInHand(Event.Result.DENY);
            activateBruteForce(event.getPlayer());
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onAxeDamage(EntityDamageByEntityEvent event) {
            if (!(event.getDamager() instanceof Player attacker)
                    || !environment.activeClassGuard().isActive(
                    attacker, OfficialClassIds.LUMBERJACK)
                    || !LumberjackAxeRules.isAxe(
                    attacker.getInventory().getItemInMainHand().getType())) {
                return;
            }
            event.setDamage(event.getDamage() + settings.axeBonusDamage());
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onBruteForceHit(EntityDamageByEntityEvent event) {
            if (!(event.getDamager() instanceof Player attacker)
                    || !(event.getEntity() instanceof Player target)
                    || !bruteForceActive.contains(attacker.getUniqueId())
                    || !environment.activeClassGuard().isActive(
                    attacker, OfficialClassIds.LUMBERJACK)
                    || !environment.teams().areEnemies(
                    attacker.getUniqueId(), target.getUniqueId())
                    || event.getFinalDamage() <= 0.0D) {
                return;
            }
            Material axe = attacker.getInventory().getItemInMainHand().getType();
            int amount = LumberjackAxeRules.armorDamage(axe, settings);
            damageArmor(target, amount);
        }
    }
}
