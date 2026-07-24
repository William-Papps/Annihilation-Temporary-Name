package me.jadehypixel.annihilation.classes.impl.warrior;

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
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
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
import java.util.Optional;
import java.util.UUID;

public final class WarriorClass implements AnnihilationClass {
    public static final ClassItemId FRENZY =
            ClassItemId.of(OfficialClassIds.WARRIOR, "frenzy");
    private static final String FRENZY_ABILITY_ID = "frenzy";

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.WARRIOR,
            "Warrior",
            "minecraft:stone_sword",
            "Deal additional melee damage and sustain yourself with Frenzy.",
            List.of(
                    "Deal +1 armor-reduced damage with melee weapons.",
                    "Frenzy grants another +1 damage and Speed I for 12 seconds.",
                    "Frenzy heals 2 health every 4 seconds, for 6 health total."),
            new RankUnlock(2_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Warrior"),
                    ClassSource.of(
                            "Official Obvious Osmium 2.16.0 changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-obvious-osmium-2-16-0.415696/"),
                    ClassSource.of(
                            "Community live-behavior reference (cooldown only)",
                            "https://w.atwiki.jp/anni-ja/pages/64.html"))
    );
    private final ClassLoadout loadout = createLoadout();
    private final Map<UUID, FrenzySession> sessions = new HashMap<>();
    private ClassEnvironment environment;
    private WarriorSettings settings;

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
        return List.of(new WarriorListener());
    }

    @Override
    public void onUnequip(ClassPlayerContext player, UnequipReason reason) {
        finishFrenzy(player.playerId(), false);
    }

    @Override
    public void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(sessions.keySet())) {
            finishFrenzy(playerId, false);
        }
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.WARRIOR);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        if (environment != null) {
            if (environment != supplied) {
                throw new IllegalStateException("Warrior is already attached to another class environment");
            }
            return;
        }
        environment = supplied;
        settings = WarriorSettings.from(environment.configs().forClass(OfficialClassIds.WARRIOR));
    }

    private void activateFrenzy(Player player) {
        UUID playerId = player.getUniqueId();
        if (sessions.containsKey(playerId)) {
            player.sendActionBar(Component.text("Frenzy is already active", NamedTextColor.RED));
            return;
        }

        CooldownKey key = cooldownKey(playerId);
        if (!environment.cooldowns().tryStart(key, settings.frenzyCooldown())) {
            environment.cooldownDisplay().show(
                    player, "Frenzy", environment.cooldowns().remaining(key));
            return;
        }

        PotionEffect previousSpeed = player.getPotionEffect(PotionEffectType.SPEED);
        PotionEffect frenzySpeed = new PotionEffect(
                PotionEffectType.SPEED,
                durationTicks(settings.frenzyDuration()),
                0,
                false,
                true,
                true);
        FrenzySession session = new FrenzySession(
                previousSpeed, player.addPotionEffect(frenzySpeed), settings.healCount());
        sessions.put(playerId, session);
        session.task = environment.scheduler().runRepeating(
                durationTicks(settings.healInterval()),
                durationTicks(settings.healInterval()),
                () -> tickFrenzy(playerId));
        player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0.0D, 1.0D, 0.0D), 24,
                0.5D, 0.8D, 0.5D, 0.1D);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0F, 0.7F);
        player.sendActionBar(Component.text("Frenzy activated", NamedTextColor.RED));
    }

    private void tickFrenzy(UUID playerId) {
        FrenzySession session = sessions.get(playerId);
        Player player = Bukkit.getPlayer(playerId);
        if (session == null
                || player == null
                || !player.isOnline()
                || !environment.activeClassGuard().isActive(player, OfficialClassIds.WARRIOR)) {
            finishFrenzy(playerId, false);
            return;
        }

        heal(player, settings.healAmount());
        session.healsRemaining--;
        player.getWorld().spawnParticle(Particle.HEART, player.getLocation().add(0.0D, 1.0D, 0.0D), 3,
                0.35D, 0.35D, 0.35D, 0.0D);
        if (session.healsRemaining == 0) {
            finishFrenzy(playerId, true);
        }
    }

    private void finishFrenzy(UUID playerId, boolean naturalEnd) {
        FrenzySession session = sessions.remove(playerId);
        if (session == null) {
            return;
        }
        if (session.task != null && !session.task.isCancelled()) {
            session.task.cancel();
        }
        if (naturalEnd || !session.speedApplied) {
            return;
        }

        Player player = Bukkit.getPlayer(playerId);
        if (player == null) {
            return;
        }
        PotionEffect current = player.getPotionEffect(PotionEffectType.SPEED);
        if (current != null && current.getAmplifier() == 0) {
            player.removePotionEffect(PotionEffectType.SPEED);
            if (session.previousSpeed != null) {
                player.addPotionEffect(session.previousSpeed);
            }
        }
    }

    private static void heal(Player player, double amount) {
        AttributeInstance maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
        double maximum = maxHealth == null ? 20.0D : maxHealth.getValue();
        player.setHealth(Math.min(maximum, player.getHealth() + amount));
    }

    private CooldownKey cooldownKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.WARRIOR,
                FRENZY_ABILITY_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static int durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        long ticks = Math.max(1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L);
        return Math.toIntExact(ticks);
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.WARRIOR);
        ClassItemDefinition frenzy = ClassItemDefinition.simple(
                FRENZY,
                "minecraft:blaze_powder",
                1,
                "Frenzy",
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition healingPotion = new ClassItemDefinition(
                ClassItemId.of(OfficialClassIds.WARRIOR, "healing_potion"),
                "minecraft:potion",
                1,
                "Potion of Healing",
                List.of(),
                Map.of(),
                false,
                Optional.of(new PotionItemData("minecraft:healing")),
                ClassItemPolicy.standardSoulbound());
        return ClassLoadout.overlay(common, new ClassLoadout(OfficialClassIds.WARRIOR, List.of(
                new LoadoutEntry(frenzy, new InventoryPosition(4)),
                new LoadoutEntry(healingPotion, new InventoryPosition(5)))));
    }

    private final class WarriorListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || (event.getAction() != Action.RIGHT_CLICK_AIR
                    && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.WARRIOR)
                    || !environment.itemTagger().is(event.getItem(), FRENZY)) {
                return;
            }
            event.setUseItemInHand(Event.Result.DENY);
            activateFrenzy(event.getPlayer());
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onMeleeDamage(EntityDamageByEntityEvent event) {
            if (!(event.getDamager() instanceof Player attacker)
                    || !environment.activeClassGuard().isActive(attacker, OfficialClassIds.WARRIOR)
                    || !WarriorDamageRules.isMeleeWeapon(
                    attacker.getInventory().getItemInMainHand().getType())) {
                return;
            }
            event.setDamage(event.getDamage()
                    + WarriorDamageRules.bonusDamage(sessions.containsKey(attacker.getUniqueId())));
        }
    }

    private static final class FrenzySession {
        private final PotionEffect previousSpeed;
        private final boolean speedApplied;
        private int healsRemaining;
        private ScheduledTask task;

        private FrenzySession(PotionEffect previousSpeed, boolean speedApplied, int healsRemaining) {
            this.previousSpeed = previousSpeed;
            this.speedApplied = speedApplied;
            this.healsRemaining = healsRemaining;
        }
    }
}
