package me.jadehypixel.annihilation.classes.impl.healer;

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
import me.jadehypixel.annihilation.classes.lifecycle.ResourceLifetime;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.classes.unlock.RankUnlock;
import me.jadehypixel.annihilation.targeting.PlayerTargetResolver;
import me.jadehypixel.annihilation.visibility.HealthDisplaySession;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class HealerClass implements AnnihilationClass {
    public static final ClassItemId BLOOD_BAG =
            ClassItemId.of(OfficialClassIds.HEALER, "blood_bag");
    static final String HEALTH_OBJECTIVE = "anni_healer_hp";
    private static final String BLOOD_BAG_ABILITY_ID = "blood_bag";

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.HEALER,
            "Healer",
            "minecraft:popped_chorus_fruit",
            "See allied health and support your team with the Blood Bag.",
            List.of(
                    "See nearby allies' health while Healer is active.",
                    "Right-click to give Regeneration III to three low-health allies.",
                    "Left-click a targeted ally to heal 15 health and cleanse both players."),
            new RankUnlock(10_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Healer"),
                    ClassSource.of(
                            "Official 2017 Class Update",
                            "https://shotbow.net/forum/threads/class-update.373123/"),
                    ClassSource.of(
                            "Official Gentle Iridium 2.12.0 changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-gentle-iridium-2-12-0.410923/"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/"),
                    ClassSource.of(
                            "Community live-behavior reference (item and display details)",
                            "https://w.atwiki.jp/anni-ja/pages/64.html"))
    );
    private final ClassLoadout loadout = createLoadout();
    private final PlayerTargetResolver targetResolver;
    private ClassEnvironment environment;
    private HealerSettings settings;

    public HealerClass() {
        this(PlayerTargetResolver.lineOfSight());
    }

    HealerClass(PlayerTargetResolver targetResolver) {
        this.targetResolver = Objects.requireNonNull(targetResolver, "targetResolver");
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
        return List.of(new BloodBagListener());
    }

    @Override
    public void onEquip(ClassPlayerContext player) {
        if (environment == null) {
            throw new IllegalStateException("Healer listeners must be registered before equip");
        }
        UUID playerId = player.playerId();
        Player healer = Bukkit.getPlayer(playerId);
        if (healer == null) {
            return;
        }
        HealthDisplaySession healthDisplay = new HealthDisplaySession(
                healer,
                HEALTH_OBJECTIVE,
                Component.text("\u2665", NamedTextColor.RED));
        ScheduledTask displayTask = environment.scheduler().runRepeating(
                1L,
                settings.healthDisplayRefreshTicks(),
                () -> refreshHealthDisplay(playerId, healthDisplay));
        player.runtime().track(ResourceLifetime.ACTIVE_CLASS, () -> {
            displayTask.cancel();
            healthDisplay.close();
        });
    }

    @Override
    public void onRoundEnd() {
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.HEALER);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        if (environment != null) {
            if (environment != supplied) {
                throw new IllegalStateException("Healer is already attached to another class environment");
            }
            return;
        }
        environment = supplied;
        settings = HealerSettings.from(environment.configs().forClass(OfficialClassIds.HEALER));
    }

    private void useAreaHeal(Player healer) {
        CooldownKey key = cooldownKey(healer.getUniqueId());
        if (!environment.cooldowns().tryStart(key, settings.areaCooldown())) {
            environment.cooldownDisplay().show(
                    healer, "Blood Bag", environment.cooldowns().remaining(key));
            return;
        }

        List<Player> targets = selectAreaTargets(healer);
        for (Player target : targets) {
            boolean targetIsHealer = environment.players().active(target.getUniqueId())
                    .filter(OfficialClassIds.HEALER::equals)
                    .isPresent();
            Duration duration = targetIsHealer
                    ? settings.areaHealerRegenerationDuration()
                    : settings.areaRegenerationDuration();
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.REGENERATION,
                    durationTicks(duration),
                    2,
                    false,
                    true,
                    true));
        }
        awardExperience(healer, targets.size());
        applyWeakness(healer, settings.areaWeaknessDuration());
    }

    private boolean useDirectHeal(Player healer) {
        Optional<Player> found = targetResolver.findTarget(healer, settings.directRangeBlocks());
        if (found.isEmpty()
                || found.get().equals(healer)
                || !environment.teams().areAllies(
                healer.getUniqueId(), found.get().getUniqueId())) {
            return false;
        }

        CooldownKey key = cooldownKey(healer.getUniqueId());
        if (!environment.cooldowns().tryStart(key, settings.directCooldown())) {
            environment.cooldownDisplay().show(
                    healer, "Blood Bag", environment.cooldowns().remaining(key));
            return true;
        }

        Player target = found.get();
        heal(target, settings.directHealAmount());
        removeNegativeEffects(target);
        removeNegativeEffects(healer);
        applyWeakness(healer, settings.directWeaknessDuration());
        awardExperience(healer, 1);
        return true;
    }

    private List<Player> selectAreaTargets(Player healer) {
        Location origin = healer.getLocation();
        double maximumDistanceSquared = settings.areaRadius() * settings.areaRadius();
        Map<UUID, Player> playersById = new HashMap<>();
        List<HealerTargetCandidate> candidates = new ArrayList<>();
        for (Player candidate : Bukkit.getOnlinePlayers()) {
            if (candidate.equals(healer)
                    || !candidate.getWorld().equals(healer.getWorld())
                    || !environment.teams().areAllies(
                    healer.getUniqueId(), candidate.getUniqueId())) {
                continue;
            }
            double distanceSquared = candidate.getLocation().distanceSquared(origin);
            if (distanceSquared > maximumDistanceSquared) {
                continue;
            }
            playersById.put(candidate.getUniqueId(), candidate);
            candidates.add(new HealerTargetCandidate(
                    candidate.getUniqueId(), candidate.getHealth(), distanceSquared));
        }
        return HealerRules.selectLowestHealth(candidates, settings.areaMaxTargets()).stream()
                .map(candidate -> playersById.get(candidate.playerId()))
                .toList();
    }

    private void refreshHealthDisplay(
            UUID healerId,
            HealthDisplaySession healthDisplay
    ) {
        Player healer = Bukkit.getPlayer(healerId);
        if (healer == null
                || !healer.isOnline()
                || !environment.activeClassGuard().isActive(healer, OfficialClassIds.HEALER)) {
            return;
        }
        double maximumDistanceSquared =
                settings.healthDisplayRadius() * settings.healthDisplayRadius();
        healthDisplay.refresh(
                Bukkit.getOnlinePlayers(),
                target -> target.getWorld().equals(healer.getWorld())
                        && target.getLocation().distanceSquared(healer.getLocation())
                        <= maximumDistanceSquared,
                target -> environment.teams().areAllies(
                        healerId, target.getUniqueId())
                        ? (int) Math.ceil(target.getHealth())
                        : 0);
    }

    private void awardExperience(Player healer, int playersHealed) {
        int amount = Math.multiplyExact(settings.experiencePerPlayer(), playersHealed);
        if (amount > 0) {
            environment.xp().award(healer, amount, "Healer support");
        }
    }

    private static void heal(Player player, double amount) {
        AttributeInstance maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
        double maximum = maxHealth == null ? 20.0D : maxHealth.getValue();
        player.setHealth(Math.min(maximum, player.getHealth() + amount));
    }

    private static void removeNegativeEffects(Player player) {
        for (PotionEffect effect : new ArrayList<>(player.getActivePotionEffects())) {
            if (HealerRules.isNegative(effect.getType())) {
                player.removePotionEffect(effect.getType());
            }
        }
    }

    private static void applyWeakness(Player player, Duration duration) {
        if (duration.isZero()) {
            return;
        }
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.WEAKNESS,
                durationTicks(duration),
                0,
                false,
                true,
                true));
    }

    private static int durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        long ticks = Math.max(1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L);
        return Math.toIntExact(ticks);
    }

    private static CooldownKey cooldownKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.HEALER,
                BLOOD_BAG_ABILITY_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.HEALER);
        ClassItemDefinition bloodBag = ClassItemDefinition.simple(
                BLOOD_BAG,
                "minecraft:popped_chorus_fruit",
                1,
                "Blood Bag",
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.HEALER,
                List.of(new LoadoutEntry(bloodBag, new InventoryPosition(4)))));
    }

    private final class BloodBagListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.HEALER)
                    || !environment.itemTagger().is(event.getItem(), BLOOD_BAG)) {
                return;
            }

            if (event.getAction() == Action.RIGHT_CLICK_AIR
                    || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                event.setUseItemInHand(Event.Result.DENY);
                useAreaHeal(event.getPlayer());
            } else if ((event.getAction() == Action.LEFT_CLICK_AIR
                    || event.getAction() == Action.LEFT_CLICK_BLOCK)
                    && useDirectHeal(event.getPlayer())) {
                event.setUseItemInHand(Event.Result.DENY);
            }
        }
    }
}
