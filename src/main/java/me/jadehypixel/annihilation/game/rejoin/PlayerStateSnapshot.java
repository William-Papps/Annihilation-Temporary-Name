package me.jadehypixel.annihilation.game.rejoin;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Exact in-memory player state retained for one match reconnect.
 *
 * <p>All mutable item arrays are cloned at both boundaries so the live player
 * inventory cannot mutate the saved copy.</p>
 */
public final class PlayerStateSnapshot {
    private final ItemStack[] storage;
    private final ItemStack[] armor;
    private final ItemStack offhand;
    private final double health;
    private final double maximumHealth;
    private final double absorption;
    private final int food;
    private final float saturation;
    private final int level;
    private final float experience;
    private final int totalExperience;
    private final int fireTicks;
    private final int freezeTicks;
    private final int heldSlot;
    private final GameMode gameMode;
    private final List<PotionEffect> potionEffects;
    private final SavedLocation location;

    private PlayerStateSnapshot(
            ItemStack[] storage,
            ItemStack[] armor,
            ItemStack offhand,
            double health,
            double maximumHealth,
            double absorption,
            int food,
            float saturation,
            int level,
            float experience,
            int totalExperience,
            int fireTicks,
            int freezeTicks,
            int heldSlot,
            GameMode gameMode,
            Collection<PotionEffect> potionEffects,
            SavedLocation location
    ) {
        this.storage = copyItems(storage);
        this.armor = copyItems(armor);
        this.offhand = cloneItem(offhand);
        this.health = health;
        this.maximumHealth = maximumHealth;
        this.absorption = absorption;
        this.food = food;
        this.saturation = saturation;
        this.level = level;
        this.experience = experience;
        this.totalExperience = totalExperience;
        this.fireTicks = fireTicks;
        this.freezeTicks = freezeTicks;
        this.heldSlot = heldSlot;
        this.gameMode = Objects.requireNonNull(gameMode, "gameMode");
        this.potionEffects = copyEffects(potionEffects);
        this.location = Objects.requireNonNull(location, "location");
    }

    public static PlayerStateSnapshot capture(Player player) {
        Player checked = Objects.requireNonNull(player, "player");
        return new PlayerStateSnapshot(
                checked.getInventory().getStorageContents(),
                checked.getInventory().getArmorContents(),
                checked.getInventory().getItemInOffHand(),
                checked.getHealth(),
                checked.getAttribute(
                        org.bukkit.attribute.Attribute.MAX_HEALTH)
                        .getValue(),
                checked.getAbsorptionAmount(),
                checked.getFoodLevel(),
                checked.getSaturation(),
                checked.getLevel(),
                checked.getExp(),
                checked.getTotalExperience(),
                checked.getFireTicks(),
                checked.getFreezeTicks(),
                checked.getInventory().getHeldItemSlot(),
                checked.getGameMode(),
                checked.getActivePotionEffects(),
                SavedLocation.from(checked.getLocation()));
    }

