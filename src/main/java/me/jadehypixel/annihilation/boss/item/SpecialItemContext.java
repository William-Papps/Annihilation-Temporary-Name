package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.CombatService;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.region.RegionService;
import me.jadehypixel.annihilation.team.TeamService;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Shared validation and attribution boundary for all boss-item handlers. */
public record SpecialItemContext(
        Plugin plugin,
        SpecialItemTagger tagger,
        Supplier<BossItemSettings> settings,
        SpecialItemCooldownService cooldowns,
        TeamService teams,
        RegionService regions,
        CombatService combat,
        Predicate<Player> eligible,
        Supplier<String> matchId,
        ItemDurability durability
) {
    public SpecialItemContext {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(tagger, "tagger");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(cooldowns, "cooldowns");
        Objects.requireNonNull(teams, "teams");
        Objects.requireNonNull(regions, "regions");
        Objects.requireNonNull(combat, "combat");
        Objects.requireNonNull(eligible, "eligible");
        Objects.requireNonNull(matchId, "matchId");
        Objects.requireNonNull(durability, "durability");
    }

    public boolean validEnemy(Player attacker, Player target) {
        return attacker != null && target != null
                && attacker.isOnline() && target.isOnline()
                && eligible.test(attacker) && eligible.test(target)
                && teams.areEnemies(attacker.getUniqueId(), target.getUniqueId())
                && !regions.isProtectedFor(attacker.getUniqueId(), target.getLocation())
                && !target.isInvulnerable();
    }

    public void damage(
            Player attacker,
            Entity direct,
            Entity target,
            double amount,
            DamageKind kind
    ) {
        combat.damage(attacker, direct, target,
                new ClassDamage(amount, kind, false, false, true));
    }
}
