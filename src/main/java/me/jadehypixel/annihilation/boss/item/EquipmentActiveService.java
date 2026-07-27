package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.combat.DamageKind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tick-bounded Bull's Hooves charge and Winter's Wrath hold sessions. */
public final class EquipmentActiveService implements Listener, AutoCloseable {
    private final SpecialItemContext context;
    private final Map<UUID, Integer> bullCharges = new HashMap<>();
    private final Map<UUID, WinterSession> winter = new HashMap<>();
    private final BukkitTask task;

    public EquipmentActiveService(SpecialItemContext context) {
        this.context = context;
        task = Bukkit.getScheduler().runTaskTimer(
                context.plugin(), this::tick, 1L, 1L);
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        if (!event.isSneaking()) {
            bullCharges.remove(player.getUniqueId());
            stopWinter(player);
            return;
        }
        if (context.tagger().is(
                player.getInventory().getBoots(), SpecialItemId.BULLS_HOOVES)
                && context.cooldowns().ready(
                player.getUniqueId(), SpecialItemId.BULLS_HOOVES, "charge")) {
            bullCharges.put(player.getUniqueId(), 0);
        }
        if (context.tagger().is(
                player.getInventory().getChestplate(), SpecialItemId.WINTERS_WRATH)
                && context.cooldowns().ready(
                player.getUniqueId(), SpecialItemId.WINTERS_WRATH, "storm")) {
            startWinter(player);
        }
    }

    private void tick() {
        tickBulls();
        tickWinter();
    }

    private void tickBulls() {
        for (Map.Entry<UUID, Integer> entry :
                new ArrayList<>(bullCharges.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline() || !player.isSneaking()
                    || !context.tagger().is(player.getInventory().getBoots(),
                    SpecialItemId.BULLS_HOOVES)) {
                bullCharges.remove(entry.getKey());
                continue;
            }
            int ticks = entry.getValue() + 1;
            if (ticks >= 60) {
                bullCharges.remove(entry.getKey());
                player.addPotionEffect(new PotionEffect(
                        PotionEffectType.SPEED, 200, 4, false, true, true));
                context.cooldowns().tryStart(
                        player.getUniqueId(), SpecialItemId.BULLS_HOOVES,
                        "charge", Duration.ofSeconds(20));
                player.sendActionBar(Component.text(
                        "Bull's Hooves charged!", NamedTextColor.GOLD));
            } else {
                bullCharges.put(entry.getKey(), ticks);
                if (ticks % 10 == 0) {
                    player.sendActionBar(Component.text(
                            "Charging " + Math.min(100, ticks * 100 / 60) + "%",
                            NamedTextColor.YELLOW));
                }
            }
        }
    }

    private void startWinter(Player player) {
        WinterSession session = new WinterSession(
                player.getWorld().getUID(), 0, 0);
        winter.put(player.getUniqueId(), session);
        Location origin = player.getLocation();
        for (Player target : origin.getWorld().getNearbyPlayers(origin, 3.0D)) {
            if (!context.validEnemy(player, target)) {
                continue;
            }
            context.damage(player, player, target, 4.0D, DamageKind.MAGIC);
            Vector away = target.getLocation().toVector()
                    .subtract(origin.toVector()).setY(0.25D);
            if (away.lengthSquared() > 0.01D) {
                target.setVelocity(away.normalize().multiply(0.8D).setY(0.35D));
            }
        }
    }

    private void tickWinter() {
        int maximumTicks = Math.toIntExact(
                context.settings().get().winterMaximumDuration().toMillis() / 50L);
        for (Map.Entry<UUID, WinterSession> entry :
                new ArrayList<>(winter.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            WinterSession session = entry.getValue();
            if (player == null || !player.isOnline() || !player.isSneaking()
                    || !player.getWorld().getUID().equals(session.world())
                    || !context.tagger().is(player.getInventory().getChestplate(),
                    SpecialItemId.WINTERS_WRATH)
                    || session.ticks() >= maximumTicks) {
                if (player != null) {
                    stopWinter(player);
                } else {
                    winter.remove(entry.getKey());
                }
                continue;
            }
            int ticks = session.ticks() + 1;
            Location origin = player.getLocation().clone().add(0.0D, 1.0D, 0.0D);
            origin.getWorld().spawnParticle(
                    Particle.SNOWFLAKE, origin, 12, 2.5D, 1.2D, 2.5D, 0.01D);
            for (Player target : origin.getWorld().getNearbyPlayers(origin, 3.0D)) {
                if (!context.validEnemy(player, target)) {
                    continue;
                }
                target.addPotionEffect(new PotionEffect(
                        PotionEffectType.SLOWNESS, 30, 0, false, true, true));
                target.setFreezeTicks(Math.max(target.getFreezeTicks(), 30));
            }
            int paidSeconds = session.paidSeconds();
            if (ticks / 20 > paidSeconds) {
                ItemStack chest = player.getInventory().getChestplate();
                context.durability().damage(
                        player, EquipmentSlot.CHEST, chest, 15);
                paidSeconds++;
            }
            winter.put(entry.getKey(), new WinterSession(
                    session.world(), ticks, paidSeconds));
        }
    }

    private void stopWinter(Player player) {
        WinterSession session = winter.remove(player.getUniqueId());
        if (session == null) {
            return;
        }
        double seconds = session.ticks() / 20.0D;
        double minimum = context.settings().get()
                .winterMinimumCooldown().toMillis() / 1_000.0D;
        double maximum = context.settings().get()
                .winterMaximumCooldown().toMillis() / 1_000.0D;
        double cooldown = Math.min(maximum, minimum + 1.5D * seconds);
        context.cooldowns().tryStart(
                player.getUniqueId(), SpecialItemId.WINTERS_WRATH,
                "storm", Duration.ofMillis(Math.round(cooldown * 1_000.0D)));
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        clear(event.getEntity());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clear(event.getPlayer());
    }

    private void clear(Player player) {
        bullCharges.remove(player.getUniqueId());
        stopWinter(player);
    }

    public void clearMatch() {
        bullCharges.clear();
        for (UUID playerId : new ArrayList<>(winter.keySet())) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
                stopWinter(player);
            }
        }
        winter.clear();
    }

    @Override
    public void close() {
        task.cancel();
        clearMatch();
    }

    private record WinterSession(UUID world, int ticks, int paidSeconds) {
    }
}
