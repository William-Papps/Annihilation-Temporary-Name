package me.jadehypixel.annihilation.classes.impl.bard;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BardBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock owner;
    private PlayerMock ally;
    private PlayerMock enemy;
    private BardClass bard;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        owner = addPlayer("BardOwner", 0.0D, TeamId.RED);
        ally = addPlayer("BardAlly", 2.0D, TeamId.RED);
        enemy = addPlayer("BardEnemy", 4.0D, TeamId.BLUE);
        bard = new BardClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(bard);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.BARD), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                NexusHealthService.empty());
        framework.players().select(owner.getUniqueId(), OfficialClassIds.BARD);
        framework.players().activateSelected(owner.getUniqueId());
        framework.loadouts().apply(owner, bard.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesCurrentTaggedStarterLoadoutWithoutWoodenShovel() {
        assertEquals(Material.WOODEN_SWORD, owner.getInventory().getItem(0).getType());
        assertEquals(Material.WOODEN_PICKAXE, owner.getInventory().getItem(1).getType());
        assertEquals(Material.WOODEN_AXE, owner.getInventory().getItem(2).getType());
        ItemStack buffbox = owner.getInventory().getItem(3);
        assertEquals(Material.JUKEBOX, buffbox.getType());
        assertEquals(BardClass.BUFFBOX,
                framework.itemTagger().identify(buffbox).orElseThrow());
        assertEquals(1, taggedControllerCount());
        assertEquals(1, recallItemCount());
    }

    @Test
    void friendlySongAppliesThroughSpaceOnlyToAlliesAndWaitsForExpiry() {
        placeBuffbox();
        assertTrue(bard.selectSong(owner, BardSong.INVIGORATE));

        bard.pulseEffects();

        PotionEffect ownerEffect = owner.getPotionEffect(PotionEffectType.REGENERATION);
        PotionEffect allyEffect = ally.getPotionEffect(PotionEffectType.REGENERATION);
        assertNotNull(ownerEffect);
        assertNotNull(allyEffect);
        assertEquals(0, allyEffect.getAmplifier());
        assertEquals(400, allyEffect.getDuration());
        assertFalse(enemy.hasPotionEffect(PotionEffectType.REGENERATION));

        allyEffect = new PotionEffect(PotionEffectType.REGENERATION, 17, 1);
        ally.addPotionEffect(allyEffect);
        bard.pulseEffects();
        assertEquals(1, ally.getPotionEffect(PotionEffectType.REGENERATION).getAmplifier());
        assertEquals(17, ally.getPotionEffect(PotionEffectType.REGENERATION).getDuration());
    }

    @Test
    void hostileSongsUseCurrentOfficialLevelsAndTenSecondDuration() {
        placeBuffbox();
        assertTrue(bard.selectSong(owner, BardSong.INTIMIDATE));
        bard.pulseEffects();

        PotionEffect weakness = enemy.getPotionEffect(PotionEffectType.WEAKNESS);
        assertNotNull(weakness);
        assertEquals(2, weakness.getAmplifier());
        assertEquals(200, weakness.getDuration());
        assertEquals(10.5D,
                bard.weaknessCompensation(enemy.getUniqueId()), 0.000_001D);
        assertFalse(owner.hasPotionEffect(PotionEffectType.WEAKNESS));
        assertFalse(ally.hasPotionEffect(PotionEffectType.WEAKNESS));

        enemy.removePotionEffect(PotionEffectType.WEAKNESS);
        assertEquals(0.0D,
                bard.weaknessCompensation(enemy.getUniqueId()), 0.000_001D);
    }

    @Test
    void globalSwitchCooldownPreventsImmediateSongSpam() {
        placeBuffbox();
        assertTrue(bard.selectSong(owner, BardSong.INVIGORATE));
        assertFalse(bard.selectSong(owner, BardSong.ENLIGHTEN));
        assertEquals(BardSong.INVIGORATE,
                bard.activeSong(owner.getUniqueId()).orElseThrow());
    }

    @Test
    void boxPersistsDeathButRestoresAtRoundEnd() {
        Block box = placeBuffbox();
        assertTrue(bard.selectSong(owner, BardSong.ENLIGHTEN));

        framework.players().deactivate(owner.getUniqueId(), UnequipReason.DEATH);
        assertEquals(Material.JUKEBOX, box.getType());
        assertEquals(1, bard.boxCount());
        framework.endRound();
        assertEquals(Material.AIR, box.getType());
        assertEquals(0, bard.boxCount());
    }

    @Test
    void selectingAnotherClassImmediatelyRestoresTheBuffboxBlock() {
        Block box = placeBuffbox();

        framework.players().select(owner.getUniqueId(), OfficialClassIds.CIVILIAN);

        assertEquals(Material.AIR, box.getType());
        assertEquals(0, bard.boxCount());
        assertEquals(OfficialClassIds.BARD,
                framework.players().active(owner.getUniqueId()).orElseThrow());
    }

    @Test
    void separateRecallItemRestoresBlockAndReturnsThePlaceableBox() {
        Block box = placeBuffbox();
        ItemStack controller = taggedItem(BardClass.RECALL);
        PlayerInteractEvent recall = new PlayerInteractEvent(
                owner,
                Action.RIGHT_CLICK_AIR,
                controller,
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);

        server.getPluginManager().callEvent(recall);

        assertEquals(Material.AIR, box.getType());
        assertEquals(0, bard.boxCount());
        assertEquals(1, taggedControllerCount());
        assertEquals(1, recallItemCount());
        attemptPlaceBuffbox(5);
        assertEquals(0, bard.boxCount());
    }

    @Test
    void teammateCannotBreakButEnemyBreakRemovesWholeObject() {
        Block box = placeBuffbox();

        BlockBreakEvent friendlyBreak = new BlockBreakEvent(box, ally);
        server.getPluginManager().callEvent(friendlyBreak);
        assertTrue(friendlyBreak.isCancelled());
        assertEquals(Material.JUKEBOX, box.getType());
        assertEquals(1, bard.boxCount());

        BlockBreakEvent enemyBreak = new BlockBreakEvent(box, enemy);
        server.getPluginManager().callEvent(enemyBreak);
        assertTrue(enemyBreak.isCancelled());
        assertEquals(Material.AIR, box.getType());
        assertEquals(0, bard.boxCount());
        assertEquals(1, taggedControllerCount());
    }

    @Test
    void regeneratingResourceClosesBoxBeforeResourceReturns() {
        Block box = placeBuffbox();

        bard.onResourceRegeneration(box.getLocation());
        box.setType(Material.IRON_ORE, false);

        assertEquals(Material.IRON_ORE, box.getType());
        assertEquals(0, bard.boxCount());
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 3.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private Block placeBuffbox() {
        Block block = attemptPlaceBuffbox(0);
        assertEquals(1, bard.boxCount());
        assertEquals(0, taggedControllerCount());
        assertEquals(1, recallItemCount());
        return block;
    }

    private Block attemptPlaceBuffbox(int x) {
        Block block = world.getBlockAt(x, 64, 3);
        BlockState replaced = block.getState();
        block.setType(Material.JUKEBOX, false);
        BlockPlaceEvent event = new BlockPlaceEvent(
                block,
                replaced,
                block.getRelative(BlockFace.DOWN),
                taggedController(),
                owner,
                true,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        if (!event.isCancelled()) {
            owner.getInventory().setItem(3, null);
        }
        return block;
    }

    private ItemStack taggedController() {
        return taggedItem(BardClass.BUFFBOX);
    }

    private ItemStack taggedItem(me.jadehypixel.annihilation.classes.item.ClassItemId itemId) {
        return java.util.Arrays.stream(owner.getInventory().getStorageContents())
                .filter(item -> framework.itemTagger().is(item, itemId))
                .findFirst()
                .orElseThrow();
    }

    private int taggedControllerCount() {
        return (int) java.util.Arrays.stream(owner.getInventory().getStorageContents())
                .filter(item -> framework.itemTagger().is(item, BardClass.BUFFBOX))
                .count();
    }

    private int recallItemCount() {
        return (int) java.util.Arrays.stream(owner.getInventory().getStorageContents())
                .filter(item -> framework.itemTagger().is(item, BardClass.RECALL))
                .count();
    }
}
