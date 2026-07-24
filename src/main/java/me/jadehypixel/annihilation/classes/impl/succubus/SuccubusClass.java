package me.jadehypixel.annihilation.classes.impl.succubus;

import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.ClassSource;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.ClassItemPolicy;
import me.jadehypixel.annihilation.classes.item.ClassLoadout;
import me.jadehypixel.annihilation.classes.item.CommonLoadoutFactory;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.ItemHand;
import me.jadehypixel.annihilation.classes.item.LoadoutEntry;
import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.ResourceLifetime;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.combat.ArmorPointProvider;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.visibility.HealthDisplaySession;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class SuccubusClass implements AnnihilationClass {
    public static final ClassItemId LIFE_DRAIN =
            ClassItemId.of(OfficialClassIds.SUCCUBUS, "life_drain");
    static final String HEALTH_OBJECTIVE = "anni_succubus_hp";

    private static final String ABILITY_COOLDOWN_ID = "life_drain";

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.SUCCUBUS,
            "Succubus",
            "minecraft:red_dye",
            "End a weakened enemy or suffer their remaining life as true damage.",
            List.of(
                    "See enemy health while Succubus is active.",
                    "Right-click an enemy at 30% health or less to execute and drain them.",
                    "A stronger target deals its remaining health back to you as true damage."),
            new XpPurchase(15_000),
            List.of(
                    ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Succubus"),
                    ClassSource.of(
                            "Official Annihilation update changelog",
                            "https://shotbow.net/forum/threads/annihilation-update-changelog.399721/"),
                    ClassSource.of(
                            "Official Obvious Osmium 2.16.0 update",
                            "https://shotbow.net/forum/threads/annihilation-update-obvious-osmium-2-16-0.415696/")));
    private final ClassLoadout loadout = createLoadout();
    private final ArmorPointProvider armorPoints;
    private ClassEnvironment environment;
    private SuccubusSettings settings;

    public SuccubusClass() {
        this(ArmorPointProvider.paper());
    }

    SuccubusClass(ArmorPointProvider armorPoints) {
        this.armorPoints = Objects.requireNonNull(armorPoints, "armorPoints");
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
    public Collection<? extends Listener> listeners(ClassEnvironment environment) {
        initialize(environment);
        return List.of(new LifeDrainListener());
    }

    @Override
    public void onEquip(ClassPlayerContext context) {
        if (environment == null) {
            throw new IllegalStateException("Succubus listeners must be registered before equip");
        }
        Player viewer = Bukkit.getPlayer(context.playerId());
        if (viewer == null) {
            return;
        }
        HealthDisplaySession healthDisplay = new HealthDisplaySession(
                viewer,
                HEALTH_OBJECTIVE,
                Component.text("\u2665", NamedTextColor.RED));
        ScheduledTask displayTask = environment.scheduler().runRepeating(
                1L,
                settings.healthDisplayRefreshTicks(),
                () -> refreshHealthDisplay(viewer, healthDisplay));
        context.runtime().track(ResourceLifetime.ACTIVE_CLASS, () -> {
            displayTask.cancel();
            healthDisplay.close();
        });
    }

    @Override
    public void onRoundEnd() {
        if (environment != null) {
            environment.cooldowns().clear(OfficialClassIds.SUCCUBUS);
        }
    }

    private void initialize(ClassEnvironment supplied) {
        ClassEnvironment checked = Objects.requireNonNull(supplied, "environment");
        if (environment != null && environment != checked) {
            throw new IllegalStateException("Succubus is already attached to another class environment");
        }
        if (environment == null) {
            environment = checked;
            settings = SuccubusSettings.from(
                    checked.configs().forClass(OfficialClassIds.SUCCUBUS));
        }
    }

    private void refreshHealthDisplay(
            Player viewer,
            HealthDisplaySession healthDisplay
    ) {
        if (!viewer.isOnline()
                || !environment.activeClassGuard().isActive(
                viewer, OfficialClassIds.SUCCUBUS)) {
            return;
        }
        healthDisplay.refresh(
                Bukkit.getOnlinePlayers(),
                target -> target.getWorld().equals(viewer.getWorld())
                        && environment.teams().areEnemies(
                        viewer.getUniqueId(), target.getUniqueId()),
                target -> (int) Math.ceil(target.getHealth()));
    }

    private void activate(Player caster, Player target) {
        CooldownKey cooldown = abilityCooldown(caster.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    caster, "Life Drain", environment.cooldowns().remaining(cooldown));
            return;
        }
        if (!isEligibleTarget(caster, target)) {
            caster.sendActionBar(Component.text(
                    "That player cannot be drained.", NamedTextColor.RED));
            return;
        }

        double targetHealth = target.getHealth();
        double targetMaximum = maximumHealth(target);
        environment.cooldowns().start(cooldown, settings.abilityCooldown());
        if (SuccubusRules.canExecute(
                targetHealth, targetMaximum, settings.executeHealthFraction())) {
            environment.combat().damage(caster, target, new ClassDamage(
                    Double.MAX_VALUE,
                    DamageKind.TRUE,
                    false,
                    false,
                    true));
            if (target.isDead() || target.getHealth() <= 0.0D) {
                caster.setHealth(SuccubusRules.transferredHealth(
                        caster.getHealth(), maximumHealth(caster), targetHealth));
                caster.sendActionBar(Component.text(
                        "Life drained: +" + formatHealth(targetHealth) + " health.",
                        NamedTextColor.GREEN));
            } else {
                caster.sendActionBar(Component.text(
                        "The execute was prevented.", NamedTextColor.RED));
            }
            return;
        }

        environment.combat().damage(caster, caster, new ClassDamage(
                targetHealth,
                DamageKind.TRUE,
                false,
                false,
                false));
        caster.sendActionBar(Component.text(
                "Life Drain failed: " + formatHealth(targetHealth) + " true damage.",
                NamedTextColor.RED));
    }

    private boolean isEligibleTarget(Player caster, Player target) {
        return !caster.equals(target)
                && target.isValid()
                && !target.isDead()
                && target.getHealth() > 0.0D
                && target.getGameMode() != GameMode.SPECTATOR
                && !target.isInvulnerable()
                && environment.teams().areEnemies(
                caster.getUniqueId(), target.getUniqueId())
                && !(target.hasPotionEffect(PotionEffectType.INVISIBILITY)
                && armorPoints.armorPoints(target) <= 0.0D);
    }

    private static double maximumHealth(Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.MAX_HEALTH);
        return attribute == null ? 20.0D : attribute.getValue();
    }

    private static String formatHealth(double health) {
        return health == Math.rint(health)
                ? Integer.toString((int) health)
                : String.format(java.util.Locale.ROOT, "%.1f", health);
    }

    private static CooldownKey abilityCooldown(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.SUCCUBUS,
                ABILITY_COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.SUCCUBUS);
        ClassItemDefinition lifeDrain = ClassItemDefinition.simple(
                LIFE_DRAIN,
                "minecraft:red_dye",
                1,
                "Life Drain",
                new ClassItemPolicy(
                        true,
                        true,
                        true,
                        Set.of(ItemHand.MAIN_HAND, ItemHand.OFF_HAND)));
        return ClassLoadout.overlay(common, new ClassLoadout(
                OfficialClassIds.SUCCUBUS,
                List.of(new LoadoutEntry(lifeDrain, new InventoryPosition(4)))));
    }

    private final class LifeDrainListener implements Listener {
        @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
        public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
            Player caster = event.getPlayer();
            if (!(event.getRightClicked() instanceof Player target)
                    || !environment.activeClassGuard().isActive(
                    caster, OfficialClassIds.SUCCUBUS)
                    || !environment.itemTagger().is(itemIn(caster, event.getHand()), LIFE_DRAIN)) {
                return;
            }
            event.setCancelled(true);
            activate(caster, target);
        }

        private ItemStack itemIn(Player player, EquipmentSlot hand) {
            return hand == EquipmentSlot.OFF_HAND
                    ? player.getInventory().getItemInOffHand()
                    : player.getInventory().getItemInMainHand();
        }
    }
}
