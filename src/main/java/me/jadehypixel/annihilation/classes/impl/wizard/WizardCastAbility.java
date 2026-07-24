package me.jadehypixel.annihilation.classes.impl.wizard;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.movement.TimedFallDamageImmunityTracker;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

final class WizardCastAbility {
    private static final String GLOBAL_COOLDOWN_ID = "global";

    private final ClassEnvironment environment;
    private final WizardSettings settings;
    private final WizardImpactResolver impacts;
    private final WizardSpellImmunityTracker immunities;
    private final WizardDamageApplicator damageApplicator;
    private final WizardFireBlocks fireBlocks;
    private final TimedFallDamageImmunityTracker fallProtections;

    WizardCastAbility(
            ClassEnvironment environment,
            WizardSettings settings,
            WizardImpactResolver impacts,
            WizardSpellImmunityTracker immunities,
            WizardDamageApplicator damageApplicator
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.impacts = Objects.requireNonNull(impacts, "impacts");
        this.immunities = Objects.requireNonNull(immunities, "immunities");
        this.damageApplicator = Objects.requireNonNull(damageApplicator, "damageApplicator");
        fireBlocks = new WizardFireBlocks(environment);
        fallProtections = new TimedFallDamageImmunityTracker(
                environment.fallDamageImmunities(), environment.scheduler());
    }

    boolean cast(Player caster, WizardSpell spell) {
        Player checkedCaster = Objects.requireNonNull(caster, "caster");
        WizardSpell checkedSpell = Objects.requireNonNull(spell, "spell");
        CooldownKey global = globalCooldown(checkedCaster.getUniqueId());
        if (!environment.cooldowns().isReady(global)) {
            environment.cooldownDisplay().show(
                    checkedCaster, "Spellcasting", environment.cooldowns().remaining(global));
            return false;
        }
        CooldownKey spellKey = spellCooldown(checkedCaster.getUniqueId(), checkedSpell);
        if (!environment.cooldowns().isReady(spellKey)) {
            environment.cooldownDisplay().show(
                    checkedCaster,
                    checkedSpell.displayName(),
                    environment.cooldowns().remaining(spellKey));
            return false;
        }

        Location impact = impacts.resolve(checkedCaster, settings.castRange()).orElse(null);
        if (impact == null || impact.getWorld() == null
                || !impact.getWorld().equals(checkedCaster.getWorld())) {
            checkedCaster.sendActionBar(Component.text(
                    "That spell has no valid impact point.", NamedTextColor.RED));
            return false;
        }

        environment.cooldowns().start(global, settings.globalCooldown());
        environment.cooldowns().start(spellKey, settings.cooldown(checkedSpell));
        int targets = switch (checkedSpell) {
            case INFERNO -> castInferno(checkedCaster, impact);
            case VOID_BOLT -> castVoidBolt(checkedCaster, impact);
            case ARCANE_BOLT -> castArcaneBolt(checkedCaster, impact);
            case GLACIAL_NOVA -> castGlacialNova(checkedCaster, impact);
            case WHIRLWIND -> castWhirlwind(checkedCaster, impact);
        };
        render(checkedCaster, impact, checkedSpell);
        checkedCaster.sendActionBar(Component.text(
                checkedSpell.displayName() + " hit " + targets
                        + (targets == 1 ? " target." : " targets."),
                checkedSpell.color()));
        return true;
    }

    void clearPlayer(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        immunities.clear(checked);
        fallProtections.revoke(checked);
    }

    void clearRound() {
        immunities.clear();
        fallProtections.clear();
        fireBlocks.clear();
    }

    int immunityCount() {
        return immunities.activeCount();
    }

    int fireBlockCount() {
        return fireBlocks.size();
    }

    private int castInferno(Player caster, Location impact) {
        int hit = 0;
        for (Player target : enemyTargets(caster, impact, WizardSpell.INFERNO)) {
            if (!claimDamageSpellHit(target, WizardSpell.INFERNO)) {
                continue;
            }
            environment.fires().ignite(caster, target, settings.infernoBurnDuration());
            fireBlocks.placeAtFeet(target, settings.infernoFireBlockDuration());
            hit++;
        }
        return hit;
    }

