package me.jadehypixel.annihilation.classes.impl.engineer;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.classes.object.RoundBlockOwnership;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.ExplosionResult;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Falling, landing-fused charges with exact ownership-filtered block destruction. */
final class EngineerBunkerBusterAbility implements Listener {
    private static final String COOLDOWN_ID = "bunker_buster";

    private final ClassEnvironment environment;
    private final EngineerSettings settings;
    private final ClassItemId bunkerBusterId;
    private final RoundBlockOwnership ownership;
    private final EngineerChargeLauncher launcher;
    private final EngineerChargeDefense defense;
    private final Map<UUID, EngineerChargeType> selections = new HashMap<>();
    private final Map<UUID, Charge> charges = new HashMap<>();

    EngineerBunkerBusterAbility(
            ClassEnvironment environment,
            EngineerSettings settings,
            ClassItemId bunkerBusterId,
            RoundBlockOwnership ownership,
            EngineerChargeLauncher launcher,
            EngineerChargeDefense defense
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.bunkerBusterId = Objects.requireNonNull(bunkerBusterId, "bunkerBusterId");
        this.ownership = Objects.requireNonNull(ownership, "ownership");
        this.launcher = Objects.requireNonNull(launcher, "launcher");
        this.defense = Objects.requireNonNull(defense, "defense");
        environment.scheduler().runRepeating(1L, 1L, this::auditCharges);
    }

    EngineerChargeType selection(UUID playerId) {
        return selections.getOrDefault(
                Objects.requireNonNull(playerId, "playerId"),
                EngineerChargeType.DYNAMITE);
    }

    int chargeCount() {
        return charges.size();
    }

    void onUnequip(UUID playerId) {
        selections.remove(Objects.requireNonNull(playerId, "playerId"));
    }

