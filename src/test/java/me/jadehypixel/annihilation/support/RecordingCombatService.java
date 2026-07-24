package me.jadehypixel.annihilation.support;

import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.CombatService;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class RecordingCombatService implements CombatService {
    private final List<Hit> hits = new ArrayList<>();

    @Override
    public void damage(Player attacker, Entity target, ClassDamage damage) {
        hits.add(new Hit(
                Objects.requireNonNull(attacker, "attacker").getUniqueId(),
                Objects.requireNonNull(target, "target").getUniqueId(),
                Objects.requireNonNull(damage, "damage")));
    }

    @Override
    public boolean isCombatTagged(Player player) {
        Objects.requireNonNull(player, "player");
        return false;
    }

    public List<Hit> hits() {
        return List.copyOf(hits);
    }

    public void clear() {
        hits.clear();
    }

    public record Hit(UUID attackerId, UUID targetId, ClassDamage damage) {
        public Hit {
            Objects.requireNonNull(attackerId, "attackerId");
            Objects.requireNonNull(targetId, "targetId");
            Objects.requireNonNull(damage, "damage");
        }
    }
}
