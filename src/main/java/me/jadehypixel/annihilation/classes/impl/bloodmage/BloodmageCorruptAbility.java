package me.jadehypixel.annihilation.classes.impl.bloodmage;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class BloodmageCorruptAbility implements Listener {
    private static final String ABILITY_ID = "corrupt";

    private final ClassEnvironment environment;
    private final BloodmageSettings settings;
    private final ClassItemId itemId;
    private final NamespacedKey maximumHealthKey;
    private final Map<UUID, Corruption> corruptions = new HashMap<>();

    BloodmageCorruptAbility(
            ClassEnvironment environment,
            BloodmageSettings settings,
            ClassItemId itemId
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.itemId = Objects.requireNonNull(itemId, "itemId");
        maximumHealthKey = new NamespacedKey(environment.plugin(), "bloodmage_corrupt");
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.useItemInHand() == Event.Result.DENY
                || event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.BLOODMAGE)
                || !environment.itemTagger().is(event.getItem(), itemId)) {
            return;
        }
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        activate(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        clear(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerQuit(PlayerQuitEvent event) {
        clear(event.getPlayer());
    }

    void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(corruptions.keySet())) {
            Player player = environment.plugin().getServer().getPlayer(playerId);
            if (player != null) {
                clear(player);
            } else {
                Corruption corruption = corruptions.remove(playerId);
                cancel(corruption == null ? null : corruption.expiry());
            }
        }
    }

    int activeCount() {
        return corruptions.size();
    }

    private void activate(Player caster) {
        CooldownKey cooldown = cooldown(caster.getUniqueId());
        if (!environment.cooldowns().tryStart(cooldown, settings.corruptCooldown())) {
            environment.cooldownDisplay().show(
                    caster, "Corrupt", environment.cooldowns().remaining(cooldown));
            return;
        }

        int affected = 0;
        for (Player target : caster.getWorld().getNearbyPlayers(
                caster.getLocation(), settings.corruptRadius())) {
            if (!BloodmageRules.isInsideSphere(
                    target.getX(), target.getY(), target.getZ(),
                    caster.getX(), caster.getY(), caster.getZ(),
                    settings.corruptRadius())
                    || !environment.teams().areEnemies(
                    caster.getUniqueId(), target.getUniqueId())
                    || corruptions.containsKey(target.getUniqueId())) {
                continue;
            }
            if (apply(target)) {
                affected++;
            }
        }

        caster.getWorld().spawnParticle(
                Particle.WITCH,
                caster.getLocation().add(0.0D, 1.0D, 0.0D),
                35,
                settings.corruptRadius() * 0.4D,
                0.8D,
                settings.corruptRadius() * 0.4D,
                0.02D);
        caster.playSound(caster.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 0.55F, 1.5F);
        caster.sendActionBar(Component.text(
                affected == 0 ? "Corrupt found no new enemies."
                        : "Corrupted " + affected + (affected == 1 ? " enemy." : " enemies."),
                affected == 0 ? NamedTextColor.GRAY : NamedTextColor.DARK_RED));
    }

    private boolean apply(Player target) {
        AttributeInstance maximumHealth = target.getAttribute(Attribute.MAX_HEALTH);
        if (maximumHealth == null || maximumHealth.getModifier(maximumHealthKey) != null) {
            return false;
        }
        double reduction = Math.min(
                settings.corruptMaximumHealthReduction(),
                Math.max(0.0D, maximumHealth.getValue() - 1.0D));
        if (reduction > 0.0D) {
            maximumHealth.addTransientModifier(new AttributeModifier(
                    maximumHealthKey,
                    -reduction,
                    AttributeModifier.Operation.ADD_NUMBER));
            if (target.getHealth() > maximumHealth.getValue()) {
                target.setHealth(maximumHealth.getValue());
            }
        }
        target.addPotionEffect(new PotionEffect(
                PotionEffectType.WITHER,
                durationTicks(settings.corruptWitherDuration()),
                0,
                false,
                true,
                true));
        UUID targetId = target.getUniqueId();
        ScheduledTask expiry = environment.scheduler().runLater(
                durationTicks(settings.corruptWitherDuration()),
                () -> clear(target));
        corruptions.put(targetId, new Corruption(expiry));
        target.sendActionBar(Component.text(
                "Corrupt reduced your maximum health.", NamedTextColor.DARK_RED));
        return true;
    }

    private void clear(Player player) {
        Corruption corruption = corruptions.remove(player.getUniqueId());
        if (corruption == null) {
            return;
        }
        cancel(corruption.expiry());
        AttributeInstance maximumHealth = player.getAttribute(Attribute.MAX_HEALTH);
        if (maximumHealth != null) {
            maximumHealth.removeModifier(maximumHealthKey);
        }
    }

    private static CooldownKey cooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.BLOODMAGE,
                ABILITY_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static int durationTicks(Duration duration) {
        return Math.toIntExact(Math.max(1L, (duration.toMillis() + 49L) / 50L));
    }

    private static void cancel(ScheduledTask task) {
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private record Corruption(ScheduledTask expiry) {
    }
}
