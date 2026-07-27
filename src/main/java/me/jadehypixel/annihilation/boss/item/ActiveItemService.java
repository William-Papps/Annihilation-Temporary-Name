package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.combat.DamageKind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Direct-use Legendary weapons, movement items, horn and infinite ration. */
public final class ActiveItemService implements Listener {
    private final SpecialItemContext context;

    public ActiveItemService(SpecialItemContext context) {
        this.context = context;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getItem() == null) {
            return;
        }
        SpecialItemId id = context.tagger().identify(event.getItem()).orElse(null);
        if (id == null) {
            return;
        }
        switch (id) {
            case EARTH_SHAKER -> {
                if (event.getAction().isRightClick() && event.getClickedBlock() != null) {
                    event.setCancelled(true);
                    earthShaker(event.getPlayer(), event.getItem());
                }
            }
            case PHANTOM_BLADE -> {
                if (event.getAction().isRightClick()) {
                    event.setCancelled(true);
                    phantomBlade(event.getPlayer(), event.getItem());
                }
            }
            case REAPERS_SCYTHE -> {
                if (event.getAction().isRightClick()) {
                    event.setCancelled(true);
                    reapersScythe(event.getPlayer());
                }
            }
            case HORN_OF_THE_NORTH -> {
                if (event.getAction().isRightClick()) {
                    horn(event.getPlayer());
                }
            }
            default -> {
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onFangDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof EvokerFangs fangs
                && context.tagger().projectileId(fangs)
                .filter("reaper_fangs"::equals).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRation(PlayerItemConsumeEvent event) {
        if (!context.tagger().is(event.getItem(), SpecialItemId.SAVAGE_RATION)) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        player.setFoodLevel(Math.min(20, player.getFoodLevel() + 4));
        player.setSaturation(Math.min(
                player.getFoodLevel(), player.getSaturation() + 12.8F));
    }

    private void earthShaker(Player player, ItemStack axe) {
        BossItemSettings settings = context.settings().get();
        if (!begin(player, SpecialItemId.EARTH_SHAKER,
                "shockwave", settings.earthShakerCooldown())) {
            return;
        }
        context.durability().damage(player, EquipmentSlot.HAND, axe, 25);
        Location origin = player.getLocation();
        origin.getWorld().spawnParticle(
                Particle.BLOCK, origin, 80, settings.earthShakerRadius(),
                0.2D, settings.earthShakerRadius(), 0.0D,
                Material.DIRT.createBlockData());
        for (LivingEntity target : origin.getWorld().getNearbyLivingEntities(
                origin, settings.earthShakerRadius())) {
            if (!validAreaTarget(player, target) || !player.hasLineOfSight(target)) {
                continue;
            }
            double distance = target.getLocation().distance(origin);
            double damageHearts = distance <= settings.earthShakerInnerRadius()
                    ? settings.earthShakerInnerDamageHearts()
                    : settings.earthShakerOuterDamageHearts();
            context.damage(player, player, target,
                    damageHearts * 2.0D, DamageKind.PHYSICAL);
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.SLOWNESS, 100, 2, false, true, true));
            Vector knockback = target.getLocation().toVector()
                    .subtract(origin.toVector()).setY(0.25D);
            if (knockback.lengthSquared() > 0.01D) {
                target.setVelocity(knockback.normalize().multiply(1.1D)
                        .setY(0.35D));
            }
        }
    }