    public void restore(Player player) {
        Player checked = Objects.requireNonNull(player, "player");
        checked.getActivePotionEffects().forEach(effect ->
                checked.removePotionEffect(effect.getType()));
        checked.getInventory().clear();
        checked.getInventory().setStorageContents(copyItems(storage));
        checked.getInventory().setArmorContents(copyItems(armor));
        checked.getInventory().setItemInOffHand(cloneItem(offhand));
        checked.getInventory().setHeldItemSlot(heldSlot);
        potionEffects.forEach(checked::addPotionEffect);
        checked.setFoodLevel(food);
        checked.setSaturation(saturation);
        checked.setFireTicks(fireTicks);
        checked.setFreezeTicks(Math.max(
                0, Math.min(checked.getMaxFreezeTicks(), freezeTicks)));
        checked.setAbsorptionAmount(Math.max(0.0D, absorption));
        checked.setTotalExperience(Math.max(0, totalExperience));
        checked.setLevel(Math.max(0, level));
        checked.setExp(Math.max(0.0F, Math.min(0.999999F, experience)));
        checked.setGameMode(gameMode);
        double maximumHealth = checked.getAttribute(
                org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
        checked.setHealth(Math.max(
                0.01D, Math.min(maximumHealth, health)));
        checked.updateInventory();
    }

    public SavedLocation location() {
        return location;
    }

    public double health() {
        return health;
    }

    public double maximumHealth() {
        return maximumHealth;
    }

    public ItemStack[] storageContents() {
        return copyItems(storage);
    }

    public ItemStack[] armorContents() {
        return copyItems(armor);
    }

    public ItemStack offhand() {
        return cloneItem(offhand);
    }

    public PlayerStateSnapshot withLocationAndHealth(
            SavedLocation nextLocation,
            double nextHealth
    ) {
        return new PlayerStateSnapshot(
                storage,
                armor,
                offhand,
                Math.max(0.01D, Math.min(maximumHealth, nextHealth)),
                maximumHealth,
                absorption,
                food,
                saturation,
                level,
                experience,
                totalExperience,
                fireTicks,
                freezeTicks,
                heldSlot,
                gameMode,
                potionEffects,
                Objects.requireNonNull(nextLocation, "nextLocation"));
    }

    /** Keeps identity/vitals but permanently removes all carried match items. */
    public PlayerStateSnapshot withoutEquipment() {
        return new PlayerStateSnapshot(
                new ItemStack[storage.length],
                new ItemStack[armor.length],
                null,
                health,
                maximumHealth,
                absorption,
                food,
                saturation,
                level,
                experience,
                totalExperience,
                fireTicks,
                freezeTicks,
                heldSlot,
                gameMode,
                potionEffects,
                location);
    }

    private static ItemStack[] copyItems(ItemStack[] source) {
        ItemStack[] checked = Objects.requireNonNull(
                source, "source").clone();
        for (int index = 0; index < checked.length; index++) {
            checked[index] = cloneItem(checked[index]);
        }
        return checked;
    }

    private static ItemStack cloneItem(ItemStack item) {
        return item == null ? null : item.clone();
    }

    private static List<PotionEffect> copyEffects(
            Collection<PotionEffect> source
    ) {
        List<PotionEffect> copied = new ArrayList<>();
        for (PotionEffect effect : Objects.requireNonNull(source, "source")) {
            copied.add(new PotionEffect(
                    effect.getType(),
                    effect.getDuration(),
                    effect.getAmplifier(),
                    effect.isAmbient(),
                    effect.hasParticles(),
                    effect.hasIcon()));
        }
        return List.copyOf(copied);
    }

    public record SavedLocation(
            String worldId,
            double x,
            double y,
            double z,
            float yaw,
            float pitch
    ) {
        public SavedLocation {
            worldId = requireWorld(worldId);
            if (!Double.isFinite(x)
                    || !Double.isFinite(y)
                    || !Double.isFinite(z)
                    || !Float.isFinite(yaw)
                    || !Float.isFinite(pitch)) {
                throw new IllegalArgumentException(
                        "Saved location coordinates must be finite");
            }
        }

        public static SavedLocation from(Location location) {
            Location checked = Objects.requireNonNull(location, "location");
            if (checked.getWorld() == null) {
                throw new IllegalArgumentException(
                        "Saved location must belong to a world");
            }
            return new SavedLocation(
                    checked.getWorld().getName(),
                    checked.getX(),
                    checked.getY(),
                    checked.getZ(),
                    checked.getYaw(),
                    checked.getPitch());
        }

        private static String requireWorld(String value) {
            String checked = Objects.requireNonNull(
                    value, "worldId").trim();
            if (checked.isEmpty()) {
                throw new IllegalArgumentException(
                        "worldId cannot be blank");
            }
            return checked;
        }
    }
}