    void onRoundEnd() {
        new ArrayList<>(charges.keySet()).forEach(this::finishCharge);
        selections.clear();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onUse(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (event.getHand() != EquipmentSlot.HAND
                || event.useItemInHand() == Event.Result.DENY
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.ENGINEER)
                || !environment.itemTagger().is(event.getItem(), bunkerBusterId)) {
            return;
        }
        if (action != Action.LEFT_CLICK_AIR
                && action != Action.LEFT_CLICK_BLOCK
                && action != Action.RIGHT_CLICK_AIR
                && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        event.setCancelled(true);
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        Player engineer = event.getPlayer();
        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            openSelectionMenu(engineer);
            return;
        }
        launch(engineer);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof EngineerChargeMenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || !player.getUniqueId().equals(holder.ownerId())
                || event.getRawSlot() >= event.getView().getTopInventory().getSize()) {
            return;
        }
        int[] slots = {2, 4, 6};
        EngineerChargeType[] types = EngineerChargeType.values();
        for (int index = 0; index < slots.length; index++) {
            if (event.getRawSlot() == slots[index]) {
                selections.put(player.getUniqueId(), types[index]);
                player.closeInventory();
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7F, 1.2F);
                player.sendActionBar(Component.text(
                        "Bunker Buster: " + types[index].displayName(), NamedTextColor.GOLD));
                return;
            }
        }
    }

    private void openSelectionMenu(Player player) {
        try {
            Inventory inventory = environment.menus().openChest(
                    player,
                    new EngineerChargeMenuHolder(player.getUniqueId()),
                    9,
                    Component.text("Select Bunker Buster", NamedTextColor.DARK_RED));
            Material[] icons = {Material.FIRE_CHARGE, Material.TNT, Material.END_CRYSTAL};
            int[] slots = {2, 4, 6};
            EngineerChargeType[] types = EngineerChargeType.values();
            for (int index = 0; index < types.length; index++) {
                ItemStack item = new ItemStack(icons[index]);
                ItemMeta meta = item.getItemMeta();
                meta.displayName(Component.text(types[index].displayName(),
                                selection(player.getUniqueId()) == types[index]
                                        ? NamedTextColor.GREEN : NamedTextColor.RED)
                        .decoration(TextDecoration.ITALIC, false));
                item.setItemMeta(meta);
                inventory.setItem(slots[index], item);
            }
        } catch (UnsupportedOperationException unsupportedTestMenu) {
            EngineerChargeType next = selection(player.getUniqueId()).next();
            selections.put(player.getUniqueId(), next);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDefuse(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Charge charge = charges.get(event.getRightClicked().getUniqueId());
        if (charge == null || !environment.teams().areEnemies(
                charge.ownerId, event.getPlayer().getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        Player defuser = event.getPlayer();
        finishCharge(charge.handle.id());
        defuser.sendActionBar(Component.text(
                charge.type.displayName() + " defused.", NamedTextColor.GREEN));
        defuser.getWorld().playSound(
                charge.handle.location(), Sound.BLOCK_FIRE_EXTINGUISH, 0.9F, 1.2F);
        Player owner = Bukkit.getPlayer(charge.ownerId);
        if (owner != null) {
            owner.sendActionBar(Component.text(
                    "Your " + charge.type.displayName() + " was defused.",
                    NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onNativeExplosion(EntityExplodeEvent event) {
        UUID entityId = event.getEntity().getUniqueId();
        if (!charges.containsKey(entityId)) {
            return;
        }
        event.setCancelled(true);
        detonate(entityId);
    }

    private void launch(Player engineer) {
        UUID ownerId = engineer.getUniqueId();
        CooldownKey cooldown = cooldown(ownerId);
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    engineer, "Bunker Buster", environment.cooldowns().remaining(cooldown));
            return;
        }
        TeamId team = environment.teams().teamOf(ownerId).orElse(null);
        if (team == null) {
            engineer.sendActionBar(Component.text(
                    "Join a team before using Bunker Buster.", NamedTextColor.RED));
            return;
        }
        EngineerChargeType type = selection(ownerId);
        EngineerChargeLauncher.ChargeEntity handle = launcher.launch(
                engineer, settings.throwVelocity());
        Charge charge = new Charge(ownerId, team, type, handle);
        if (charges.putIfAbsent(handle.id(), charge) != null) {
            handle.remove();
            throw new IllegalStateException("Charge launcher reused entity UUID " + handle.id());
        }
        environment.cooldowns().start(cooldown, settings.chargeCooldown());
        engineer.sendActionBar(Component.text(
                type.displayName() + " thrown.", NamedTextColor.GOLD));
    }

    private void auditCharges() {
        for (Map.Entry<UUID, Charge> entry : List.copyOf(charges.entrySet())) {
            Charge charge = entry.getValue();
            if (!charge.handle.isValid()) {
                charges.remove(entry.getKey(), charge);
                continue;
            }
            if (!charge.landed) {
                if (!charge.handle.isOnGround()) {
                    continue;
                }
                charge.landed = true;
                charge.fuseTicks = EngineerRules.durationTicks(settings.fuse(charge.type));
                charge.handle.beginFuse(charge.fuseTicks);
                charge.handle.location().getWorld().playSound(
                        charge.handle.location(), Sound.ENTITY_TNT_PRIMED, 1.5F, 1.0F);
            }
            Location location = charge.handle.location();
            boolean highlighted = defense.highlightsEngineerCharge(location, charge.team);
            charge.handle.setGlowing(highlighted);
            if (defense.defusesEngineerCharge(
                    location, charge.team, charge.type == EngineerChargeType.DYNAMITE)) {
                autoDefuse(entry.getKey(), charge);
                continue;
            }
            if (charge.elapsedFuseTicks % settings.fuseParticlePeriodTicks() == 0L) {
                location.getWorld().spawnParticle(
                        Particle.SMOKE,
                        location.clone().add(0.0D, 0.35D, 0.0D),
                        5,
                        0.18D,
                        0.18D,
                        0.18D,
                        0.01D);
            }
            charge.elapsedFuseTicks++;
            if (charge.elapsedFuseTicks >= charge.fuseTicks) {
                detonate(entry.getKey());
            }
        }
    }

    private void autoDefuse(UUID entityId, Charge charge) {
        Location location = charge.handle.location();
        finishCharge(entityId);
        location.getWorld().spawnParticle(
                Particle.ELECTRIC_SPARK, location, 12, 0.25D, 0.25D, 0.25D, 0.02D);
        location.getWorld().playSound(
                location, Sound.BLOCK_FIRE_EXTINGUISH, 1.0F, 0.8F);
        Player owner = Bukkit.getPlayer(charge.ownerId);
        if (owner != null) {
            owner.sendActionBar(Component.text(
                    "An enemy Delaying Block defused your "
                            + charge.type.displayName() + ".",
                    NamedTextColor.RED));
        }
    }

    private void detonate(UUID entityId) {
        Charge charge = charges.remove(entityId);
        if (charge == null) {
            return;
        }
        Location origin = charge.handle.location().clone();
        double radius = settings.radius(charge.type);
        List<Block> eligible = ownership.enemyBlocksWithin(origin, charge.team, radius);
        Set<BlockPosition> eligiblePositions = new HashSet<>();
        eligible.forEach(block -> eligiblePositions.add(BlockPosition.from(block.getLocation())));
        EntityExplodeEvent explosion = new EntityExplodeEvent(
                charge.handle.entity(),
                origin,
                new ArrayList<>(eligible),
                0.0F,
                ExplosionResult.DESTROY);
        environment.plugin().getServer().getPluginManager().callEvent(explosion);
        if (!explosion.isCancelled()) {
            explosion.blockList().stream()
                    .filter(block -> eligiblePositions.contains(
                            BlockPosition.from(block.getLocation())))
                    .toList()
                    .forEach(block -> block.setType(Material.AIR, false));
            damageEnemies(charge, origin, radius);
        }
        origin.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, origin, 1);
        origin.getWorld().playSound(origin, Sound.ENTITY_GENERIC_EXPLODE, 1.5F, 0.9F);
        charge.handle.remove();
    }

    private void damageEnemies(Charge charge, Location origin, double radius) {
        Player engineer = Bukkit.getPlayer(charge.ownerId);
        if (engineer == null || !engineer.isOnline()
                || settings.playerExplosionDamage() <= 0.0D) {
            return;
        }
        origin.getWorld().getNearbyPlayers(origin, radius).stream()
                .filter(target -> !target.isDead() && target.isOnline())
                .filter(target -> environment.teams().areEnemies(
                        charge.ownerId, target.getUniqueId()))
                .filter(target -> EngineerRules.withinRadius(
                        target.getLocation().distanceSquared(origin), radius))
                .sorted(Comparator.comparing(Player::getUniqueId))
                .forEach(target -> environment.combat().damage(
                        engineer,
                        charge.handle.entity(),
                        target,
                        new ClassDamage(
                                settings.playerExplosionDamage(),
                                DamageKind.EXPLOSION,
                                false,
                                false,
                                true)));
    }

    private void finishCharge(UUID entityId) {
        Charge charge = charges.remove(entityId);
        if (charge != null) {
            charge.handle.remove();
        }
    }

    private static CooldownKey cooldown(UUID ownerId) {
        return new CooldownKey(
                OfficialClassIds.ENGINEER,
                COOLDOWN_ID,
                CooldownScope.PLAYER,
                ownerId.toString());
    }

    private static final class Charge {
        private final UUID ownerId;
        private final TeamId team;
        private final EngineerChargeType type;
        private final EngineerChargeLauncher.ChargeEntity handle;
        private boolean landed;
        private int fuseTicks;
        private long elapsedFuseTicks;

        private Charge(
                UUID ownerId,
                TeamId team,
                EngineerChargeType type,
                EngineerChargeLauncher.ChargeEntity handle
        ) {
            this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
            this.team = Objects.requireNonNull(team, "team");
            this.type = Objects.requireNonNull(type, "type");
            this.handle = Objects.requireNonNull(handle, "handle");
        }
    }
}
