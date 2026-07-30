package me.jadehypixel.annihilation.classes.impl.wizard;

import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.ClassSource;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemPolicy;
import me.jadehypixel.annihilation.classes.item.ClassLoadout;
import me.jadehypixel.annihilation.classes.item.CommonLoadoutFactory;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.LoadoutEntry;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class WizardClass implements AnnihilationClass {
    public static final ClassItemId WAND =
            ClassItemId.of(OfficialClassIds.WIZARD, "wand");
    public static final ClassItemId SPELLBOOK =
            ClassItemId.of(OfficialClassIds.WIZARD, "spellbook");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.WIZARD,
            "Wizard",
            "minecraft:stick",
            "Use five instant area spells to control the battlefield.",
            List.of(
                    "Select a spell with the Spellbook or by left-clicking the Wand.",
                    "Right-click the Wand to cast Inferno, Void Bolt, Arcane Bolt, Glacial Nova, or Whirlwind.",
                    "Each spell has its own cooldown and every cast locks all spells for 15 seconds."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of(
                            "Official Shotbow Wiki (current rules, oldid 101041)",
                            "https://wiki.shotbow.net/index.php?title=Wizard&oldid=101041"),
                    ClassSource.of(
                            "Official Ambitious Europium 3.1.0 update and developer patch",
                            "https://shotbow.net/forum/threads/annihilation-update-ambitious-europium-3-1-0.420664/"),
                    ClassSource.of(
                            "Official Weary Xenon 3.2.0 balance update",
                            "https://shotbow.net/forum/threads/annihilation-update-weary-xenon-3-2-0.422302/"),
                    ClassSource.of(
                            "Official consolidated Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/")));
    private final ClassLoadout loadout = createLoadout();
    private final WizardImpactResolver impactResolver;
    private final WizardSpellImmunityTracker immunities;
    private final WizardDamageApplicator damageApplicator;
    private ClassEnvironment environment;
    private WizardCastAbility casts;
    private WizardSpellbookAbility spellbook;

    public WizardClass() {
        this(WizardImpactResolver.paper(), new WizardSpellImmunityTracker(),
                WizardDamageApplicator.paper());
    }

    WizardClass(WizardImpactResolver impactResolver) {
        this(impactResolver, new WizardSpellImmunityTracker(), WizardDamageApplicator.paper());
    }

    WizardClass(
            WizardImpactResolver impactResolver,
            WizardSpellImmunityTracker immunities
    ) {
        this(impactResolver, immunities, WizardDamageApplicator.paper());
    }

    WizardClass(
            WizardImpactResolver impactResolver,
            WizardSpellImmunityTracker immunities,
            WizardDamageApplicator damageApplicator
    ) {
        this.impactResolver = Objects.requireNonNull(impactResolver, "impactResolver");
        this.immunities = Objects.requireNonNull(immunities, "immunities");
        this.damageApplicator = Objects.requireNonNull(damageApplicator, "damageApplicator");
    }

    @Override
    public ClassMetadata metadata() {
        return metadata;
    }

    @Override
    public ClassLoadout loadout() {
        return loadout;
    }

    @Override
    public boolean ownsCooldown(
            ClassItemId itemId,
            String cooldownId,
            java.util.UUID playerId
    ) {
        return AnnihilationClass.super.ownsCooldown(
                itemId, cooldownId, playerId)
                || itemId.equals(WAND)
                && (cooldownId.equals("global")
                || cooldownId.equals("spell_"
                + selectedSpell(playerId).name().toLowerCase(
                        java.util.Locale.ROOT)));
    }

    @Override
    public Collection<? extends Listener> listeners(ClassEnvironment environment) {
        initialize(environment);
        return List.of(spellbook, new WizardLifecycleListener());
    }

    @Override
    public void onEquip(ClassPlayerContext context) {
        spellbook.equip(context.playerId());
    }

    @Override
    public void onUnequip(ClassPlayerContext context, UnequipReason reason) {
        Player player = Bukkit.getPlayer(context.playerId());
        if (player != null) {
            spellbook.unequip(player);
        }
    }

    @Override
    public void onRoundEnd() {
        if (environment == null) {
            return;
        }
        casts.clearRound();
        spellbook.clear();
        environment.cooldowns().clear(OfficialClassIds.WIZARD);
    }

    WizardSpell selectedSpell(java.util.UUID playerId) {
        return spellbook == null ? WizardSpell.INFERNO : spellbook.selected(playerId);
    }

    int immunityCount() {
        return casts == null ? 0 : casts.immunityCount();
    }

    int fireBlockCount() {
        return casts == null ? 0 : casts.fireBlockCount();
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Wizard is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            WizardSettings settings = WizardSettings.from(
                    checked.configs().forClass(OfficialClassIds.WIZARD));
            casts = new WizardCastAbility(
                    checked, settings, impactResolver, immunities, damageApplicator);
            spellbook = new WizardSpellbookAbility(checked, casts, WAND, SPELLBOOK);
        }
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.WIZARD);
        ClassItemPolicy passive = ClassItemPolicy.passiveSoulbound();
        ClassItemDefinition wand = new ClassItemDefinition(
                WAND,
                "minecraft:stick",
                1,
                "Wand",
                List.of("Left-click to change spells.", "Right-click to cast."),
                Map.of("minecraft:unbreaking", 1),
                false,
                Optional.empty(),
                ClassItemPolicy.standardSoulbound());
        ClassItemDefinition book = ClassItemDefinition.simple(
                SPELLBOOK,
                "minecraft:enchanted_book",
                1,
                "Spellbook",
                ClassItemPolicy.standardSoulbound());
        ClassLoadout hotbar = new ClassLoadout(
                OfficialClassIds.WIZARD,
                List.of(
                        new LoadoutEntry(wand, new InventoryPosition(0)),
                        new LoadoutEntry(book, new InventoryPosition(1)),
                        new LoadoutEntry(ClassItemDefinition.simple(
                                ClassItemId.of(OfficialClassIds.WIZARD, "sword"),
                                "minecraft:wooden_sword", 1, "Wooden Sword", passive),
                                new InventoryPosition(2)),
                        new LoadoutEntry(ClassItemDefinition.simple(
                                ClassItemId.of(OfficialClassIds.WIZARD, "pickaxe"),
                                "minecraft:wooden_pickaxe", 1, "Wooden Pickaxe", passive),
                                new InventoryPosition(3)),
                        new LoadoutEntry(ClassItemDefinition.simple(
                                ClassItemId.of(OfficialClassIds.WIZARD, "axe"),
                                "minecraft:wooden_axe", 1, "Wooden Axe", passive),
                                new InventoryPosition(4)),
                        new LoadoutEntry(ClassItemDefinition.simple(
                                ClassItemId.of(OfficialClassIds.WIZARD, "shovel"),
                                "minecraft:wooden_shovel", 1, "Wooden Shovel", passive),
                                new InventoryPosition(5))));
        return ClassLoadout.overlay(common, hotbar);
    }

    private final class WizardLifecycleListener implements Listener {
        @EventHandler(priority = EventPriority.LOWEST)
        public void onDeath(PlayerDeathEvent event) {
            casts.clearPlayer(event.getPlayer().getUniqueId());
        }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onQuit(PlayerQuitEvent event) {
            casts.clearPlayer(event.getPlayer().getUniqueId());
        }
    }
}