    private int castVoidBolt(Player caster, Location impact) {
        int hit = 0;
        for (Player target : enemyTargets(caster, impact, WizardSpell.VOID_BOLT)) {
            if (!claimDamageSpellHit(target, WizardSpell.VOID_BOLT)) {
                continue;
            }
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.WITHER,
                    settings.voidBoltTicks(),
                    settings.voidBoltAmplifier(),
                    false,
                    true,
                    true));
            hit++;
        }
        return hit;
    }

    private int castArcaneBolt(Player caster, Location impact) {
        int hit = 0;
        for (Player target : enemyTargets(caster, impact, WizardSpell.ARCANE_BOLT)) {
            if (!claimDamageSpellHit(target, WizardSpell.ARCANE_BOLT)) {
                continue;
            }
            damageApplicator.apply(environment, caster, target, new ClassDamage(
                    settings.arcaneBoltDamage(),
                    DamageKind.PHYSICAL,
                    false,
                    false,
                    true));
            hit++;
        }
        return hit;
    }

    private int castGlacialNova(Player caster, Location impact) {
        int hit = 0;
        for (Player target : enemyTargets(caster, impact, WizardSpell.GLACIAL_NOVA)) {
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.SLOWNESS,
                    settings.glacialNovaTicks(),
                    settings.glacialSlownessAmplifier(),
                    false,
                    true,
                    true));
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.MINING_FATIGUE,
                    settings.glacialNovaTicks(),
                    settings.glacialMiningFatigueAmplifier(),
                    false,
                    true,
                    true));
            hit++;
        }
        return hit;
    }

    private int castWhirlwind(Player caster, Location impact) {
        int hit = 0;
        for (Player target : enemyTargets(caster, impact, WizardSpell.WHIRLWIND)) {
            launch(target, impact);
            hit++;
        }
        if (WizardRules.isInsideRadius(
                impact, caster.getLocation(), settings.radius(WizardSpell.WHIRLWIND))
                && !environment.movementImmunities().isImmune(caster.getUniqueId())) {
            launch(caster, impact);
            fallProtections.grant(
                    caster.getUniqueId(), settings.whirlwindFallImmunityTicks());
            hit++;
        }
        return hit;
    }

    private List<Player> enemyTargets(
            Player caster,
            Location impact,
            WizardSpell spell
    ) {
        double radius = settings.radius(spell);
        List<Player> targets = new ArrayList<>();
        for (Player target : impact.getWorld().getNearbyPlayers(impact, radius)) {
            if (target.isDead()
                    || target.getUniqueId().equals(caster.getUniqueId())
                    || !WizardRules.isInsideRadius(impact, target.getLocation(), radius)
                    || !WizardRules.targetsEnemy(
                    spell,
                    environment.teams().areEnemies(
                            caster.getUniqueId(), target.getUniqueId()),
                    environment.movementImmunities().isImmune(target.getUniqueId()))) {
                continue;
            }
            targets.add(target);
        }
        targets.sort(Comparator.comparing(Player::getUniqueId));
        return targets;
    }

    private boolean claimDamageSpellHit(Player target, WizardSpell spell) {
        if (!spell.hasSameSpellTargetImmunity()) {
            return true;
        }
        UUID targetId = target.getUniqueId();
        if (immunities.isImmune(targetId, spell)) {
            return false;
        }
        immunities.mark(targetId, spell, settings.sameSpellTargetImmunity());
        return true;
    }

    private void launch(Player target, Location impact) {
        Vector velocity = WizardRules.whirlwindVelocity(
                impact.toVector(),
                target.getLocation().toVector(),
                settings.whirlwindHorizontalVelocity(),
                settings.whirlwindVerticalVelocity());
        target.setFallDistance(0.0F);
        target.setVelocity(velocity);
    }

    private void render(Player caster, Location impact, WizardSpell spell) {
        double radius = settings.radius(spell);
        impact.getWorld().spawnParticle(
                spell.particle(),
                impact,
                Math.max(12, (int) Math.ceil(20.0D * Math.max(1.0D, radius))),
                Math.max(0.15D, radius * 0.45D),
                Math.max(0.15D, radius * 0.30D),
                Math.max(0.15D, radius * 0.45D),
                0.03D);
        Sound sound = switch (spell) {
            case INFERNO -> Sound.ENTITY_BLAZE_SHOOT;
            case VOID_BOLT -> Sound.ENTITY_WITHER_SHOOT;
            case ARCANE_BOLT -> Sound.ENTITY_EVOKER_CAST_SPELL;
            case GLACIAL_NOVA -> Sound.BLOCK_GLASS_BREAK;
            case WHIRLWIND -> Sound.ENTITY_BREEZE_WIND_BURST;
        };
        caster.getWorld().playSound(impact, sound, 0.9F, 1.1F);
        caster.getWorld().spawnParticle(
                Particle.ELECTRIC_SPARK,
                caster.getEyeLocation(),
                8,
                0.1D,
                0.1D,
                0.1D,
                0.02D);
    }

    private static CooldownKey globalCooldown(UUID playerId) {
        return cooldownKey(playerId, GLOBAL_COOLDOWN_ID);
    }

    private static CooldownKey spellCooldown(UUID playerId, WizardSpell spell) {
        return cooldownKey(playerId,
                "spell_" + spell.name().toLowerCase(java.util.Locale.ROOT));
    }

    private static CooldownKey cooldownKey(UUID playerId, String ability) {
        return new CooldownKey(
                OfficialClassIds.WIZARD,
                ability,
                CooldownScope.PLAYER,
                playerId.toString());
    }
}
