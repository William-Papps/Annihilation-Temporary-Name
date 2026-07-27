package me.jadehypixel.annihilation.boss;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Ageable;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;
import java.util.UUID;

/** Isolated placeholder entity creation seam for future custom boss AI. */
public final class BossFactory {
    private final NamespacedKey markerKey;
    private final NamespacedKey typeKey;
    private final NamespacedKey matchKey;
    private final NamespacedKey encounterKey;

    public BossFactory(
            NamespacedKey markerKey,
            NamespacedKey typeKey,
            NamespacedKey matchKey,
            NamespacedKey encounterKey
    ) {
        this.markerKey = Objects.requireNonNull(markerKey, "markerKey");
        this.typeKey = Objects.requireNonNull(typeKey, "typeKey");
        this.matchKey = Objects.requireNonNull(matchKey, "matchKey");
        this.encounterKey = Objects.requireNonNull(encounterKey, "encounterKey");
    }

    public LivingEntity spawn(
            BossDefinition definition,
            Location location,
            String matchId,
            UUID encounterId
    ) {
        if (!(location.getWorld().spawnEntity(location, definition.entityType())
                instanceof LivingEntity boss)) {
            throw new IllegalStateException("Configured boss entity is not living");
        }
        Component name = Component.text(definition.type().displayName(),
                NamedTextColor.LIGHT_PURPLE).decorate(TextDecoration.BOLD);
        boss.customName(name);
        boss.setCustomNameVisible(true);
        boss.setRemoveWhenFarAway(false);
        boss.setPersistent(true);
        boss.setCanPickupItems(false);
        if (boss instanceof Ageable ageable) {
            ageable.setAdult();
        }
        AttributeInstance maxHealth = boss.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(definition.maximumHealth());
            boss.setHealth(definition.maximumHealth());
        }
        boss.getPersistentDataContainer().set(markerKey, PersistentDataType.BYTE, (byte) 1);
        boss.getPersistentDataContainer().set(
                typeKey, PersistentDataType.STRING, definition.type().name());
        boss.getPersistentDataContainer().set(matchKey, PersistentDataType.STRING, matchId);
        boss.getPersistentDataContainer().set(
                encounterKey, PersistentDataType.STRING, encounterId.toString());
        return boss;
    }
}
