package me.jadehypixel.annihilation.combat;

import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Damageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Applies class damage through Paper's native damage pipeline.
 */
public final class PaperCombatService implements CombatService {
    @Override
    public void damage(Player attacker, Entity target, ClassDamage damage) {
        damage(attacker, attacker, target, damage);
    }

    @Override
    public void damage(
            Player attacker,
            Entity directSource,
            Entity target,
            ClassDamage damage
    ) {
        Player checkedAttacker = Objects.requireNonNull(attacker, "attacker");
        Entity checkedDirectSource = Objects.requireNonNull(directSource, "directSource");
        Entity checkedTarget = Objects.requireNonNull(target, "target");
        ClassDamage checkedDamage = Objects.requireNonNull(damage, "damage");
        if (checkedDamage.amount() == 0.0D || !(checkedTarget instanceof Damageable damageable)) {
            return;
        }
        if (checkedDamage.canCritical() || checkedDamage.inheritsStrength()) {
            throw new IllegalArgumentException(
                    "PaperCombatService accepts already-resolved class damage only");
        }

        DamageSource.Builder source = DamageSource.builder(damageType(checkedDamage.kind()));
        if (checkedDamage.awardsKillCredit()) {
            source.withCausingEntity(checkedAttacker).withDirectEntity(checkedDirectSource);
        }
        damageable.damage(checkedDamage.amount(), source.build());
    }

    @Override
    public boolean isCombatTagged(Player player) {
        Objects.requireNonNull(player, "player");
        return false;
    }

    static DamageType damageType(DamageKind kind) {
        return switch (Objects.requireNonNull(kind, "kind")) {
            case PHYSICAL -> DamageType.PLAYER_ATTACK;
            case PROJECTILE -> DamageType.MOB_PROJECTILE;
            case EXPLOSION -> DamageType.PLAYER_EXPLOSION;
            case MAGIC -> DamageType.MAGIC;
            case FIRE -> DamageType.ON_FIRE;
            case DROWNING -> DamageType.DROWN;
            case TRUE -> DamageType.GENERIC_KILL;
        };
    }
}
