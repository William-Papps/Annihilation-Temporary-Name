package me.jadehypixel.annihilation.classes.impl.builder;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuilderClassTest {
    @Test
    void exposesCurrentMetadataLoadoutAndOfficialSources() {
        BuilderClass builder = new BuilderClass();

        assertEquals(OfficialClassIds.BUILDER, builder.metadata().id());
        assertEquals("minecraft:bricks", builder.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, builder.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(4),
                builder.loadout().require(BuilderClass.RESOURCE_DROP).defaultPosition());
        assertTrue(builder.loadout().find(BuilderClass.REPLICATION_CACHE).isEmpty());
        assertTrue(builder.loadout().find(BuilderClass.DELAYING_BLOCK).isEmpty());
        assertEquals(10, builder.loadout().entries().size());
        assertTrue(builder.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().endsWith("/Builder")));
        assertTrue(builder.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("431767")));
    }

}