    private void phantomBlade(Player player, ItemStack blade) {
        Vector direction = player.getEyeLocation().getDirection().normalize();
        RayTraceResult obstruction = player.getWorld().rayTraceBlocks(
                player.getEyeLocation(), direction, 8.0D,
                FluidCollisionMode.ALWAYS, true);
        double maximum = obstruction == null ? 8.0D
                : Math.max(0.0D, obstruction.getHitPosition().distance(
                player.getEyeLocation().toVector()) - 0.65D);
        Location lastSafe = null;
        for (double distance = 0.5D; distance <= maximum; distance += 0.25D) {
            Location candidate = player.getLocation().clone()
                    .add(direction.clone().multiply(distance));
            if (safe(candidate)) {
                lastSafe = candidate;
            }
        }
        if (lastSafe == null || lastSafe.distanceSquared(player.getLocation()) < 0.25D) {
            player.sendActionBar(Component.text(
                    "The dash route is blocked.", NamedTextColor.RED));
            return;
        }
        if (!begin(player, SpecialItemId.PHANTOM_BLADE,
                "dash", Duration.ofSeconds(10))) {
            return;
        }
        context.durability().damage(player, EquipmentSlot.HAND, blade, 25);
        player.teleport(lastSafe);
        player.getWorld().spawnParticle(
                Particle.PORTAL, lastSafe.clone().add(0.0D, 1.0D, 0.0D),
                30, 0.4D, 0.8D, 0.4D, 0.0D);
    }

    private void reapersScythe(Player player) {
        if (!begin(player, SpecialItemId.REAPERS_SCYTHE,
                "fang_line", Duration.ofSeconds(8))) {
            return;
        }
        Set<UUID> hit = new HashSet<>();
        Vector direction = player.getLocation().getDirection().setY(0.0D);
        if (direction.lengthSquared() < 0.01D) {
            direction = new Vector(0.0D, 0.0D, 1.0D);
        }
        direction.normalize();
        for (int block = 1; block <= 5; block++) {
            Location location = player.getLocation().clone()
                    .add(direction.clone().multiply(block));
            EvokerFangs fangs = location.getWorld().spawn(location, EvokerFangs.class);
            context.tagger().tagProjectile(
                    fangs, "reaper_fangs", player.getUniqueId(), context.matchId().get());
            Bukkit.getScheduler().runTaskLater(
                    context.plugin(), fangs::remove, 30L);
            for (LivingEntity target :
                    location.getWorld().getNearbyLivingEntities(location, 1.15D)) {
                if (!hit.add(target.getUniqueId()) || !validAreaTarget(player, target)) {
                    continue;
                }
                context.damage(player, fangs, target, 2.0D, DamageKind.TRUE);
                target.addPotionEffect(new PotionEffect(
                        PotionEffectType.WITHER, 100, 0, false, true, true));
                target.addPotionEffect(new PotionEffect(
                        PotionEffectType.BLINDNESS, 100, 0, false, true, true));
            }
        }
    }

    private void horn(Player player) {
        if (!begin(player, SpecialItemId.HORN_OF_THE_NORTH,
                "rally", Duration.ofSeconds(60))) {
            return;
        }
        for (Player target : player.getWorld().getNearbyPlayers(
                player.getLocation(), 10.0D)) {
            if (!target.equals(player)
                    && !context.teams().areAllies(
                    player.getUniqueId(), target.getUniqueId())) {
                continue;
            }
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.RESISTANCE, 600, 0, false, true, true));
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.SPEED, 600, 0, false, true, true));
        }
    }

    private boolean begin(
            Player player,
            SpecialItemId item,
            String ability,
            Duration duration
    ) {
        if (context.cooldowns().tryStart(
                player.getUniqueId(), item, ability, duration)) {
            return true;
        }
        long seconds = Math.max(1L, context.cooldowns()
                .remaining(player.getUniqueId(), item, ability).toSeconds());
        player.sendActionBar(Component.text(
                "Ability ready in " + seconds + "s.", NamedTextColor.RED));
        return false;
    }

    private boolean validAreaTarget(Player owner, LivingEntity target) {
        if (target.equals(owner)) {
            return false;
        }
        if (target instanceof Player player) {
            return context.validEnemy(owner, player);
        }
        return target instanceof Mob && !target.isInvulnerable();
    }

    private static boolean safe(Location location) {
        return location.getY() > location.getWorld().getMinHeight() + 1
                && location.getBlock().isPassable()
                && location.clone().add(0.0D, 1.0D, 0.0D).getBlock().isPassable()
                && location.clone().subtract(0.0D, 1.0D, 0.0D)
                .getBlock().getType().isSolid()
                && location.getBlock().getType() != Material.LAVA
                && location.clone().add(0.0D, 1.0D, 0.0D)
                .getBlock().getType() != Material.LAVA;
    }
}
