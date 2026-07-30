package me.jadehypixel.annihilation.classes;

import me.jadehypixel.annihilation.classes.config.ClassConfigService;
import me.jadehypixel.annihilation.classes.cooldown.CooldownDisplay;
import me.jadehypixel.annihilation.classes.cooldown.CooldownService;
import me.jadehypixel.annihilation.classes.event.ActiveClassGuard;
import me.jadehypixel.annihilation.classes.item.ClassItemFactory;
import me.jadehypixel.annihilation.classes.item.ClassItemTagger;
import me.jadehypixel.annihilation.classes.item.ClassItemReturnService;
import me.jadehypixel.annihilation.classes.menu.ClassMenuService;
import me.jadehypixel.annihilation.classes.random.ChanceRoller;
import me.jadehypixel.annihilation.classes.scheduler.ClassScheduler;
import me.jadehypixel.annihilation.game.GamePhaseState;
import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.FreshSpawnService;
import me.jadehypixel.annihilation.game.NexusCompassService;
import me.jadehypixel.annihilation.combat.CombatService;
import me.jadehypixel.annihilation.nexus.NexusDamageService;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.movement.MovementStatusService;
import me.jadehypixel.annihilation.movement.MovementImmunityService;
import me.jadehypixel.annihilation.movement.MovementLockService;
import me.jadehypixel.annihilation.movement.FallDamageImmunityService;
import me.jadehypixel.annihilation.combat.FireEffectService;
import me.jadehypixel.annihilation.resource.OreRewardService;
import me.jadehypixel.annihilation.resource.LogRewardService;
import me.jadehypixel.annihilation.resource.ResourceExperienceService;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.region.RegionService;
import me.jadehypixel.annihilation.team.TeamService;
import org.bukkit.plugin.Plugin;
import org.bukkit.Location;

import java.util.Optional;
import java.util.UUID;

/**
 * Services available to class listener/ability components.
 */
public interface ClassEnvironment {
    Plugin plugin();

    ClassRegistry registry();

    PlayerClassService players();

    ActiveClassGuard activeClassGuard();

    CooldownService cooldowns();

    CooldownDisplay cooldownDisplay();

    ClassConfigService configs();

    ClassItemTagger itemTagger();

    ClassItemFactory itemFactory();

    ClassItemReturnService itemReturns();

    String gameInstanceId(Location location);

    ClassMenuService menus();

    ClassScheduler scheduler();

    ChanceRoller random();

    GamePhaseState phases();

    default Optional<GamePhase> phase(UUID playerId) {
        return phases().current();
    }

    NexusCompassService nexusCompass();

    OreRewardService oreRewards();

    LogRewardService logRewards();

    ResourceExperienceService resourceExperience();

    NexusDamageService nexusDamage();

    NexusHealthService nexuses();

    AnnihilationXpService xp();

    TeamService teams();

    RegionService regions();

    MovementStatusService movementStatuses();

    MovementImmunityService movementImmunities();

    MovementLockService movementLocks();

    FallDamageImmunityService fallDamageImmunities();

    FreshSpawnService freshSpawns();

    CombatService combat();

    FireEffectService fires();
}
