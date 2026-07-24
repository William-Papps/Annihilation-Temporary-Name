package me.jadehypixel.annihilation.classes.impl.wizard;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.combat.ClassDamage;
import org.bukkit.entity.Player;

@FunctionalInterface
interface WizardDamageApplicator {
    void apply(ClassEnvironment environment, Player caster, Player target, ClassDamage damage);

    static WizardDamageApplicator paper() {
        return (environment, caster, target, damage) ->
                environment.combat().damage(caster, target, damage);
    }
}
