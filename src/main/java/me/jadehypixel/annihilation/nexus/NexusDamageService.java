package me.jadehypixel.annihilation.nexus;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.PlayerClassService;
import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Routes a successful Nexus hit only to the attacker's active class.
 */
public final class NexusDamageService {
    private final PlayerClassService players;
    private final Map<ClassId, NexusDamageHandler> handlers = new HashMap<>();

    public NexusDamageService(PlayerClassService players) {
        this.players = Objects.requireNonNull(players, "players");
    }

    public void register(ClassId classId, NexusDamageHandler handler) {
        ClassId checkedId = Objects.requireNonNull(classId, "classId");
        NexusDamageHandler previous = handlers.putIfAbsent(
                checkedId, Objects.requireNonNull(handler, "handler"));
        if (previous != null) {
            throw new IllegalArgumentException("Duplicate Nexus damage handler: " + checkedId);
        }
    }

    public void afterDamage(Player attacker, TeamId targetTeam, int damage, GamePhase phase) {
        Player checkedAttacker = Objects.requireNonNull(attacker, "attacker");
        NexusDamageContext context = new NexusDamageContext(
                checkedAttacker, targetTeam, damage, phase);
        NexusDamageHandler handler = players.active(checkedAttacker.getUniqueId())
                .map(handlers::get)
                .orElse(null);
        if (handler != null) {
            handler.afterDamage(context);
        }
    }
}
