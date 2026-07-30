package me.jadehypixel.annihilation.classes.impl.thor;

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
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.Location;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.Comparator;

public final class ThorClass implements AnnihilationClass {
    public static final ClassItemId HAMMER =
            ClassItemId.of(OfficialClassIds.THOR, "hammer");

    private static final String HAMMER_COOLDOWN_ID = "hammer";

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.THOR,
            "Thor",
            "minecraft:golden_axe",
            "Call the heavens down with an enchanted knockback Hammer.",
            List.of(
                    "Right-click the Hammer to strike nearby enemies for 5 magic damage.",
                    "Protection reduces Hammer magic damage; ordinary armor does not.",
                    "Gain Resistance I for 20 seconds after using the Hammer."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Thor"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official 2020 balance update",
                            "https://shotbow.net/forum/threads/annihilation-balancing-bug-fixes-update.399553/")));
    private final ClassLoadout loadout = createLoadout();
    private final LightningEffect lightningEffect;
    private ClassEnvironment environment;
    private ThorSettings settings;

    public ThorClass() {
        this(location -> location.getWorld().strikeLightningEffect(location));
    }

    ThorClass(LightningEffect lightningEffect) {
        this.lightningEffect = Objects.requireNonNull(lightningEffect, "lightningEffect");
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
        return List.of(new ThorListener());
    }

    @Override
    public void onRoundEnd() {
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.THOR);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Thor is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = ThorSettings.from(checked.configs().forClass(OfficialClassIds.THOR));
        }
    }

    private void activateHammer(org.bukkit.entity.Player thor) {
        CooldownKey cooldown = cooldownKey(thor.getUniqueId());
        if (!environment.cooldowns().tryStart(cooldown, settings.cooldown())) {
            environment.cooldownDisplay().show(
                    thor, "Hammer", environment.cooldowns().remaining(cooldown));
            return;
        }

        applyResistance(thor, settings.resistanceDuration());
        org.bukkit.entity.Player target = thor.getWorld().getNearbyPlayers(
                        thor.getLocation(), settings.radius()).stream()
                .filter(candidate -> validTarget(thor, candidate))
                .max(Comparator
                        .comparingInt(ThorClass::gearStrength)
                        .thenComparingDouble(candidate ->
                                -thor.getLocation().distanceSquared(candidate.getLocation()))
                        .thenComparing(candidate -> candidate.getUniqueId().toString(),
                                Comparator.reverseOrder()))
                .orElse(null);
        int struck = 0;
        if (target != null) {
            lightningEffect.strike(target.getLocation());
            environment.combat().damage(thor, target, new ClassDamage(
                    settings.magicDamage(), DamageKind.MAGIC, false, false, true));
            struck = 1;
        }
        thor.sendActionBar(Component.text(
                "Hammer struck " + struck + (struck == 1 ? " enemy" : " enemies"),
                NamedTextColor.YELLOW));
    }

    private boolean validTarget(
            org.bukkit.entity.Player thor,
            org.bukkit.entity.Player target
    ) {
        return !target.equals(thor)
                && target.isOnline()
                && target.isValid()
                && !target.isDead()
                && target.getGameMode() != GameMode.SPECTATOR
                && environment.teams().areEnemies(
                thor.getUniqueId(), target.getUniqueId())
                && !environment.freshSpawns().isFresh(
                target.getUniqueId(), Duration.ofSeconds(4))
                && thor.hasLineOfSight(target);
    }

    static int gearStrength(org.bukkit.entity.Player player) {
        int score = 0;
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            if (armor == null || armor.getType().isAir()) {
                continue;
            }
            score += materialTier(armor.getType()) * 100;
            score += armor.getEnchantmentLevel(Enchantment.PROTECTION) * 12;
            score += armor.getEnchantmentLevel(Enchantment.PROJECTILE_PROTECTION) * 4;
            score += armor.getEnchantmentLevel(Enchantment.BLAST_PROTECTION) * 4;
            score += armor.getEnchantmentLevel(Enchantment.FIRE_PROTECTION) * 4;
        }
        ItemStack weapon = player.getInventory().getItemInMainHand();
        if (!weapon.getType().isAir()) {
            score += materialTier(weapon.getType()) * 45;
            score += weapon.getEnchantmentLevel(Enchantment.SHARPNESS) * 10;
            score += weapon.getEnchantmentLevel(Enchantment.POWER) * 8;
        }
        return score;
    }

    private static int materialTier(Material material) {
        String name = material.name();
        if (name.startsWith("NETHERITE_")) {
            return 6;
        }
        if (name.startsWith("DIAMOND_")) {
            return 5;
        }
        if (name.startsWith("IRON_")) {
            return 4;
        }
        if (name.startsWith("CHAINMAIL_")) {
            return 3;
        }
        if (name.startsWith("GOLDEN_") || name.startsWith("STONE_")) {
            return 2;
        }
        if (name.startsWith("LEATHER_") || name.startsWith("WOODEN_")) {
            return 1;
        }
        return material == Material.BOW || material == Material.CROSSBOW ? 2 : 0;
    }

    private static void applyResistance(org.bukkit.entity.Player player, Duration duration) {
        if (duration.isZero()) {
            return;
        }
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.RESISTANCE,
                durationTicks(duration),
                0,
                false,
                true,
                true));
    }

    private static CooldownKey cooldownKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.THOR,
                HAMMER_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static int durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        return Math.toIntExact(Math.max(1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L));
    }

    private static ClassLoadout createLoadout() {
        ClassItemDefinition hammer = new ClassItemDefinition(
                HAMMER,
                "minecraft:golden_axe",
                1,
                "Hammer",
                List.of("Right-click to call lightning on nearby enemies."),
                Map.of(
                        "minecraft:unbreaking", 10,
                        "minecraft:knockback", 1),
                false,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(
                CommonLoadoutFactory.create(OfficialClassIds.THOR),
                new ClassLoadout(
                        OfficialClassIds.THOR,
                        List.of(new LoadoutEntry(hammer, new InventoryPosition(3)))));
    }

    @FunctionalInterface
    interface LightningEffect {
        void strike(Location location);
    }

    private final class ThorListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || (event.getAction() != Action.RIGHT_CLICK_AIR
                    && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.THOR)
                    || !environment.itemTagger().is(event.getItem(), HAMMER)) {
                return;
            }
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            activateHammer(event.getPlayer());
        }
    }
}
