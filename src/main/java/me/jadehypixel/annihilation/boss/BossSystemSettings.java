package me.jadehypixel.annihilation.boss;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;
import me.jadehypixel.annihilation.map.WorldTemplateInstaller;
import org.bukkit.entity.EntityType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Typed match-scoped boss settings from gameplay.yml. */
public record BossSystemSettings(
        boolean enabled,
        int activationPhase,
        Duration cooldown,
        Duration returnDelay,
        Duration starExpiry,
        Duration stashExpiry,
        Duration portalTeleportCooldown,
        Duration removalRecoveryDelay,
        boolean preventConsecutiveDuplicate,
        String worldName,
        boolean autoCreateTestWorld,
        List<String> enabledPortalIds,
        Map<BossType, BossDefinition> definitions
) {
    public BossSystemSettings {
        if (activationPhase < 1 || activationPhase > 5) {
            throw new IllegalArgumentException("Boss activation phase must be 1-5");
        }
        cooldown = positive(cooldown, "cooldown");
        returnDelay = nonNegative(returnDelay, "returnDelay");
        starExpiry = positive(starExpiry, "starExpiry");
        stashExpiry = positive(stashExpiry, "stashExpiry");
        portalTeleportCooldown = positive(portalTeleportCooldown, "portalTeleportCooldown");
        removalRecoveryDelay = positive(removalRecoveryDelay, "removalRecoveryDelay");
        worldName = WorldTemplateInstaller.validateWorldName(worldName);
        enabledPortalIds = List.copyOf(enabledPortalIds);
        if (enabledPortalIds.size()
                != new java.util.HashSet<>(enabledPortalIds).size()) {
            throw new IllegalArgumentException("Boss portal IDs must be unique");
        }
        definitions = Map.copyOf(definitions);
    }

    public static BossSystemSettings from(ConfigurationSnapshot snapshot) {
        ConfigurationDocument gameplay = Objects.requireNonNull(snapshot, "snapshot")
                .require("gameplay.yml");
        String root = "boss-system.";
        EnumMap<BossType, BossDefinition> definitions = new EnumMap<>(BossType.class);
        for (BossType type : BossType.values()) {
            String path = root + "enabled-bosses." + type.id() + ".";
            EntityType entityType;
            try {
                entityType = EntityType.valueOf(gameplay.text(path + "placeholder-entity")
                        .toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("Invalid boss entity at gameplay.yml:"
                        + path + "placeholder-entity", exception);
            }
            EntityType expected = switch (type) {
                case THE_WITHER -> EntityType.WITHER;
                case CELARIEL, FIRWEN -> EntityType.IRON_GOLEM;
            };
            if (entityType != expected) {
                throw new IllegalArgumentException(type.displayName()
                        + " placeholder entity must be " + expected);
            }
            definitions.put(type, new BossDefinition(
                    type,
                    gameplay.bool(path + "enabled"),
                    gameplay.integer(path + "weight"),
                    entityType,
                    gameplay.decimal(path + "max-health")));
        }
        List<String> portals = new ArrayList<>();
        for (Object portal : gameplay.list(root + "enabled-portal-ids")) {
            if (!(portal instanceof String id) || id.isBlank()) {
                throw new IllegalArgumentException(
                        "Boss portal IDs must be non-blank text");
            }
            portals.add(id.trim().toLowerCase(Locale.ROOT));
        }
        return new BossSystemSettings(
                gameplay.bool(root + "enabled"),
                gameplay.integer(root + "activation-phase"),
                seconds(gameplay, root + "cooldown-seconds"),
                seconds(gameplay, root + "return-delay-seconds"),
                seconds(gameplay, root + "star-despawn-seconds"),
                seconds(gameplay, root + "stash-expiry-seconds"),
                seconds(gameplay, root + "portal-teleport-cooldown-seconds"),
                seconds(gameplay, root + "removal-recovery-seconds"),
                gameplay.bool(root + "prevent-consecutive-duplicate"),
                gameplay.text(root + "boss-world"),
                gameplay.bool(root + "auto-create-test-world"),
                portals,
                definitions);
    }

    public List<BossDefinition> enabledDefinitions() {
        return definitions.values().stream().filter(BossDefinition::enabled).toList();
    }

    private static Duration seconds(ConfigurationDocument document, String path) {
        return Duration.ofMillis(Math.round(document.decimal(path) * 1_000.0D));
    }

    private static Duration positive(Duration duration, String name) {
        if (Objects.requireNonNull(duration, name).isZero() || duration.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return duration;
    }

    private static Duration nonNegative(Duration duration, String name) {
        if (Objects.requireNonNull(duration, name).isNegative()) {
            throw new IllegalArgumentException(name + " cannot be negative");
        }
        return duration;
    }
}
