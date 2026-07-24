package me.jadehypixel.annihilation.nexus;

import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * One successful enemy-Nexus block hit. Damage may be two in Phase 5, but this is still one hit.
 */
public record NexusDamageContext(
        Player attacker,
        TeamId targetTeam,
        int damage,
        GamePhase phase
) {
    public NexusDamageContext {
        attacker = Objects.requireNonNull(attacker, "attacker");
        targetTeam = Objects.requireNonNull(targetTeam, "targetTeam");
        if (damage <= 0) {
            throw new IllegalArgumentException("damage must be positive");
        }
        phase = Objects.requireNonNull(phase, "phase");
    }
}
