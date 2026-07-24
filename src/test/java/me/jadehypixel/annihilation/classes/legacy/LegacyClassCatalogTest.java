package me.jadehypixel.annihilation.classes.legacy;

import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.ClassSource;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassLoadout;
import me.jadehypixel.annihilation.classes.unlock.RankOrPurchase;
import me.jadehypixel.annihilation.classes.unlock.RankUnlock;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.impl.miner.MinerClass;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegacyClassCatalogTest {
    @Test
    void exposesOnlyCurrentlySelectableLegacyKitsInTheirExistingOrder() {
        ClassRegistry registry = LegacyClassCatalog.createRegistry();

        assertTrue(registry.isFrozen());
        assertEquals(List.of(
                OfficialClassIds.CIVILIAN,
                OfficialClassIds.WARRIOR,
                OfficialClassIds.MINER,
                OfficialClassIds.SCOUT,
                OfficialClassIds.TRANSPORTER,
                OfficialClassIds.TINKERER
        ), registry.ids());
    }

    @Test
    void metadataUsesOfficialUnlockRequirementsRatherThanLegacyShopPrices() {
        ClassRegistry registry = LegacyClassCatalog.createRegistry();

        RankUnlock warrior = assertInstanceOf(RankUnlock.class,
                registry.require(OfficialClassIds.WARRIOR).metadata().unlockRequirement());
        assertEquals(2_000, warrior.requiredPoints());

        RankOrPurchase scout = assertInstanceOf(RankOrPurchase.class,
                registry.require(OfficialClassIds.SCOUT).metadata().unlockRequirement());
        assertEquals(50_000, scout.requiredPoints());
        assertEquals(15_000, scout.cost());

        XpPurchase transporter = assertInstanceOf(XpPurchase.class,
                registry.require(OfficialClassIds.TRANSPORTER).metadata().unlockRequirement());
        assertEquals(15_000, transporter.cost());
    }

    @Test
    void migratedImplementationsReplaceOnlyTheirLegacyAdapters() {
        CivilianClass civilian = new CivilianClass();
        MinerClass miner = new MinerClass();
        ClassRegistry registry = LegacyClassCatalog.createRegistry(civilian, miner);

        assertEquals(civilian, registry.require(OfficialClassIds.CIVILIAN));
        assertEquals(miner, registry.require(OfficialClassIds.MINER));
        assertInstanceOf(LegacyClassAdapter.class, registry.require(OfficialClassIds.WARRIOR));
        assertEquals(6, registry.size());
    }

    @Test
    void appendsNewFrameworkClassesAfterLegacyEntries() {
        AnnihilationClass archer = new AnnihilationClass() {
            private final ClassMetadata metadata = new ClassMetadata(
                    OfficialClassIds.ARCHER,
                    "Archer",
                    "minecraft:bow",
                    "Test Archer",
                    List.of("Test implementation."),
                    new RankUnlock(500),
                    List.of(ClassSource.of("Official Shotbow Wiki", "https://wiki.shotbow.net/Archer")));

            @Override
            public ClassMetadata metadata() {
                return metadata;
            }

            @Override
            public ClassLoadout loadout() {
                return ClassLoadout.empty(OfficialClassIds.ARCHER);
            }
        };

        ClassRegistry registry = LegacyClassCatalog.createRegistry(archer);

        assertEquals(7, registry.size());
        assertEquals(OfficialClassIds.ARCHER, registry.ids().get(6));
        assertEquals(archer, registry.require(OfficialClassIds.ARCHER));
    }
}
