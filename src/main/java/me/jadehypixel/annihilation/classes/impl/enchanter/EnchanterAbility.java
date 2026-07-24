package me.jadehypixel.annihilation.classes.impl.enchanter;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.combat.FinalDamageScaler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class EnchanterAbility implements Listener {
    private static final String INTENSIFIER_COOLDOWN_ID = "intensifier";

    private final ClassEnvironment environment;
    private final EnchanterSettings settings;
    private final ClassItemId intensifierId;
    private final Map<UUID, AuraSession> activeAuras = new LinkedHashMap<>();

    EnchanterAbility(
            ClassEnvironment environment,
            EnchanterSettings settings,
            ClassItemId intensifierId
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.intensifierId = Objects.requireNonNull(intensifierId, "intensifierId");
        environment.scheduler().runRepeating(
                settings.particlePeriodTicks(),
                settings.particlePeriodTicks(),
                this::showAuraParticles);
    }

    double resourceExperienceMultiplier(Player recipient) {
        Player checkedRecipient = Objects.requireNonNull(recipient, "recipient");
        double multiplier = environment.activeClassGuard().isActive(
                checkedRecipient, OfficialClassIds.ENCHANTER)
                ? settings.selfExperienceMultiplier()
                : 1.0D;
        if (hasAlliedAura(checkedRecipient)) {
            multiplier *= settings.allyExperienceMultiplier();
        }
        return multiplier;
    }

    boolean activate(Player player) {
        Player checkedPlayer = Objects.requireNonNull(player, "player");
        if (!environment.activeClassGuard().isActive(
                checkedPlayer, OfficialClassIds.ENCHANTER)) {
            return false;
        }
        CooldownKey key = intensifierCooldown(checkedPlayer.getUniqueId());
        if (!environment.cooldowns().isReady(key)) {
            environment.cooldownDisplay().show(
                    checkedPlayer,
                    "Intensifier",
                    environment.cooldowns().remaining(key));
            return false;
        }

        endAura(checkedPlayer.getUniqueId());
        ScheduledTask expiry = environment.scheduler().runLater(
                durationTicks(settings.intensifierDuration()),
                () -> activeAuras.remove(checkedPlayer.getUniqueId()));
        activeAuras.put(checkedPlayer.getUniqueId(), new AuraSession(expiry));
        environment.cooldowns().start(key, settings.intensifierCooldown());
        checkedPlayer.sendActionBar(Component.text(
                "Intensifier active for "
                        + readableSeconds(settings.intensifierDuration()) + ".",
                NamedTextColor.AQUA));
        checkedPlayer.playSound(
                checkedPlayer.getLocation(),
                Sound.BLOCK_ENCHANTMENT_TABLE_USE,
                1.0F,
                1.2F);
        return true;
    }

    void onUnequip(UUID playerId) {
        endAura(Objects.requireNonNull(playerId, "playerId"));
    }

    void onRoundEnd() {
        for (AuraSession session : List.copyOf(activeAuras.values())) {
            session.expiry().cancel();
        }
        activeAuras.clear();
        environment.cooldowns().clear(OfficialClassIds.ENCHANTER);
    }

    int activeAuraCount() {
        return activeAuras.size();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onIntensifier(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || !environment.itemTagger().is(event.getItem(), intensifierId)) {
            return;
        }
        event.setCancelled(true);
        activate(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || !environment.activeClassGuard().isActive(
                player, OfficialClassIds.ENCHANTER)
                || event.getDamageSource().getDamageType() == DamageType.GENERIC_KILL) {
            return;
        }
        double originalFinalDamage = event.getFinalDamage();
        EnchanterRules.ShieldResult shield = EnchanterRules.shield(
                player.getHealth(),
                originalFinalDamage,
                player.getLevel(),
                settings.shieldHealthThreshold(),
                settings.shieldHealthPerLevel(),
                settings.maximumShieldLevelsPerDamage());
        if (shield.consumedLevels() == 0) {
            return;
        }

        player.setLevel(player.getLevel() - shield.consumedLevels());
        FinalDamageScaler.multiply(
                event, shield.finalDamage() / originalFinalDamage);
        player.sendActionBar(Component.text(
                "XP shield absorbed " + readableHealth(shield.protectedDamage())
                        + " damage (-" + shield.consumedLevels() + " levels).",
                NamedTextColor.YELLOW));
        player.playSound(
                player.getLocation(),
                Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                0.6F,
                0.7F);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent event) {
        Player player = event.getEnchanter();
        if (!environment.activeClassGuard().isActive(
                player, OfficialClassIds.ENCHANTER)) {
            return;
        }
        List<Enchantment> eligible = new ArrayList<>();
        event.getEnchantsToAdd().forEach((enchantment, level) -> {
            if (level > 0 && level < enchantment.getMaxLevel()) {
                eligible.add(enchantment);
            }
        });
        if (eligible.isEmpty()
                || !environment.random().roll(settings.enchantUpgradeChance())) {
            return;
        }
        eligible.sort(Comparator.comparing(enchantment ->
                enchantment.getKey().toString()));
        Enchantment selected = eligible.get(environment.random().betweenInclusive(
                0, eligible.size() - 1));
        event.getEnchantsToAdd().computeIfPresent(selected, (ignored, level) -> level + 1);
        player.sendMessage(Component.text(
                "Your mastery strengthened " + readableEnchantment(selected) + ".",
                NamedTextColor.LIGHT_PURPLE));
        player.playSound(
                player.getLocation(),
                Sound.BLOCK_ENCHANTMENT_TABLE_USE,
                1.0F,
                1.4F);
    }

    private boolean hasAlliedAura(Player recipient) {
        UUID recipientId = recipient.getUniqueId();
        for (UUID ownerId : List.copyOf(activeAuras.keySet())) {
            if (ownerId.equals(recipientId)) {
                continue;
            }
            Player owner = environment.plugin().getServer().getPlayer(ownerId);
            if (owner != null
                    && environment.activeClassGuard().isActive(
                    owner, OfficialClassIds.ENCHANTER)
                    && environment.teams().areAllies(ownerId, recipientId)
                    && EnchanterRules.isWithinAura(
                    owner.getLocation(), recipient.getLocation(), settings.intensifierRadius())) {
                return true;
            }
        }
        return false;
    }

    private void showAuraParticles() {
        for (UUID ownerId : List.copyOf(activeAuras.keySet())) {
            Player owner = environment.plugin().getServer().getPlayer(ownerId);
            if (owner == null || !environment.activeClassGuard().isActive(
                    owner, OfficialClassIds.ENCHANTER)) {
                endAura(ownerId);
                continue;
            }
            for (Player recipient : environment.plugin().getServer().getOnlinePlayers()) {
                if (recipient.getUniqueId().equals(ownerId)
                        || !environment.teams().areAllies(
                        ownerId, recipient.getUniqueId())
                        || !EnchanterRules.isWithinAura(
                        owner.getLocation(), recipient.getLocation(),
                        settings.intensifierRadius())) {
                    continue;
                }
                showParticles(recipient, recipient);
                showParticles(owner, recipient);
            }
        }
    }

    private void showParticles(Player viewer, Player target) {
        viewer.spawnParticle(
                Particle.ENCHANT,
                target.getLocation().add(0.0D, 1.0D, 0.0D),
                settings.particleCount(),
                0.35D,
                0.5D,
                0.35D,
                0.0D);
    }

    private void endAura(UUID ownerId) {
        AuraSession removed = activeAuras.remove(ownerId);
        if (removed != null) {
            removed.expiry().cancel();
        }
    }

    private static CooldownKey intensifierCooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.ENCHANTER,
                INTENSIFIER_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static long durationTicks(java.time.Duration duration) {
        return Math.max(1L, (duration.toMillis() + 49L) / 50L);
    }

    private static String readableEnchantment(Enchantment enchantment) {
        String[] words = enchantment.getKey().getKey().split("_");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (!result.isEmpty()) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    private static String readableHealth(double health) {
        return health == Math.rint(health)
                ? Long.toString(Math.round(health))
                : "%.1f".formatted(health);
    }

    private static String readableSeconds(java.time.Duration duration) {
        double seconds = duration.toMillis() / 1000.0D;
        return seconds == Math.rint(seconds)
                ? Math.round(seconds) + " seconds"
                : "%.1f seconds".formatted(seconds);
    }

    private record AuraSession(ScheduledTask expiry) {
        private AuraSession {
            Objects.requireNonNull(expiry, "expiry");
        }
    }
}
