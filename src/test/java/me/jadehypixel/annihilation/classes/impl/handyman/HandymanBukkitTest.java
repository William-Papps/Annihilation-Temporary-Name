package me.jadehypixel.annihilation.classes.impl.handyman;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.nexus.NexusRepairResult;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HandymanBukkitTest {
    private ServerMock server;
    private PlayerMock player;
    private HandymanClass handyman;
    private ClassFramework framework;
    private AtomicInteger nexusHealth;
    private AtomicInteger repairCalls;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        player = server.addPlayer("HandymanTester");
        nexusHealth = new AtomicInteger(75);
        repairCalls = new AtomicInteger();

        for (int phase = 2; phase <= 5; phase++) {
            plugin.getConfig().set(
                    "classes.handyman.repair-chance.phase-" + phase, 1.0D);
        }

        handyman = new HandymanClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(handyman);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(40_000, Set.of(), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> playerId.equals(player.getUniqueId())
                        ? Optional.of(TeamId.RED)
                        : Optional.empty(),
                (recipient, amount, reason) -> {
                },
                (source, team, amount) -> {
                    repairCalls.incrementAndGet();
                    int previous = nexusHealth.getAndAdd(amount);
                    return new NexusRepairResult(previous, previous + amount);
                });
        framework.players().select(player.getUniqueId(), OfficialClassIds.HANDYMAN);
        framework.players().activateSelected(player.getUniqueId());
        framework.loadouts().apply(player, handyman.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesOfficialEfficiencyOneWoodenPickaxe() {
        ItemStack pickaxe = player.getInventory().getItem(1);

        assertEquals(Material.WOODEN_PICKAXE, pickaxe.getType());
        assertEquals(1, pickaxe.getEnchantmentLevel(Enchantment.EFFICIENCY));
        assertEquals(OfficialClassIds.HANDYMAN,
                framework.itemTagger().identify(pickaxe).orElseThrow().classId());
    }

    @Test
    void oneSuccessfulHitMakesOneRepairRollEvenForDoublePhaseFiveDamage() {
        framework.nexusDamage().afterDamage(
                player, TeamId.BLUE, 1, GamePhase.PHASE_2);
        framework.nexusDamage().afterDamage(
                player, TeamId.BLUE, 2, GamePhase.PHASE_5);

        assertEquals(2, repairCalls.get());
        assertEquals(77, nexusHealth.get());
    }

    @Test
    void phaseOneAndOwnNexusContextsCannotRepair() {
        framework.nexusDamage().afterDamage(
                player, TeamId.BLUE, 1, GamePhase.PHASE_1);
        framework.nexusDamage().afterDamage(
                player, TeamId.RED, 1, GamePhase.PHASE_2);

        assertEquals(0, repairCalls.get());
        assertEquals(75, nexusHealth.get());
    }

    @Test
    void onlyTheActiveClassReceivesNexusDamageCallbacks() {
        framework.players().activate(player.getUniqueId(), OfficialClassIds.CIVILIAN);

        framework.nexusDamage().afterDamage(
                player, TeamId.BLUE, 1, GamePhase.PHASE_2);

        assertEquals(0, repairCalls.get());
    }
}
