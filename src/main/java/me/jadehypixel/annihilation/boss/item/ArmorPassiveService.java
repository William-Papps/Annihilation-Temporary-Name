package me.jadehypixel.annihilation.boss.item;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import org.bukkit.attribute.Attribute;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Equipped armor reactions and safely owned permanent equipment effects. */
public final class ArmorPassiveService implements Listener, AutoCloseable {
    private final SpecialItemContext context;
    private final Map<UUID, Set<PotionEffectType>> managed = new HashMap<>();
    private final BukkitTask task;
    private boolean reflecting;

    public ArmorPassiveService(SpecialItemContext context) {
        this.context = context;
        task = Bukkit.getScheduler().runTaskTimer(
                context.plugin(), this::tick, 1L, 10L);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if ((event.getCause() == EntityDamageEvent.DamageCause.FIRE
                || event.getCause() == EntityDamageEvent.DamageCause.FIRE_TICK
                || context.settings().get().extinguishmentIncludesLava()
                && event.getCause() == EntityDamageEvent.DamageCause.LAVA)
                && is(player.getInventory().getHelmet(),
                SpecialItemId.HELMET_OF_EXTINGUISHMENT)) {
            event.setCancelled(true);
            player.setFireTicks(0);
            return;
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL
                && player.getFallDistance() > 3.0F
                && is(player.getInventory().getBoots(), SpecialItemId.BOOTS_OF_GRACE)) {
            ItemStack boots = player.getInventory().getBoots();
            event.setCancelled(true);
            int rawCost = Math.max(1, (int) Math.ceil(player.getFallDistance()
                    / context.settings().get().graceBlocksPerDurability()));
            context.durability().damage(
                    player, EquipmentSlot.FEET, boots, rawCost);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnemyHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player wearer)) {
            return;
        }
        Player attacker = attacker(event);
        if (!context.validEnemy(attacker, wearer)) {
            return;
        }
        if (is(wearer.getInventory().getChestplate(),
                SpecialItemId.CHESTPLATE_OF_FORTITUDE)) {
            wearer.addPotionEffect(effect(PotionEffectType.REGENERATION, 100, 0,
                    true, true));
        }
        if (is(wearer.getInventory().getLeggings(),
                SpecialItemId.LEGGINGS_OF_SWIFTNESS)) {
            wearer.addPotionEffect(effect(PotionEffectType.SPEED, 100, 0,
                    true, true));
        }
        if (!reflecting && is(wearer.getInventory().getChestplate(),
                SpecialItemId.PERMAFROST_CORE)
                && ThreadLocalRandom.current().nextDouble() < 0.15D) {
            attacker.addPotionEffect(effect(
                    PotionEffectType.SLOWNESS, 60, 0, true, true));
            attacker.setFreezeTicks(Math.max(attacker.getFreezeTicks(), 60));
        }
        if (!reflecting && is(wearer.getInventory().getLeggings(),
                SpecialItemId.WITHERED_RETRIBUTION)
                && ThreadLocalRandom.current().nextDouble() < 0.10D) {
            double maximum = maximumHealth(wearer);
            double missing = 1.0D - wearer.getHealth() / maximum;
            double reflected = 1.0D + 3.0D * Math.max(0.0D, Math.min(1.0D, missing));
            reflecting = true;
            try {
                context.damage(wearer, wearer, attacker, reflected,
                        me.jadehypixel.annihilation.combat.DamageKind.TRUE);
            } finally {
                reflecting = false;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onKnockback(EntityPushedByEntityAttackEvent event) {
        if (event.getEntity() instanceof Player player
                && is(player.getInventory().getChestplate(),
                SpecialItemId.PERMAFROST_CORE)) {
            event.setKnockback(event.getKnockback().multiply(0.5D));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPotion(EntityPotionEffectEvent event) {
        if (event.getEntity() instanceof Player player
                && event.getNewEffect() != null
                && event.getNewEffect().getType().equals(PotionEffectType.WITHER)
                && is(player.getInventory().getHelmet(),
                SpecialItemId.CROWN_OF_THE_WITHERED)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        update(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clearManaged(event.getPlayer());
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            update(player);
        }
    }

    private void update(Player player) {
        boolean extinguishment = is(player.getInventory().getHelmet(),
                SpecialItemId.HELMET_OF_EXTINGUISHMENT);
        if (extinguishment) {
            player.setFireTicks(0);
        }
        boolean fullSet = extinguishment
                && is(player.getInventory().getChestplate(),
                SpecialItemId.CHESTPLATE_OF_FORTITUDE)
                && is(player.getInventory().getLeggings(),
                SpecialItemId.LEGGINGS_OF_SWIFTNESS)
                && is(player.getInventory().getBoots(), SpecialItemId.BOOTS_OF_GRACE);
        own(player, PotionEffectType.INVISIBILITY, fullSet, 0);

        boolean crown = is(player.getInventory().getHelmet(),
                SpecialItemId.CROWN_OF_THE_WITHERED);
        if (crown && player.hasPotionEffect(PotionEffectType.WITHER)) {
            player.removePotionEffect(PotionEffectType.WITHER);
        }
        own(player, PotionEffectType.RESISTANCE,
                crown && player.getHealth() < maximumHealth(player) * 0.5D, 0);

        boolean forge = is(player.getInventory().getLeggings(),
                SpecialItemId.FORGE_WALKERS_LEGGINGS);
        own(player, PotionEffectType.HASTE, forge, 0);
        own(player, PotionEffectType.FIRE_RESISTANCE, forge, 0);
        own(player, PotionEffectType.SPEED,
                is(player.getInventory().getBoots(), SpecialItemId.TUNDRA_STRIDERS), 0);
    }

    private void own(
            Player player,
            PotionEffectType type,
            boolean required,
            int amplifier
    ) {
        Set<PotionEffectType> types = managed.computeIfAbsent(
                player.getUniqueId(), ignored -> new HashSet<>());
        PotionEffect existing = player.getPotionEffect(type);
        if (required) {
            if (existing == null
                    || existing.getAmplifier() < amplifier
                    || types.contains(type)
                    && existing.getAmplifier() == amplifier
                    && existing.getDuration() <= 20) {
                player.addPotionEffect(effect(type, 40, amplifier, false, false));
                types.add(type);
            }
            return;
        }
        if (types.remove(type) && isOwned(existing, amplifier)) {
            player.removePotionEffect(type);
        }
        if (types.isEmpty()) {
            managed.remove(player.getUniqueId());
        }
    }

    private void clearManaged(Player player) {
        Set<PotionEffectType> effects = managed.remove(player.getUniqueId());
        if (effects == null) {
            return;
        }
        for (PotionEffectType type : effects) {
            PotionEffect current = player.getPotionEffect(type);
            if (isOwned(current, 0)) {
                player.removePotionEffect(type);
            }
        }
    }

    private boolean is(ItemStack item, SpecialItemId id) {
        return context.tagger().is(item, id);
    }

    private static Player attacker(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            return player;
        }
        if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player player) {
            return player;
        }
        return null;
    }

    private static PotionEffect effect(
            PotionEffectType type,
            int duration,
            int amplifier,
            boolean particles,
            boolean icon
    ) {
        return new PotionEffect(type, duration, amplifier, false, particles, icon);
    }

    private static boolean isOwned(PotionEffect effect, int amplifier) {
        return effect != null
                && effect.getAmplifier() == amplifier
                && effect.getDuration() <= 40
                && !effect.hasParticles()
                && !effect.hasIcon();
    }

    private static double maximumHealth(Player player) {
        var attribute = player.getAttribute(Attribute.MAX_HEALTH);
        return Math.max(1.0D, attribute == null ? 20.0D : attribute.getValue());
    }

    @Override
    public void close() {
        task.cancel();
        for (Player player : Bukkit.getOnlinePlayers()) {
            clearManaged(player);
        }
    }
}
