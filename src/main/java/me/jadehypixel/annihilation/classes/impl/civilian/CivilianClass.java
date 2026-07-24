package me.jadehypixel.annihilation.classes.impl.civilian;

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
import me.jadehypixel.annihilation.classes.unlock.DefaultUnlock;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Collection;
import java.util.List;

public final class CivilianClass implements AnnihilationClass {
    public static final ClassItemId CRAFT_O_MATIC =
            ClassItemId.of(OfficialClassIds.CIVILIAN, "craft_o_matic");

    private final ClassMetadata metadata = new ClassMetadata(
            OfficialClassIds.CIVILIAN,
            "Civilian",
            "minecraft:crafting_table",
            "Work with stronger utility tools and craft anywhere.",
            List.of(
                    "Spawn with a Wooden Sword and Stone Pickaxe, Axe, and Shovel.",
                    "Carry a Chest and the portable Craft O' Matic."),
            new DefaultUnlock(),
            List.of(ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Civilian"))
    );
    private final ClassLoadout loadout = createLoadout();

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
        return List.of(new CraftOMaticListener(environment));
    }

    private static ClassLoadout createLoadout() {
        ClassLoadout common = CommonLoadoutFactory.create(OfficialClassIds.CIVILIAN);
        ClassLoadout civilianItems = new ClassLoadout(OfficialClassIds.CIVILIAN, List.of(
                inventory("pickaxe", "minecraft:stone_pickaxe", "Stone Pickaxe", 1,
                        ClassItemPolicy.passiveSoulbound()),
                inventory("axe", "minecraft:stone_axe", "Stone Axe", 2,
                        ClassItemPolicy.passiveSoulbound()),
                inventory("shovel", "minecraft:stone_shovel", "Stone Shovel", 3,
                        ClassItemPolicy.passiveSoulbound()),
                inventory("chest", "minecraft:chest", "Chest", 4,
                        ClassItemPolicy.passiveSoulbound()),
                inventory(CRAFT_O_MATIC.itemId(), "minecraft:brick", "Craft O' Matic", 5,
                        ClassItemPolicy.standardSoulbound())
        ));
        return ClassLoadout.overlay(common, civilianItems);
    }

    private static LoadoutEntry inventory(
            String itemId,
            String material,
            String name,
            int slot,
            ClassItemPolicy policy
    ) {
        return new LoadoutEntry(
                ClassItemDefinition.simple(
                        ClassItemId.of(OfficialClassIds.CIVILIAN, itemId),
                        material,
                        1,
                        name,
                        policy),
                new InventoryPosition(slot));
    }

    private static final class CraftOMaticListener implements Listener {
        private final ClassEnvironment environment;

        private CraftOMaticListener(ClassEnvironment environment) {
            this.environment = environment;
        }

        @EventHandler(priority = EventPriority.NORMAL)
        public void onPlayerInteract(PlayerInteractEvent event) {
            if (event.useItemInHand() == Event.Result.DENY
                    || event.getHand() != EquipmentSlot.HAND
                    || (event.getAction() != Action.RIGHT_CLICK_AIR
                    && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                    || !environment.activeClassGuard().isActive(
                    event.getPlayer(), OfficialClassIds.CIVILIAN)
                    || !environment.itemTagger().is(event.getItem(), CRAFT_O_MATIC)) {
                return;
            }

            event.setCancelled(true);
            environment.menus().openPortableCrafting(event.getPlayer());
        }
    }
}
