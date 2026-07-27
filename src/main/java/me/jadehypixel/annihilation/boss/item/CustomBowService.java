package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.combat.DamageKind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Custom bow launch requirements, attribution, hit effects and delayed impacts. */
public final class CustomBowService implements Listener {
    private static final float FULL_DRAW = 0.99F;
    private final SpecialItemContext context;
    private final CustomProjectileService projectiles;
    private final Map<UUID, Integer> pendingNativeDurability = new HashMap<>();
    private final Set<UUID> resolved = new HashSet<>();
    private final Map<MarkPair, Marks> marks = new HashMap<>();

    public CustomBowService(
            SpecialItemContext context,
            CustomProjectileService projectiles
    ) {
        this.context = context;
        this.projectiles = projectiles;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || event.getBow() == null
                || !(event.getProjectile() instanceof Projectile projectile)) {
            return;
        }
        SpecialItemId id = context.tagger().identify(event.getBow()).orElse(null);
        if (id == null) {
            return;
        }
        switch (id) {
            case BOW_OF_AETHER, DETONATORS_MARK -> tag(projectile, id);
            case SNOWPIERCER -> {
                if (event.getForce() >= FULL_DRAW) {
                    tag(projectile, id);
                }
            }
            case FIRWENS_FURY -> fireFirwen(event, player, projectile);
            case STOMPER -> fireStomper(event, player, projectile);
            case WITHER_SHOT -> fireWitherShot(event, player, projectile);
            default -> {
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onArrowDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Projectile projectile)
                || !(event.getEntity() instanceof Player target)) {
            return;
        }
        SpecialItemId id = context.tagger().projectileId(projectile)
                .flatMap(SpecialItemId::parse).orElse(null);
        Player shooter = context.tagger().projectileOwner(projectile)
                .map(Bukkit::getPlayer).orElse(null);
        if (id == null || !context.validEnemy(shooter, target)) {
            return;
        }
        switch (id) {
            case BOW_OF_AETHER -> {
                BossItemSettings settings = context.settings().get();
                if (context.cooldowns().tryStart(shooter.getUniqueId(), id,
                        "levitation", settings.aetherCooldown())) {
                    target.addPotionEffect(new PotionEffect(
                            PotionEffectType.LEVITATION,
                            Math.toIntExact(settings.aetherDuration().toMillis() / 50L),
                            0, false, true, true));
                }
            }
            case SNOWPIERCER -> {
                target.addPotionEffect(effect(PotionEffectType.SLOWNESS, 60, 1));
                target.addPotionEffect(effect(PotionEffectType.MINING_FATIGUE, 60, 0));
            }
            case DETONATORS_MARK -> mark(shooter, target);
            default -> {
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onImpact(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        SpecialItemId id = context.tagger().projectileId(projectile)
                .flatMap(SpecialItemId::parse).orElse(null);
        if (id == null || !resolved.add(projectile.getUniqueId())) {
            return;
        }
        Player owner = context.tagger().projectileOwner(projectile)
                .map(Bukkit::getPlayer).orElse(null);
        if (owner == null) {
            return;
        }
        Location impact = projectile.getLocation().clone();
        if (id == SpecialItemId.FIRWENS_FURY) {
            firwenImpact(owner, projectile, impact);
        } else if (id == SpecialItemId.STOMPER) {
            projectile.remove();
            Bukkit.getScheduler().runTaskLater(
                    context.plugin(), () -> stomperImpact(owner, impact), 20L);
        }
        Bukkit.getScheduler().runTaskLater(
                context.plugin(), () -> resolved.remove(projectile.getUniqueId()), 200L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDetonate(PlayerInteractEvent event) {
        if (!event.getAction().isLeftClick()
                || !context.tagger().is(event.getItem(), SpecialItemId.DETONATORS_MARK)) {
            return;
        }
        event.setCancelled(true);
        UUID shooter = event.getPlayer().getUniqueId();
        long now = System.currentTimeMillis();
        for (Map.Entry<MarkPair, Marks> entry : new ArrayList<>(marks.entrySet())) {
            if (!entry.getKey().shooter().equals(shooter)) {
                continue;
            }
            marks.remove(entry.getKey());
            if (entry.getValue().expiresAt() < now) {
                continue;
            }
            Player target = Bukkit.getPlayer(entry.getKey().target());
            if (context.validEnemy(event.getPlayer(), target)) {
                context.damage(event.getPlayer(), event.getPlayer(), target,
                        entry.getValue().count() * 0.5D, DamageKind.MAGIC);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onNativeDurability(PlayerItemDamageEvent event) {
        int count = pendingNativeDurability.getOrDefault(
                event.getPlayer().getUniqueId(), 0);
        if (count <= 0 || event.getItem().getType() != Material.BOW) {
            return;
        }
        event.setCancelled(true);
        if (count == 1) {
            pendingNativeDurability.remove(event.getPlayer().getUniqueId());
        } else {
            pendingNativeDurability.put(event.getPlayer().getUniqueId(), count - 1);
        }
    }

    private void fireFirwen(
            EntityShootBowEvent event,
            Player player,
            Projectile projectile
    ) {
        if (!requirements(event, player, 3, SpecialItemId.FIRWENS_FURY,
                Duration.ofSeconds(5), 6)) {
            return;
        }
        tag(projectile, SpecialItemId.FIRWENS_FURY);
        if (projectile instanceof AbstractArrow original) {
            Vector velocity = original.getVelocity();
            for (double angle : new double[]{-0.10D, 0.10D}) {
                Arrow extra = original.getWorld().spawnArrow(
                        original.getLocation(),
                        velocity.clone().rotateAroundY(angle).normalize(),
                        (float) velocity.length(), 0.0F);
                extra.setShooter(player);
                extra.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                tag(extra, SpecialItemId.FIRWENS_FURY);
            }
        }
    }

    private void fireStomper(
            EntityShootBowEvent event,
            Player player,
            Projectile projectile
    ) {
        if (requirements(event, player, 2, SpecialItemId.STOMPER,
                Duration.ofSeconds(15), 3)) {
            tag(projectile, SpecialItemId.STOMPER);
        }
    }

    private void fireWitherShot(
            EntityShootBowEvent event,
            Player player,
            Projectile projectile
    ) {
        if (event.getForce() < FULL_DRAW || countArrows(player) < 2) {
            reject(event, player, "Wither Shot needs a full draw and two arrows.");
            return;
        }
        ItemStack bow = event.getBow();
        event.setCancelled(true);
        projectile.remove();
        removeArrows(player, 2);
        context.durability().damage(player, event.getHand(), bow, 10);
        Vector velocity = projectile.getVelocity();
        double damage = projectile instanceof AbstractArrow arrow
                ? Math.max(1.0D, Math.ceil(arrow.getDamage() * velocity.length()))
                : 10.0D;
        projectiles.launch(player,
                player.getEyeLocation().add(
                        player.getEyeLocation().getDirection().multiply(1.2D)),
                velocity, damage);
    }

    private boolean requirements(
            EntityShootBowEvent event,
            Player player,
            int arrows,
            SpecialItemId id,
            Duration cooldown,
            int durability
    ) {
        if (event.getForce() < FULL_DRAW || countArrows(player) < arrows) {
            reject(event, player, registryName(id)
                    + " needs a full draw and " + arrows + " arrows.");
            return false;
        }
        if (!context.cooldowns().tryStart(
                player.getUniqueId(), id, "shot", cooldown)) {
            reject(event, player, "That shot is still recharging.");
            return false;
        }
        suppressVanillaArrowConsumption(event);
        removeArrows(player, arrows);
        context.durability().damage(player, event.getHand(), event.getBow(), durability);
        pendingNativeDurability.merge(player.getUniqueId(), 1, Integer::sum);
        return true;
    }

    @SuppressWarnings("deprecation")
    private static void suppressVanillaArrowConsumption(EntityShootBowEvent event) {
        event.setConsumeArrow(false);
    }

    private void reject(EntityShootBowEvent event, Player player, String message) {
        event.setCancelled(true);
        event.getProjectile().remove();
        player.sendActionBar(Component.text(message, NamedTextColor.RED));
    }

    private void tag(Projectile projectile, SpecialItemId id) {
        if (!(projectile.getShooter() instanceof Player owner)) {
            return;
        }
        context.tagger().tagProjectile(
                projectile, id.id(), owner.getUniqueId(), context.matchId().get());
    }

    private void firwenImpact(Player owner, Projectile direct, Location impact) {
        impact.getWorld().strikeLightningEffect(impact);
        for (LivingEntity target : impact.getWorld().getNearbyLivingEntities(impact, 6.0D)) {
            if (target instanceof Player player) {
                if (!context.validEnemy(owner, player)) {
                    continue;
                }
            } else if (!(target instanceof Mob) || target.equals(owner)) {
                continue;
            }
            context.damage(owner, direct, target, 4.0D, DamageKind.PROJECTILE);
        }
        direct.remove();
    }

    private void stomperImpact(Player owner, Location impact) {
        if (!owner.isOnline()) {
            return;
        }
        for (int degree = 0; degree < 360; degree += 10) {
            double radians = Math.toRadians(degree);
            impact.getWorld().spawnParticle(
                    Particle.CLOUD,
                    impact.clone().add(Math.cos(radians) * 4.0D, 0.2D,
                            Math.sin(radians) * 4.0D),
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        for (LivingEntity target : impact.getWorld().getNearbyLivingEntities(impact, 4.0D)) {
            if (target instanceof Player player) {
                if (!context.validEnemy(owner, player)) {
                    continue;
                }
            } else if (!(target instanceof Mob) || target.equals(owner)) {
                continue;
            }
            Vector velocity = target.getVelocity();
            velocity.setY(context.settings().get().stomperUpwardVelocity());
            target.setVelocity(velocity);
        }
    }

    private void mark(Player shooter, Player target) {
        long now = System.currentTimeMillis();
        marks.entrySet().removeIf(entry -> entry.getValue().expiresAt() < now);
        MarkPair pair = new MarkPair(shooter.getUniqueId(), target.getUniqueId());
        int count = Math.min(8, marks.getOrDefault(pair, new Marks(0, 0L)).count() + 1);
        marks.put(pair, new Marks(count, now + 10_000L));
        shooter.sendActionBar(Component.text(
                "Detonation marks: " + count + "/8", NamedTextColor.GOLD));
    }

    private static int countArrows(Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item != null && item.getType() == Material.ARROW) {
                count += item.getAmount();
            }
        }
        return count;
    }

    private static void removeArrows(Player player, int amount) {
        for (int slot = 0; slot < player.getInventory().getStorageContents().length
                && amount > 0; slot++) {
            ItemStack item = player.getInventory().getItem(slot);
            if (item == null || item.getType() != Material.ARROW) {
                continue;
            }
            int removed = Math.min(amount, item.getAmount());
            item.setAmount(item.getAmount() - removed);
            amount -= removed;
        }
    }

    private static PotionEffect effect(
            PotionEffectType type,
            int duration,
            int amplifier
    ) {
        return new PotionEffect(type, duration, amplifier, false, true, true);
    }

    private static String registryName(SpecialItemId id) {
        String[] parts = id.id().split("_");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (!result.isEmpty()) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return result.toString();
    }

    public void clearMatch() {
        marks.clear();
        resolved.clear();
        pendingNativeDurability.clear();
    }

    private record MarkPair(UUID shooter, UUID target) {
    }

    private record Marks(int count, long expiresAt) {
    }
}
