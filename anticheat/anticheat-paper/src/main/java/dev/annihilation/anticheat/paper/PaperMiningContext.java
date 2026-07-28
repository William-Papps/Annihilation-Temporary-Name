package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.api.AbilityDomain;
import dev.annihilation.anticheat.api.AbilityWindowRequest;
import dev.annihilation.anticheat.api.BlockInteractionModifierRequest;
import dev.annihilation.anticheat.api.InteractionModifierType;
import dev.annihilation.anticheat.api.MiningModifierRequest;
import dev.annihilation.anticheat.api.MiningModifierType;
import dev.annihilation.anticheat.api.TrustedServerAction;
import dev.annihilation.anticheat.common.observation.DigObservation;
import dev.annihilation.anticheat.checks.mining.MiningContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/** Captures Bukkit state on the server thread; packet listeners never touch world state. */
final class PaperMiningContext {
    private PaperMiningContext() { }

    static MiningContext capture(Player player, DigObservation dig, List<TrustedServerAction> actions,
                                 boolean clientOnGround) {
        double fallbackRange = attribute(player, Attribute.BLOCK_INTERACTION_RANGE, 4.5D);
        if (!PaperLifecycleListener.world(player).equals(dig.world())
                || !player.getWorld().isChunkLoaded(dig.x() >> 4, dig.z() >> 4)) {
            return unavailable(fallbackRange, "world-or-chunk-unavailable");
        }
        Block block = player.getWorld().getBlockAt(dig.x(), dig.y(), dig.z());
        List<String> modifiers = new ArrayList<>();
        double multiplier = 1.0D;
        boolean instant = false;
        boolean regeneration = false;
        boolean supported = true;
        for (TrustedServerAction action : actions) {
            if (action instanceof MiningModifierRequest modifier && matches(modifier, dig)) {
                modifiers.add(describe(action));
                switch (modifier.type()) {
                    case SPEED_MULTIPLIER, CUSTOM_TOOL -> multiplier = Math.max(multiplier,
                            modifier.maximumSpeedMultiplier());
                    case INSTANT_BREAK_PERMISSION -> instant = true;
                    case RESOURCE_REGENERATION -> regeneration = true;
                    case PHASE_RULE -> supported = false;
                }
            } else if (action instanceof BlockInteractionModifierRequest modifier && matches(modifier, dig)) {
                modifiers.add(describe(action));
                if (modifier.type() == InteractionModifierType.INSTANT_BREAK_PERMISSION) instant = true;
                else if (modifier.type() == InteractionModifierType.RESOURCE_REGENERATION
                        || modifier.type() == InteractionModifierType.INSTANT_RESET) regeneration = true;
                else if (modifier.type() != InteractionModifierType.MINING_SPEED
                        && modifier.type() != InteractionModifierType.CUSTOM_TOOL) supported = false;
            } else if (action instanceof AbilityWindowRequest window
                    && window.domains().contains(AbilityDomain.BLOCK_INTERACTION)) {
                // A domain-only action lacks exact block bounds, so this observation is ambiguous.
                modifiers.add(describe(action));
                supported = false;
            }
        }
        double progress = Math.max(0.0D, block.getBreakSpeed(player)) * multiplier;
        BoundingBox box = block.getBoundingBox();
        Vector eye = player.getEyeLocation().toVector();
        Vector nearest = new Vector(clamp(eye.getX(), box.getMinX(), box.getMaxX()),
                clamp(eye.getY(), box.getMinY(), box.getMaxY()),
                clamp(eye.getZ(), box.getMinZ(), box.getMaxZ()));
        double distance = eye.distance(nearest);
        boolean occluded = occluded(player, eye, nearest, distance);
        String effects = player.getActivePotionEffects().stream()
                .map(effect -> effect.getType().getKey() + ":" + effect.getAmplifier())
                .sorted().toList().toString();
        String attributes = "blockBreakSpeed=" + attribute(player, Attribute.BLOCK_BREAK_SPEED, Double.NaN)
                + ",miningEfficiency=" + attribute(player, Attribute.MINING_EFFICIENCY, Double.NaN)
                + ",submergedMiningSpeed=" + attribute(player, Attribute.SUBMERGED_MINING_SPEED, Double.NaN)
                + ",blockInteractionRange=" + fallbackRange;
        return new MiningContext(supported, block.getType().name(), block.getBlockData().getAsString(),
                tool(player.getInventory().getItemInMainHand()), progress,
                player.getGameMode() == GameMode.CREATIVE, instant, regeneration, distance,
                fallbackRange, true, occluded, clientOnGround, effects, attributes, modifiers);
    }

    private static boolean occluded(Player player, Vector eye, Vector nearest, double distance) {
        if (distance <= 0.03D) return false;
        Vector direction = nearest.clone().subtract(eye);
        if (direction.lengthSquared() < 1.0E-12D) return false;
        direction.normalize();
        // End before the target collision shape so the target block is never its own occluder.
        var hit = player.getWorld().rayTraceBlocks(player.getEyeLocation(), direction,
                Math.max(0.0D, distance - 0.02D), FluidCollisionMode.NEVER, true);
        return hit != null && hit.getHitBlock() != null;
    }

    private static boolean matches(MiningModifierRequest request, DigObservation dig) {
        return request.world().equals(dig.world()) && request.x() == dig.x()
                && request.y() == dig.y() && request.z() == dig.z();
    }

    private static boolean matches(BlockInteractionModifierRequest request, DigObservation dig) {
        return request.world().equals(dig.world()) && request.x() == dig.x()
                && request.y() == dig.y() && request.z() == dig.z();
    }

    private static String describe(TrustedServerAction action) {
        return action.source().plugin() + ":" + action.source().mechanic() + ":"
                + action.getClass().getSimpleName();
    }

    private static String tool(ItemStack item) {
        List<String> enchantments = item.getEnchantments().entrySet().stream()
                .map(entry -> entry.getKey().getKey() + ":" + entry.getValue())
                .sorted(Comparator.naturalOrder()).toList();
        int damage = item.getItemMeta() instanceof Damageable damageable ? damageable.getDamage() : 0;
        return item.getType().name() + ":damage=" + damage + ":enchants=" + enchantments;
    }

    private static double attribute(Player player, Attribute type, double fallback) {
        var instance = player.getAttribute(type);
        return instance == null ? fallback : instance.getValue();
    }

    private static MiningContext unavailable(double range, String reason) {
        return new MiningContext(false, "UNKNOWN", reason, "UNKNOWN", 0.0D,
                false, false, false, 0.0D, Math.max(0.1D, range), false, false,
                false, "[]", "unavailable", List.of(reason));
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
