package me.jadehypixel.annihilation;

import dev.annihilation.anticheat.api.AnticheatIntegration;
import dev.annihilation.anticheat.api.PlayerContextRequest;
import dev.annihilation.anticheat.api.PlayerKey;

import me.jadehypixel.annihilation.admin.AdminModeService;
import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.legacy.LegacyClassCatalog;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.menu.ClassMenuItemFactory;
import me.jadehypixel.annihilation.classes.item.DropDestroyableClassItems;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.classes.unlock.ClassAccessProvider;
import me.jadehypixel.annihilation.classes.unlock.RankOrPurchase;
import me.jadehypixel.annihilation.classes.unlock.UnlockRequirement;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.impl.archer.ArcherClass;
import me.jadehypixel.annihilation.classes.impl.alchemist.AlchemistClass;
import me.jadehypixel.annihilation.classes.impl.acrobat.AcrobatClass;
import me.jadehypixel.annihilation.classes.impl.lumberjack.LumberjackClass;
import me.jadehypixel.annihilation.classes.impl.pyro.PyroClass;
import me.jadehypixel.annihilation.classes.impl.thor.ThorClass;
import me.jadehypixel.annihilation.classes.impl.berserker.BerserkerClass;
import me.jadehypixel.annihilation.classes.impl.assassin.AssassinClass;
import me.jadehypixel.annihilation.classes.impl.immobilizer.ImmobilizerClass;
import me.jadehypixel.annihilation.classes.impl.swapper.SwapperClass;
import me.jadehypixel.annihilation.classes.impl.succubus.SuccubusClass;
import me.jadehypixel.annihilation.classes.impl.scorpio.ScorpioClass;
import me.jadehypixel.annihilation.classes.impl.vampire.VampireClass;
import me.jadehypixel.annihilation.classes.impl.dasher.DasherClass;
import me.jadehypixel.annihilation.classes.impl.tinkerer.TinkererClass;
import me.jadehypixel.annihilation.classes.impl.transporter.TransporterClass;
import me.jadehypixel.annihilation.classes.impl.bard.BardClass;
import me.jadehypixel.annihilation.classes.impl.builder.BuilderClass;
import me.jadehypixel.annihilation.classes.impl.builder.DelayingBlockFactory;
import me.jadehypixel.annihilation.classes.impl.defender.DefenderClass;
import me.jadehypixel.annihilation.classes.impl.enchanter.EnchanterClass;
import me.jadehypixel.annihilation.classes.impl.engineer.EngineerClass;
import me.jadehypixel.annihilation.classes.impl.bloodmage.BloodmageClass;
import me.jadehypixel.annihilation.classes.impl.farmer.FarmerClass;
import me.jadehypixel.annihilation.classes.impl.handyman.HandymanClass;
import me.jadehypixel.annihilation.classes.impl.healer.HealerClass;
import me.jadehypixel.annihilation.classes.impl.hunter.HunterClass;
import me.jadehypixel.annihilation.classes.impl.mercenary.MercenaryClass;
import me.jadehypixel.annihilation.classes.impl.miner.MinerClass;
import me.jadehypixel.annihilation.classes.impl.neptune.NeptuneClass;
import me.jadehypixel.annihilation.classes.impl.scout.ScoutClass;
import me.jadehypixel.annihilation.classes.impl.spider.SpiderClass;
import me.jadehypixel.annihilation.classes.impl.spy.SpyClass;
import me.jadehypixel.annihilation.classes.impl.riftwalker.RiftWalkerClass;
import me.jadehypixel.annihilation.classes.impl.robinhood.RobinHoodClass;
import me.jadehypixel.annihilation.classes.impl.sniper.SniperClass;
import me.jadehypixel.annihilation.classes.impl.ninja.NinjaClass;
import me.jadehypixel.annihilation.classes.impl.tank.TankClass;
import me.jadehypixel.annihilation.classes.impl.warrior.WarriorClass;
import me.jadehypixel.annihilation.classes.impl.wizard.WizardClass;
import me.jadehypixel.annihilation.config.AnniAdminCommand;
import me.jadehypixel.annihilation.config.ConfigurationManager;
import me.jadehypixel.annihilation.config.ConfigurationReloadResult;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;
import me.jadehypixel.annihilation.config.PluginConfigurationMigrator;
import me.jadehypixel.annihilation.boss.BossAdminCommand;
import me.jadehypixel.annihilation.boss.BossArenaWorldService;
import me.jadehypixel.annihilation.boss.BossLifecycleService;
import me.jadehypixel.annihilation.boss.BossSystemSettings;
import me.jadehypixel.annihilation.boss.item.BossBuffTokenService;
import me.jadehypixel.annihilation.boss.item.BossItemSettings;
import me.jadehypixel.annihilation.boss.item.BossItemRuntime;
import me.jadehypixel.annihilation.boss.item.BossLootCatalogueService;
import me.jadehypixel.annihilation.boss.item.BossShopService;
import me.jadehypixel.annihilation.boss.item.LegendaryDropService;
import me.jadehypixel.annihilation.boss.item.SpecialItemCooldownService;
import me.jadehypixel.annihilation.boss.item.SpecialItemFactory;
import me.jadehypixel.annihilation.boss.item.SpecialItemRegistry;
import me.jadehypixel.annihilation.boss.item.SpecialItemTagger;
import me.jadehypixel.annihilation.boss.item.SpecialItemContext;
import me.jadehypixel.annihilation.boss.item.ItemDurability;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.config.SnapshotClassConfigurationSource;
import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.GlobalGameplaySettings;
import me.jadehypixel.annihilation.game.EnchantingLevelCharge;
import me.jadehypixel.annihilation.game.CropGrowthSettings;
import me.jadehypixel.annihilation.game.NexusTarget;
import me.jadehypixel.annihilation.game.PublicGameReadiness;
import me.jadehypixel.annihilation.game.PlayerMatchCleanupService;
import me.jadehypixel.annihilation.game.WorldEnvironmentPolicy;
import me.jadehypixel.annihilation.game.WorldEnvironmentSettings;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameRewardPolicy;
import me.jadehypixel.annihilation.game.instance.GameStatisticsCategory;
import me.jadehypixel.annihilation.game.instance.GameTaskScope;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.game.hosted.HostedGameCommand;
import me.jadehypixel.annihilation.game.hosted.HostedGameDraftService;
import me.jadehypixel.annihilation.game.hosted.HostedGameService;
import me.jadehypixel.annihilation.game.hosted.HostedGameSettings;
import me.jadehypixel.annihilation.game.hosted.HostedGameRuleService;
import me.jadehypixel.annihilation.game.hosted.HostedMatchRuntimeService;
import me.jadehypixel.annihilation.game.hosted.HostedModifierSettings;
import me.jadehypixel.annihilation.game.modifier.GameModifierEngine;
import me.jadehypixel.annihilation.game.modifier.GameModifierRegistry;
import me.jadehypixel.annihilation.game.stats.GameSessionRecord;
import me.jadehypixel.annihilation.game.stats.GameStatisticsLedger;
import me.jadehypixel.annihilation.game.stats.GameStatisticsYaml;
import me.jadehypixel.annihilation.game.stats.PlayerStatistics;
import me.jadehypixel.annihilation.game.stats.StatsApiPresenter;
import me.jadehypixel.annihilation.game.rejoin.GameRejoinSession;
import me.jadehypixel.annihilation.game.rejoin.PlayerStateSnapshot;
import me.jadehypixel.annihilation.game.rejoin.RejoinLocationResolver;
import me.jadehypixel.annihilation.game.rejoin.RejoinOutcome;
import me.jadehypixel.annihilation.game.routing.GameAbandonmentService;
import me.jadehypixel.annihilation.game.routing.PlayerContext;
import me.jadehypixel.annihilation.game.routing.PlayerRoute;
import me.jadehypixel.annihilation.game.routing.PlayerRoutingService;
import me.jadehypixel.annihilation.game.routing.PublicGameJoinService;
import me.jadehypixel.annihilation.game.routing.PublicGameRoutingSettings;
import me.jadehypixel.annihilation.game.routing.PublicVotingService;
import me.jadehypixel.annihilation.game.routing.SpawnProtectionService;
import me.jadehypixel.annihilation.game.routing.TeamAdmissionPolicy;
import me.jadehypixel.annihilation.game.routing.TeamQueueService;
import me.jadehypixel.annihilation.combat.PlayerDamageSourceResolver;
import me.jadehypixel.annihilation.combat.CombatTagTracker;
import me.jadehypixel.annihilation.combat.logout.CombatLogoutService;
import me.jadehypixel.annihilation.combat.logout.CombatLogoutSettings;
import me.jadehypixel.annihilation.lobby.GameBrowserController;
import me.jadehypixel.annihilation.lobby.GameBrowserDirectory;
import me.jadehypixel.annihilation.lobby.GameBrowserEntry;
import me.jadehypixel.annihilation.lobby.HostedGameControlController;
import me.jadehypixel.annihilation.lobby.HostedKitBanController;
import me.jadehypixel.annihilation.lobby.HostedGameWizardController;
import me.jadehypixel.annihilation.lobby.HostedLobbyItems;
import me.jadehypixel.annihilation.lobby.HostedLobbyProtectionListener;
import me.jadehypixel.annihilation.lobby.LobbyNavigationItems;
import me.jadehypixel.annihilation.lobby.LobbyItemProtectionListener;
import me.jadehypixel.annihilation.lobby.LobbySetupCommand;
import me.jadehypixel.annihilation.lobby.LobbyWorldProtectionListener;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameUiUpdateService;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameStateChange;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameStateChangeType;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiScope;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiSession;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiSessionRegistry;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiType;
import me.jadehypixel.annihilation.nexus.NexusRepairResult;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import me.jadehypixel.annihilation.movement.MovementStatusService;
import me.jadehypixel.annihilation.map.GameWorldManager;
import me.jadehypixel.annihilation.map.GameWorldStateSnapshot;
import me.jadehypixel.annihilation.map.GameInstanceProvisioner;
import me.jadehypixel.annihilation.map.HostedAuxiliaryWorldManager;
import me.jadehypixel.annihilation.map.GameMapDefinition;
import me.jadehypixel.annihilation.map.MapActionRegionPolicy;
import me.jadehypixel.annihilation.map.MapConfigurationSettings;
import me.jadehypixel.annihilation.map.MapBlockPosition;
import me.jadehypixel.annihilation.map.MapPoint;
import me.jadehypixel.annihilation.map.MapTemplateRegistry;
import me.jadehypixel.annihilation.map.setup.MapSetupCommand;
import me.jadehypixel.annihilation.map.workshop.MapWorkshopCommand;
import me.jadehypixel.annihilation.map.workshop.MapWorkshopService;
import me.jadehypixel.annihilation.portal.BossPortalService;
import me.jadehypixel.annihilation.portal.ClassPortalService;
import me.jadehypixel.annihilation.portal.MapFeatureStore;
import me.jadehypixel.annihilation.portal.PortalClassLoadoutService;
import me.jadehypixel.annihilation.portal.PortalWandCommand;
import me.jadehypixel.annihilation.progression.AdminXpCommand;
import me.jadehypixel.annihilation.progression.KitXpCommand;
import me.jadehypixel.annihilation.rank.DefaultRankXpService;
import me.jadehypixel.annihilation.rank.RankAdminCommand;
import me.jadehypixel.annihilation.rank.RankCommand;
import me.jadehypixel.annihilation.rank.RankMatchService;
import me.jadehypixel.annihilation.rank.RankMatchSessionSnapshot;
import me.jadehypixel.annihilation.rank.RankMatchSummaryPresenter;
import me.jadehypixel.annihilation.rank.RankPlayerDirectory;
import me.jadehypixel.annihilation.rank.RankPlayerDirectory.RankPlayer;
import me.jadehypixel.annihilation.rank.RankProgressionListener;
import me.jadehypixel.annihilation.rank.RankProgressionSettings;
import me.jadehypixel.annihilation.rank.RankService;
import me.jadehypixel.annihilation.rank.RankUpPresentationListener;
import me.jadehypixel.annihilation.rank.RankXpService;
import me.jadehypixel.annihilation.rank.RankXpDataField;
import me.jadehypixel.annihilation.presentation.playerlist.PlayerListScope;
import me.jadehypixel.annihilation.presentation.playerlist.PlayerListVisibilityService;
import me.jadehypixel.annihilation.scoreboard.AnnihilationScoreboardService;
import me.jadehypixel.annihilation.scoreboard.BossScoreboardView;
import me.jadehypixel.annihilation.scoreboard.ScoreboardContext;
import me.jadehypixel.annihilation.scoreboard.ScoreboardSettings;
import me.jadehypixel.annihilation.scoreboard.ShotbowSidebarRenderer;
import me.jadehypixel.annihilation.scoreboard.SidebarView;
import me.jadehypixel.annihilation.shop.PhysicalShopService;
import me.jadehypixel.annihilation.shop.ShopCatalog;
import me.jadehypixel.annihilation.shop.ShopInventoryListener;
import me.jadehypixel.annihilation.shop.ShopPersistence;
import me.jadehypixel.annihilation.shop.ShopRewardFactory;
import me.jadehypixel.annihilation.shop.ShopSignListener;
import me.jadehypixel.annihilation.shop.ShopWandCommand;
import me.jadehypixel.annihilation.presentation.MessageService;
import me.jadehypixel.annihilation.presentation.MenuDefinition;
import me.jadehypixel.annihilation.presentation.MenuDefinitionService;
import me.jadehypixel.annihilation.presentation.ServerPresentationSettings;
import me.jadehypixel.annihilation.presentation.ThemeService;
import me.jadehypixel.annihilation.team.TeamId;
import me.jadehypixel.annihilation.team.TeamService;
import me.jadehypixel.annihilation.team.InstanceTeamService;
import me.jadehypixel.annihilation.region.RegionService;
import me.jadehypixel.annihilation.stash.ItemStashService;
import me.jadehypixel.annihilation.stash.StashSourceType;
import me.jadehypixel.annihilation.stash.StashGuiController;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.UUID;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Tag;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.Chunk;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Zombie;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.block.data.BlockData;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

public final class AnnihilationPlugin extends JavaPlugin implements TabExecutor, Listener {
    private static final String RED_TEAM = "annihilation_red";
    private static final String BLUE_TEAM = "annihilation_blue";
    private static final String NEXUS_OBJECTIVE = "annihilation_nexus";
    private static final String PHASE_BAR_ID = "phase";
    private static final String BOSS_BAR_ID = "boss";
    private static final String END_BAR_ID = "ending";
    // Fixed fake-player keys for each sidebar row — never change, only customName()
    // changes
    private static final String[] SIDEBAR_KEYS = {
            "sb_a", "sb_b", "sb_c", "sb_d", "sb_e",
            "sb_f", "sb_g", "sb_h", "sb_i", "sb_j", "sb_k"
    };
    private final GameInstanceManager gameInstances = new GameInstanceManager();
    private final Map<UUID, Map<String, GameWorldStateSnapshot>>
            gameWorldBaselines = new HashMap<>();
    private GameInstance publicGame;
    private BukkitTask countdownTask;
    private BukkitTask endGameCountdownTask;
    private BukkitTask bossTimerTask;
    private BukkitTask phaseTask;
    private BukkitTask fairyArmorTask;
    private BukkitTask anticheatContextTask;
    private BossBar endGameBossBar;
    private BossBar nexusBossBar;
    private BossBar phaseBossBar;
    private final Map<UUID, BossBar> hostedPhaseBossBars =
            new HashMap<>();
    private int countdownSeconds;
    private int bossSpawnSeconds;
    private int phaseSecondsRemaining;
    private UUID activeBossId;
    private boolean bossPortalActive;
    private final Map<UUID, ClassId> selectedClasses = new HashMap<>();
    private final Map<UUID, ClassId> activeClasses = new HashMap<>();
    private final Map<UUID, Integer> playerKitXp = new HashMap<>();
    private GameStatisticsLedger statistics = new GameStatisticsLedger();
    private final StatsApiPresenter statsApiPresenter =
            new StatsApiPresenter();
    private final Map<UUID, String> playerNames = new HashMap<>();
    private final Map<UUID, PlayerExpSnapshot> arenaExpSnapshots = new HashMap<>();
    private final Map<UUID, Set<ClassId>> ownedClasses = new HashMap<>();
    private final Map<UUID, Map<ClassId, Map<Integer, String>>> classLayouts = new HashMap<>();
    private final CombatTagTracker combatTags = new CombatTagTracker();
    private final Set<UUID> pluginKillDeaths = new HashSet<>();
    private final Set<UUID> voluntaryKillDeaths = new HashSet<>();
    private final Map<UUID, Long> thorImmunityUntil = new HashMap<>();
    private final Map<UUID, Long> replenishCooldownUntil = new HashMap<>();
    private final Map<UUID, Long> fairyBlessingCooldownUntil = new HashMap<>();
    private final Map<UUID, Long> fairyReprieveCooldownUntil = new HashMap<>();
    private final Map<UUID, Long> fairyHasteCooldownUntil = new HashMap<>();
    private final Map<UUID, Long> fairyBowTargetImmuneUntil = new HashMap<>();
    private final Map<UUID, String> mapVotes = new HashMap<>();
    private final Map<UUID, KillEffect> selectedKillEffects = new HashMap<>();
    private final Map<UUID, KillSound> selectedKillSounds = new HashMap<>();
    private final Map<UUID, KillMessage> selectedKillMessages = new HashMap<>();
    private final Map<UUID, NexusMessage> selectedNexusMessages = new HashMap<>();
    private final Map<Location, Material> respawningOres = new HashMap<>();
    private final Map<Location, BlockData> roundBlockChanges = new HashMap<>();
    private final Map<Location, BlockData> phaseLockedDiamonds = new HashMap<>();
    private final Map<UUID, Map<Location, BlockData>>
            hostedPhaseLockedDiamonds = new HashMap<>();
    private final Map<UUID, DamageAttribution> damageAttributions = new HashMap<>();
    private final Map<UUID, Map<UUID, DamageContribution>>
            hostedDamageContributions = new HashMap<>();
    private final NamespacedKey kitDefaultItemKey = new NamespacedKey(this, "kit_default_item");
    private final NamespacedKey kitAbilityItemKey = new NamespacedKey(this, "kit_ability_item");
    private final NamespacedKey kitItemIdKey = new NamespacedKey(this, "kit_item_id");
    private final NamespacedKey classMenuIdKey = new NamespacedKey(this, "class_menu_id");
    private final ClassMenuItemFactory classMenuItems = new ClassMenuItemFactory(classMenuIdKey);
    private final NamespacedKey autoSmeltKey = new NamespacedKey(this, "auto_smelt");
    private final NamespacedKey thorLevelKey = new NamespacedKey(this, "thor_level");
    private final NamespacedKey replenishLevelKey = new NamespacedKey(this, "replenish_level");
    private final NamespacedKey bossLootKey = new NamespacedKey(this, "boss_loot_item");
    private final NamespacedKey bossEntityKey = new NamespacedKey(this, "nexus_boss_entity");
    private final NamespacedKey fairyBowProjectileKey = new NamespacedKey(this, "fairy_bow_projectile");
    private final NamespacedKey lobbyItemKey = new NamespacedKey(this, "lobby_item");
    private final NamespacedKey lobbyNavigationActionKey =
            new NamespacedKey(this, "lobby_navigation_action");
    private final NamespacedKey hostedLobbyActionKey =
            new NamespacedKey(this, "hosted_lobby_action");
    private File playerDataFile;
    private YamlConfiguration playerData;
    private File statsApiFile;
    private YamlConfiguration statsApiConfig;
    private HttpServer statsApiServer;
    private String statsApiKey;
    private ClassFramework classFramework;
    private PlayerMatchCleanupService playerMatchCleanup;
    private ConfigurationManager configurationManager;
    private volatile MessageService messageService;
    private volatile ThemeService themeService;
    private volatile MenuDefinitionService menuDefinitionService;
    private volatile ServerPresentationSettings serverPresentationSettings;
    private volatile PublicGameRoutingSettings publicRoutingSettings;
    private volatile HostedGameSettings hostedGameSettings;
    private volatile HostedModifierSettings hostedModifierSettings;
    private LobbyNavigationItems lobbyNavigationItems;
    private HostedLobbyItems hostedLobbyItems;
    private GameBrowserDirectory gameBrowserDirectory;
    private GameBrowserController gameBrowserController;
    private HostedGameWizardController hostedGameWizard;
    private HostedGameControlController hostedGameControls;
    private HostedKitBanController hostedKitBans;
    private HostedGuiSessionRegistry hostedGuiSessions;
    private HostedGameUiUpdateService hostedGuiUpdates;
    private HostedGameDraftService hostedGameDrafts;
    private HostedGameService hostedGames;
    private HostedGameRuleService hostedRules;
    private HostedMatchRuntimeService hostedRuntime;
    private GameModifierEngine hostedModifiers;
    private GameModifierRegistry gameModifierRegistry;
    private volatile ScoreboardSettings scoreboardSettings;
    private AnnihilationScoreboardService scoreboardService;
    private final PlayerRoutingService playerRoutes =
            new PlayerRoutingService(this::playerRouteChanged);
    private PlayerListVisibilityService playerListVisibility;
    private final PublicVotingService publicVoting =
            new PublicVotingService();
    private final SpawnProtectionService spawnProtection =
            new SpawnProtectionService();
    private final MapActionRegionPolicy mapActionRegions =
            new MapActionRegionPolicy();
    private final RejoinLocationResolver rejoinLocations =
            new RejoinLocationResolver();
    private final TeamQueueService teamQueues =
            new TeamQueueService();
    private PublicGameJoinService publicJoins;
    private TeamAdmissionPolicy teamAdmission;
    private GameAbandonmentService abandonment;
    private BukkitTask hostedDraftCleanupTask;
    private boolean processingTeamQueues;
    private boolean runtimeInitialized;
    private GlobalGameplaySettings gameplaySettings;
    private volatile CropGrowthSettings cropGrowthSettings;
    private WorldEnvironmentSettings worldEnvironmentSettings;
    private WorldEnvironmentPolicy worldEnvironmentPolicy;
    private MapConfigurationSettings mapSettings;
    private MapTemplateRegistry mapTemplates;
    private GameWorldManager gameWorlds;
    private HostedAuxiliaryWorldManager hostedLobbyWorlds;
    private HostedAuxiliaryWorldManager hostedBossWorlds;
    private GameInstanceProvisioner gameProvisioner;
    private MapWorkshopService mapWorkshops;
    private String anticheatMatchId = "waiting";
    private RankProgressionSettings rankSettings;
    private RankService rankService;
    private RankXpService rankXpService;
    private RankMatchService rankMatches;
    private RankProgressionListener rankProgressionListener;
    private BossSystemSettings bossSystemSettings;
    private BossItemSettings bossItemSettings;
    private MapFeatureStore mapFeatureStore;
    private MapFeatureStore.Snapshot sourceMapFeatures;
    private MapFeatureStore.Snapshot mapFeatures;
    private ItemStashService itemStash;
    private StashGuiController stashGui;
    private PortalClassLoadoutService portalClassLoadouts;
    private ClassPortalService classPortals;
    private BossPortalService configuredBossPortals;
    private BossLootCatalogueService bossLootCatalogue;
    private BossShopService bossShop;
    private SpecialItemCooldownService bossItemCooldowns;
    private BossItemRuntime bossItemRuntime;
    private BossLifecycleService bossLifecycle;
    private AdminModeService adminModeService;
    private PortalWandCommand portalWands;
    private CombatLogoutService combatLogouts;
    private volatile CombatLogoutSettings combatLogoutSettings;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (PluginConfigurationMigrator.migrate(getConfig())) {
            saveConfig();
            getLogger().info("Updated plugin configuration to version "
                    + PluginConfigurationMigrator.CURRENT_VERSION + ".");
        }
        configurationManager = new ConfigurationManager(
                getDataFolder().toPath(), getClass().getClassLoader(), getLogger());
        ConfigurationReloadResult configurationResult = configurationManager.initialize();
        if (!configurationResult.successful()) {
            getLogger().severe("Annihilation configuration is invalid; plugin startup has been stopped.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        activateConfiguration(configurationManager.active());
        gameplaySettings = GlobalGameplaySettings.from(configurationManager.active());
        worldEnvironmentSettings =
                WorldEnvironmentSettings.from(configurationManager.active());
        mapSettings = MapConfigurationSettings.from(configurationManager.active());
        mapTemplates = MapTemplateRegistry.from(configurationManager.active());
        gameWorlds = new GameWorldManager(this, mapTemplates, this::lobbySpawn);
        gameProvisioner = new GameInstanceProvisioner(gameInstances, gameWorlds);
        bossSystemSettings = BossSystemSettings.from(configurationManager.active());
        bossItemSettings = BossItemSettings.from(configurationManager.active());
        String activeMapFile = configurationManager.active().require("maps.yml")
                .text("maps." + mapSettings.activeMap().id() + ".file");
        mapFeatureStore = new MapFeatureStore(
                getDataFolder().toPath(), activeMapFile, mapSettings.activeMap().id());
        try {
            sourceMapFeatures = mapFeatureStore.load(bossSystemSettings.worldName());
        } catch (RuntimeException exception) {
            getLogger().log(java.util.logging.Level.SEVERE,
                    "Map portal/boss feature metadata is invalid; those systems are blocked.",
                    exception);
            sourceMapFeatures = MapFeatureStore.empty(bossSystemSettings.worldName());
        }
        mapFeatures = sourceMapFeatures;
        itemStash = new ItemStashService(
                getDataFolder().toPath(), bossSystemSettings.stashExpiry(), getLogger());
        itemStash.load();
        rankService = new RankService();
        rankXpService = new DefaultRankXpService(
                rankService,
                event -> getServer().getPluginManager().callEvent(event),
                ignored -> savePlayerData(),
                getLogger(),
                () -> rankSettings.suspiciousAwardThreshold());
        RankMatchSummaryPresenter rankSummaryPresenter = new RankMatchSummaryPresenter();
        rankMatches = new RankMatchService(
                rankXpService,
                getLogger(),
                rankSummaryPresenter::send,
                playerId -> Optional.ofNullable(Bukkit.getPlayer(playerId)).ifPresent(player ->
                        messageService.send(player, "rank.match-cap")));
        if (!mapSettings.activeMap().supportsFourTeamMatch()) {
            getLogger().warning("Map definition '" + mapSettings.activeMap().id()
                    + "' is not ready for four-team matches; missing verified teams: "
                    + mapSettings.activeMap().missingRequiredTeams() + ".");
        }
        BuilderClass builderClass = new BuilderClass();
        TransporterClass transporterClass = new TransporterClass();
        EngineerClass engineerClass = new EngineerClass(
                pluginKillDeaths::contains, builderClass);
        BloodmageClass bloodmageClass = new BloodmageClass(transporterClass);
        MercenaryClass mercenaryClass = new MercenaryClass();
        SpyClass spyClass = new SpyClass(mercenaryClass);
        classFramework = ClassFramework.createWithGameServices(
                this,
                new SnapshotClassConfigurationSource(configurationManager.active()),
                LegacyClassCatalog.createRegistry(
                        new CivilianClass(), new MinerClass(), new ArcherClass(), new WarriorClass(),
                        new HealerClass(), new HandymanClass(), mercenaryClass, new ScoutClass(),
                        new AlchemistClass(), new AcrobatClass(), new LumberjackClass(), new PyroClass(),
                        new ThorClass(), new BerserkerClass(), new AssassinClass(),
                        new ImmobilizerClass(), new SwapperClass(), new SuccubusClass(),
                        new ScorpioClass(), new VampireClass(), new DasherClass(),
                            new TinkererClass(), transporterClass, new BardClass(),
                            new DefenderClass(), new EnchanterClass(), new FarmerClass(),
                            builderClass, new NeptuneClass(), new SpiderClass(),
                            new RiftWalkerClass(), new RobinHoodClass(), new TankClass(),
                            new SniperClass(), new NinjaClass(), new HunterClass(),
                            engineerClass, bloodmageClass, spyClass, new WizardClass()),
                new ClassAccessProvider() {
                    @Override
                    public PlayerClassAccess access(UUID playerId) {
                        return getFrameworkClassAccess(playerId);
                    }

                    @Override
                    public boolean canUse(
                            UUID playerId,
                            ClassMetadata metadata
                    ) {
                        boolean normal = getFrameworkClassAccess(playerId)
                                .canUse(metadata);
                        return gameInstances.findByPlayer(playerId)
                                .map(game -> game.kitRules().permits(
                                        metadata.id(), normal))
                                .orElse(normal);
                    }
                },
                player -> nexusTargetsFor(player.getUniqueId()),
                instanceAwareTeamService(),
                this::giveExperience,
                new NexusHealthService() {
                    @Override
                    public NexusRepairResult repair(Player source, TeamId team, int amount) {
                        return repairFrameworkNexus(source, team, amount);
                    }

                    @Override
                    public Optional<NexusSnapshot> snapshot(TeamId team) {
                        return switch (team) {
                            case RED -> Optional.of(new NexusSnapshot(
                                    TeamId.RED,
                                    redNexusBlock(),
                                    mapLocation(mapSettings.activeMap()
                                            .requireTeam(TeamId.RED).defenderSpawn()),
                                    mapLocation(mapSettings.activeMap()
                                            .requireTeam(TeamId.RED).riftEnemyLanding()),
                                    currentNexusHealth(TeamId.RED),
                                    gameplaySettings.maximumNexusHealth()));
                            case BLUE -> Optional.of(new NexusSnapshot(
                                    TeamId.BLUE,
                                    blueNexusBlock(),
                                    mapLocation(mapSettings.activeMap()
                                            .requireTeam(TeamId.BLUE).defenderSpawn()),
                                    mapLocation(mapSettings.activeMap()
                                            .requireTeam(TeamId.BLUE).riftEnemyLanding()),
                                    currentNexusHealth(TeamId.BLUE),
                                    gameplaySettings.maximumNexusHealth()));
                            case YELLOW, GREEN -> Optional.empty();
                        };
                    }

                    @Override
                    public Optional<NexusSnapshot> snapshot(
                            UUID playerId,
                            TeamId team
                    ) {
                        return frameworkNexusSnapshot(
                                playerId, team);
                    }
                },
                new MovementStatusService() {
                    @Override
                    public boolean isImmobilized(UUID playerId) {
                        return false;
                    }

                    @Override
                    public boolean isMovementImmune(UUID playerId) {
                        Player player = Bukkit.getPlayer(playerId);
                        return player != null
                                && player.getOpenInventory().getTopInventory().getHolder()
                                instanceof KitGuiHolder;
                    }
                },
                new RegionService() {
                    @Override
                    public boolean isInsidePlayableMap(Location location) {
                        return isInsideArenaBounds(location);
                    }

                    @Override
                    public boolean isProtectedFor(UUID playerId, Location location) {
                        return mapActionDecision(location)
                                .map(decision -> !decision.abilityAllowed())
                                .orElse(false);
                    }

                    @Override
                    public boolean isInsideBossArena(Location location) {
                        return bossLifecycle != null && bossLifecycle.containsArena(location);
                    }
                });
        playerMatchCleanup = new PlayerMatchCleanupService(this);
        classFramework.configurePhaseResolver(playerId ->
                gameInstances.findByPlayer(playerId)
                        .flatMap(game -> game.phases().current())
                        .or(() -> classFramework.phases().current()));
        classFramework.configureHeldItemEligibility(player ->
                gameInstances.findByPlayer(player.getUniqueId())
                        .filter(game -> game.lifecycle()
                                == GameLifecycleState.RUNNING)
                        .filter(game -> game.worldId().equals(
                                player.getWorld().getName()))
                        .filter(game -> game.participants().contains(
                                player.getUniqueId()))
                        .filter(game -> !game.spectators().contains(
                                player.getUniqueId()))
                        .filter(game -> game.teams().teamOf(
                                player.getUniqueId()).isPresent())
                        .isPresent());
        classFramework.configureItemReturns(
                (ownerId, item, sourceId, matchId) -> {
                    Player owner = Bukkit.getPlayer(ownerId);
                    if (owner != null && owner.isOnline()
                            && ItemStashService.canFit(
                            owner.getInventory(), item)) {
                        owner.getInventory().addItem(item);
                        return;
                    }
                    itemStash.store(
                            ownerId,
                            item,
                            StashSourceType.CLASS_ITEM,
                            sourceId,
                            matchId,
                            Optional.empty(),
                            Optional.empty());
                });
        classFramework.configureGameInstanceIds(location ->
                gameInstances.findByWorld(
                        Objects.requireNonNull(
                                location.getWorld(),
                                "location.world").getName())
                        .map(game -> game.id().toString())
                        .orElseGet(() -> location.getWorld().getName()));
        getLogger().info("Class framework initialized with "
                + classFramework.registry().size() + " class entries.");
        clearPluginScoreboardTeamEntries(
                Bukkit.getScoreboardManager().getMainScoreboard());
        createPublicGameInstance();
        publicJoins = new PublicGameJoinService(
                gameInstances, publicRoutingSettings);
        abandonment = new GameAbandonmentService(
                publicRoutingSettings.abandonmentGrace(),
                this::scheduleGameAction);
        hostedGameDrafts = new HostedGameDraftService(
                hostedGameSettings.draftExpiry(),
                hostedGameSettings.defaultVisibility(),
                mapId -> mapTemplates.find(mapId)
                        .filter(template -> template.enabled())
                        .isPresent(),
                Clock.systemUTC());
        hostedGames = new HostedGameService(
                hostedGameSettings,
                hostedGameDrafts,
                gameInstances,
                mapTemplates,
                new HostedGameService.Provisioning() {
                    @Override
                    public void create(GameInstance game) {
                        World arena = gameProvisioner.provision(game);
                        captureGameWorldBaseline(game.id(), arena);
                        boolean lobbyCreated = false;
                        try {
                            World staging =
                                    hostedLobbyWorlds.create(game);
                            captureGameWorldBaseline(
                                    game.id(), staging);
                            lobbyCreated = true;
                            if (hostedBossWorlds.sourceAvailable()) {
                                World boss =
                                        hostedBossWorlds.create(game);
                                captureGameWorldBaseline(
                                        game.id(), boss);
                            }
                            registerClassPortals(game);
                        } catch (RuntimeException failure) {
                            if (lobbyCreated) {
                                try {
                                    hostedLobbyWorlds.destroy(game.id());
                                } catch (RuntimeException cleanupFailure) {
                                    failure.addSuppressed(cleanupFailure);
                                }
                            }
                            try {
                                restoreGameWorldBaselines(game.id());
                                gameProvisioner.destroy(game.id());
                            } catch (RuntimeException cleanupFailure) {
                                failure.addSuppressed(cleanupFailure);
                            }
                            throw failure;
                        }
                    }

                    @Override
                    public void destroy(UUID gameId) {
                        destroyHostedInstance(gameId);
                    }
                },
                this::cleanupHostedLobby,
                this::scheduleGameAction,
                playerId -> {
                    Player player = Bukkit.getPlayer(playerId);
                    return player != null && player.isOnline();
                },
                Clock.systemUTC(),
                gameplaySettings.maximumNexusHealth());
        loadPlayerData();
        gameModifierRegistry = GameModifierRegistry.standard(
                hostedModifierSettings);
        hostedModifiers = new GameModifierEngine(
                gameModifierRegistry,
                this::scheduleRepeatingGameAction,
                (game, team, damage) -> hostedRuntime
                        .damageNexusWithoutPlayer(game, team, damage),
                hostedModifierSettings.bleedInterval(),
                hostedModifierSettings.bleedDamage());
        hostedRuntime = new HostedMatchRuntimeService(
                phase -> Duration.ofSeconds(
                        gameplaySettings.phaseDurationSeconds(phase)),
                hostedGameSettings.abandonmentGrace(),
                this::scheduleRepeatingGameAction,
                playerId -> {
                    Player player = Bukkit.getPlayer(playerId);
                    if (player == null || !player.isOnline()) {
                        return false;
                    }
                    return gameInstances.findByPlayer(playerId)
                            .filter(game -> game.lifecycle()
                                    == GameLifecycleState.RUNNING)
                            .filter(game -> isInActiveInstanceWorld(
                                    player, game))
                            .isPresent();
                },
                hostedModifiers,
                statistics,
                new HostedRuntimeEvents(),
                Clock.systemUTC());
        hostedRules = new HostedGameRuleService(
                gameInstances,
                mapTemplates,
                () -> hostedGameSettings,
                gameModifierRegistry,
                classId -> classFramework.registry()
                        .find(classId).isPresent(),
                (playerId, classId) ->
                        classFramework.registry().find(classId)
                                .map(annihilationClass ->
                                        getFrameworkClassAccess(playerId)
                                                .canUse(annihilationClass
                                                        .metadata()))
                                .orElse(false),
                game -> Bukkit.getWorld(game.worldId()) != null,
                hostedRuntime::start,
                Clock.systemUTC());
        teamAdmission = new TeamAdmissionPolicy(
                publicRoutingSettings.teamBalanceEnabled(),
                publicRoutingSettings.maximumTeamSizeDifference());
        restorePersistedClassSelections();
        ensureWorldLoaded(mapSettings.lobbyWorld());
        ensureWorldLoaded(mapSettings.votingWorld());
        applyConfiguredLobbyWorldSpawns();
        BossArenaWorldService bossArenaSources =
                new BossArenaWorldService(this);
        if (bossSystemSettings.autoCreateTestWorld()) {
            bossArenaSources.createOrLoad(
                    bossSystemSettings.worldName());
        } else {
            bossArenaSources.loadIfPresent(
                    bossSystemSettings.worldName());
        }
        hostedLobbyWorlds = new HostedAuxiliaryWorldManager(
                this,
                mapSettings.votingWorld(),
                this::lobbySpawn);
        hostedBossWorlds = new HostedAuxiliaryWorldManager(
                this,
                HostedAuxiliaryWorldManager.WorldRole.BOSS_ARENA,
                bossSystemSettings.worldName(),
                this::lobbySpawn);
        hostedGuiSessions = new HostedGuiSessionRegistry();
        hostedGuiUpdates = new HostedGameUiUpdateService(
                hostedGuiSessions,
                new HostedGameUiUpdateService.TickScheduler() {
                    @Override
                    public void nextTick(Runnable action) {
                        Bukkit.getScheduler().runTask(
                                AnnihilationPlugin.this, action);
                    }

                    @Override
                    public boolean primaryThread() {
                        return Bukkit.isPrimaryThread();
                    }
                },
                Bukkit::getPlayer,
                Clock.systemUTC(),
                getLogger());
        initializeLobbyPresentation();
        hostedDraftCleanupTask = Bukkit.getScheduler().runTaskTimer(
                this,
                () -> {
                    if (hostedGames.expireDrafts() > 0) {
                        hostedGuiUpdates.refreshOpenDrafts();
                    }
                },
                20L * 30L,
                20L * 30L);
        configureWorldRules();
        cleanupLobbyVotingEntities();
        ensureTeam(RED_TEAM, "Red", NamedTextColor.RED);
        ensureTeam(BLUE_TEAM, "Blue", NamedTextColor.BLUE);
        resetNexuses();
        startFairyArmorSync();
        startStatsApi();

        getCommand("join").setExecutor(this);
        getCommand("lobby").setExecutor(this);
        getCommand("games").setExecutor(this);
        getCommand("gamerules").setExecutor(this);
        getCommand("gameadmin").setExecutor(this);
        getCommand("gameadmin").setTabCompleter(this);
        HostedGameCommand hostedGameCommand = new HostedGameCommand(
                hostedGames,
                hostedRules,
                this::openHostedGameEntry,
                hostedGameWizard::open,
                hostedGameControls::open,
                hostedKitBans::open,
                this::findKnownHostedPlayer,
                playerId -> playerNames.getOrDefault(
                        playerId, playerId.toString()),
                value -> Optional.ofNullable(parseClassId(value)),
                this::hostedUiChanged);
        getCommand("hostgame").setExecutor(hostedGameCommand);
        getCommand("hostgame").setTabCompleter(hostedGameCommand);
        getCommand("nexusreset").setExecutor(this);
        getCommand("shop").setExecutor(this);
        getCommand("xp").setExecutor(new KitXpCommand(
                playerId -> playerKitXp.getOrDefault(playerId, 0)));
        RankPlayerDirectory rankDirectory = rankPlayerDirectory();
        RankCommand rankCommand = new RankCommand(rankXpService, rankService, rankDirectory);
        getCommand("rank").setExecutor(rankCommand);
        getCommand("rank").setTabCompleter(rankCommand);
        RankAdminCommand rankAdminCommand = new RankAdminCommand(
                rankXpService, rankDirectory, getLogger());
        getCommand("rankadmin").setExecutor(rankAdminCommand);
        getCommand("rankadmin").setTabCompleter(rankAdminCommand);
        getCommand("givexp").setExecutor(new AdminXpCommand(
                this::findAdminXpRecipient,
                this::addAdminXp));
        getCommand("cosmetics").setExecutor(this);
        getCommand("c").setExecutor(this);
        getCommand("stats").setExecutor(this);
        getCommand("kill").setExecutor(this);
        getCommand("portal").setExecutor(this);
        stashGui = new StashGuiController(this, itemStash);
        getCommand("stash").setExecutor(stashGui);
        SpecialItemRegistry specialItemRegistry = new SpecialItemRegistry();
        SpecialItemTagger specialItemTagger = new SpecialItemTagger(this);
        SpecialItemFactory specialItemFactory = new SpecialItemFactory(
                this, specialItemRegistry, specialItemTagger);
        BossBuffTokenService bossBuffTokens = new BossBuffTokenService(this);
        bossItemCooldowns = new SpecialItemCooldownService(classFramework.cooldowns());
        SpecialItemContext bossItemContext = new SpecialItemContext(
                this,
                specialItemTagger,
                () -> bossItemSettings,
                bossItemCooldowns,
                classFramework.teams(),
                classFramework.regions(),
                classFramework.combat(),
                this::isEligibleBossParticipant,
                () -> anticheatMatchId,
                new ItemDurability());
        bossItemRuntime = new BossItemRuntime(bossItemContext);
        bossShop = new BossShopService(
                specialItemRegistry,
                specialItemFactory,
                bossBuffTokens,
                () -> anticheatMatchId,
                this::isEligibleBossParticipant,
                this::getFrameworkTeam);
        bossLootCatalogue = new BossLootCatalogueService(
                specialItemRegistry, specialItemFactory);
        getCommand("bossloot").setExecutor(bossLootCatalogue);
        getCommand("bossloot").setTabCompleter(bossLootCatalogue);
        LegendaryDropService legendaryDrops = new LegendaryDropService(
                specialItemRegistry, specialItemFactory);
        portalClassLoadouts = new PortalClassLoadoutService(
                classFramework,
                itemStash,
                this::clearClassTransitionState);
        classPortals = new ClassPortalService(
                this,
                playerId -> gameInstances.findByPlayer(playerId)
                        .map(GameInstance::id),
                gameId -> gameInstances.find(gameId)
                        .filter(game -> game.lifecycle()
                                == GameLifecycleState.RUNNING)
                        .isPresent(),
                (gameId, playerId) -> gameInstances.find(gameId)
                        .flatMap(game -> game.teams().teamOf(playerId)),
                (gameId, team) -> gameInstances.find(gameId)
                        .map(game -> teamSpawn(game, team))
                        .orElseGet(this::lobbySpawn),
                this::openKitGui);
        registerClassPortals(publicGame);
        configuredBossPortals = new BossPortalService(
                getLogger(),
                this::isEligibleBossParticipant,
                player -> {
                    if (bossLifecycle != null) {
                        bossLifecycle.enter(player);
                    }
                });
        configuredBossPortals.replaceConfigured(mapFeatures.bossPortals());
        worldEnvironmentPolicy = new WorldEnvironmentPolicy(
                this,
                worldEnvironmentSettings,
                this::lobbySpawn,
                (cause, location) -> switch (cause) {
                    case NETHER_PORTAL ->
                            classPortals.willHandlePortal(location);
                    case END_PORTAL ->
                            configuredBossPortals.containsActive(location);
                    default -> false;
                });
        bossLifecycle = new BossLifecycleService(
                this,
                bossSystemSettings,
                mapFeatures.bossWorld(),
                configuredBossPortals,
                legendaryDrops,
                bossBuffTokens,
                itemStash,
                () -> roundState() == RoundState.RUNNING,
                () -> anticheatMatchId,
                () -> classFramework.phases().current()
                        .map(GamePhase::number).orElse(1),
                this::getFrameworkTeam,
                this::teamSpawn,
                this::lobbySpawn,
                this::eligiblePublicBossBarPlayers,
                event -> PlayerDamageSourceResolver.resolve(
                        event, classFramework.fires()),
                this::updatePublicGameSidebar);
        BossAdminCommand bossAdmin = new BossAdminCommand(
                bossLifecycle, this::reloadBossConfiguration);
        getCommand("bossadmin").setExecutor(bossAdmin);
        getCommand("bossadmin").setTabCompleter(bossAdmin);
        adminModeService = new AdminModeService(this);
        getCommand("adminmode").setExecutor(adminModeService);
        getCommand("adminmode").setTabCompleter(adminModeService);
        mapWorkshops = new MapWorkshopService(
                this, configurationManager, this::lobbySpawn);
        portalWands = new PortalWandCommand(
                this,
                mapFeatureStore,
                mapSettings.activeMap().worldName(),
                bossSystemSettings,
                this::applyMapFeatures,
                mapWorkshops);
        getCommand("portalwand").setExecutor(portalWands);
        getCommand("portalwand").setTabCompleter(portalWands);
        getCommand("bosswand").setExecutor(portalWands);
        getCommand("bosswand").setTabCompleter(portalWands);
        ShopPersistence shopPersistence = new ShopPersistence(this);
        PhysicalShopService physicalShops = new PhysicalShopService(
                ShopCatalog.official(),
                new ShopRewardFactory(Map.of(
                        "delaying-block",
                        ignored -> DelayingBlockFactory.create(
                                classFramework.itemFactory()))),
                this::shopPhaseFor,
                this::isActiveArenaParticipant);
        ShopWandCommand shopWandCommand = new ShopWandCommand(shopPersistence);
        getCommand("shopwand").setExecutor(shopWandCommand);
        getCommand("shopwand").setTabCompleter(shopWandCommand);
        combatLogouts = new CombatLogoutService(
                this,
                gameInstances,
                combatLogoutSettings,
                this::mapForGame,
                event -> PlayerDamageSourceResolver.resolve(
                        event, classFramework.fires()),
                item -> !isLobbyItem(item)
                        && !isKitDefaultItem(item)
                        && !isKitAbilityItem(item),
                this::recordCombatLogoutKill);
        combatLogouts.start();
        AnniAdminCommand anniAdminCommand = new AnniAdminCommand(
                configurationManager,
                () -> messageService,
                this::activateConfiguration,
                combatLogouts,
                this::handleRegionDiagnostic);
        getCommand("anni").setExecutor(anniAdminCommand);
        getCommand("anni").setTabCompleter(anniAdminCommand);
        MapWorkshopCommand mapWorkshopCommand = new MapWorkshopCommand(
                this, configurationManager, mapWorkshops);
        MapSetupCommand mapSetupCommand = new MapSetupCommand(
                this,
                configurationManager,
                () -> mapSettings,
                activated -> mapSettings = forCurrentArena(activated),
                mapWorkshops,
                mapWorkshopCommand);
        getCommand("annimap").setExecutor(mapSetupCommand);
        getCommand("annimap").setTabCompleter(mapSetupCommand);
        LobbySetupCommand lobbySetupCommand = new LobbySetupCommand(
                this,
                configurationManager,
                () -> mapSettings,
                activated -> {
                    mapSettings = forCurrentArena(activated);
                    ensureWorldLoaded(mapSettings.lobbyWorld());
                    ensureWorldLoaded(mapSettings.votingWorld());
                    applyConfiguredLobbyWorldSpawns();
                    configureWorldRules();
                    updateSidebar();
                });
        getCommand("annilobby").setExecutor(lobbySetupCommand);
        getCommand("annilobby").setTabCompleter(lobbySetupCommand);
        getServer().getPluginManager().registerEvents(
                new LobbyItemProtectionListener(lobbyItemKey), this);
        getServer().getPluginManager().registerEvents(
                new LobbyWorldProtectionListener(this::isLobbyOrVotingWorld), this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(
                combatLogouts, this);
        getServer().getPluginManager().registerEvents(
                gameBrowserController, this);
        getServer().getPluginManager().registerEvents(
                hostedGameWizard, this);
        getServer().getPluginManager().registerEvents(
                hostedGameControls, this);
        getServer().getPluginManager().registerEvents(
                hostedKitBans, this);
        getServer().getPluginManager().registerEvents(
                hostedGuiUpdates, this);
        getServer().getPluginManager().registerEvents(
                new HostedLobbyProtectionListener(gameInstances), this);
        getServer().getPluginManager().registerEvents(adminModeService, this);
        getServer().getPluginManager().registerEvents(stashGui, this);
        getServer().getPluginManager().registerEvents(bossLootCatalogue, this);
        getServer().getPluginManager().registerEvents(bossShop, this);
        bossItemRuntime.listeners().forEach(listener ->
                getServer().getPluginManager().registerEvents(listener, this));
        getServer().getPluginManager().registerEvents(classPortals, this);
        getServer().getPluginManager().registerEvents(configuredBossPortals, this);
        getServer().getPluginManager().registerEvents(worldEnvironmentPolicy, this);
        getServer().getPluginManager().registerEvents(bossLifecycle, this);
        getServer().getPluginManager().registerEvents(bossLifecycle.rewards(), this);
        getServer().getPluginManager().registerEvents(portalWands, this);
        getServer().getPluginManager().registerEvents(mapSetupCommand, this);
        getServer().getPluginManager().registerEvents(mapWorkshops, this);
        getServer().getPluginManager().registerEvents(
                new ShopSignListener(shopPersistence, physicalShops), this);
        getServer().getPluginManager().registerEvents(
                new ShopInventoryListener(physicalShops), this);
        getServer().getPluginManager().registerEvents(
                new RankUpPresentationListener(
                        () -> rankSettings,
                        () -> messageService,
                        playerId -> playerNames.getOrDefault(playerId, playerId.toString())),
                this);
        rankProgressionListener = new RankProgressionListener(
                this,
                rankMatches,
                this::isActiveRankParticipant,
                event -> PlayerDamageSourceResolver.resolve(event, classFramework.fires()),
                event -> classFramework.itemTagger().identify(event.getItem()).isPresent());
        getServer().getPluginManager().registerEvents(rankProgressionListener, this);
        runtimeInitialized = true;
        worldEnvironmentPolicy.start();
        if (getServer().getPluginManager().isPluginEnabled("AnnihilationAnticheat")) {
            getServer().getPluginManager().registerEvents(new AnticheatCompatibilityBridge(this,
                    this::anticheatClassId, () -> anticheatMatchId), this);
            startAnticheatContextSync();
        } else {
            getLogger().warning("AnnihilationAnticheat is unavailable; gameplay remains enabled "
                    + "without trusted-action publishing.");
        }
    }

    private void activateConfiguration(ConfigurationSnapshot snapshot) {
        messageService = new MessageService(snapshot);
        themeService = new ThemeService(snapshot);
        menuDefinitionService = new MenuDefinitionService(snapshot);
        serverPresentationSettings = ServerPresentationSettings.from(snapshot);
        scoreboardSettings = ScoreboardSettings.from(snapshot);
        combatLogoutSettings = CombatLogoutSettings.from(snapshot);
        if (combatLogouts != null) {
            combatLogouts.replaceSettings(combatLogoutSettings);
        }
        publicRoutingSettings = PublicGameRoutingSettings.from(snapshot);
        cropGrowthSettings = CropGrowthSettings.from(snapshot);
        HostedGameSettings nextHostedGameSettings =
                HostedGameSettings.from(snapshot);
        HostedModifierSettings nextModifierSettings =
                HostedModifierSettings.from(snapshot);
        hostedGameSettings = nextHostedGameSettings;
        if (hostedRuntime == null
                || Objects.equals(
                hostedModifierSettings, nextModifierSettings)) {
            hostedModifierSettings = nextModifierSettings;
        } else {
            getLogger().warning(
                    "Hosted modifier tuning changed during reload; "
                            + "restart Paper before creating games with "
                            + "the new values.");
        }
        if (hostedGames != null) {
            hostedGames.replaceSettings(nextHostedGameSettings);
        }
        if (publicJoins != null) {
            publicJoins.replaceSettings(publicRoutingSettings);
            teamAdmission = new TeamAdmissionPolicy(
                    publicRoutingSettings.teamBalanceEnabled(),
                    publicRoutingSettings.maximumTeamSizeDifference());
        }
        if (abandonment != null) {
            abandonment.replaceGrace(
                    publicRoutingSettings.abandonmentGrace());
        }
        rankSettings = RankProgressionSettings.from(snapshot);
        worldEnvironmentSettings = WorldEnvironmentSettings.from(snapshot);
        if (worldEnvironmentPolicy != null) {
            worldEnvironmentPolicy.replaceSettings(worldEnvironmentSettings);
        }
        if (runtimeInitialized) {
            updateSidebar();
        }
    }

    private void applyMapFeatures(MapFeatureStore.Snapshot snapshot) {
        sourceMapFeatures = Objects.requireNonNull(snapshot, "snapshot");
        mapFeatures = publicGame == null
                ? sourceMapFeatures
                : sourceMapFeatures.inArenaWorld(publicGame.worldId());
        registerClassPortals(publicGame);
        if (configuredBossPortals != null) {
            configuredBossPortals.replaceConfigured(mapFeatures.bossPortals());
        }
        if (bossLifecycle != null) {
            bossLifecycle.replaceConfiguration(
                    bossSystemSettings, mapFeatures.bossWorld());
        }
    }

    private void registerClassPortals(GameInstance game) {
        if (classPortals == null || game == null) {
            return;
        }
        try {
            MapFeatureStore.Snapshot features =
                    sourceFeaturesFor(game);
            ClassPortalService.Validation validation =
                    classPortals.register(
                            game.id(),
                            game.worldId(),
                            features.classPortals());
            if (features.classPortals().isEmpty()) {
                getLogger().warning("Map template '"
                        + game.mapTemplateId()
                        + "' has no configured class portals for game "
                        + game.displayId() + ".");
            } else if (validation.valid()) {
                getLogger().info("Registered "
                        + features.classPortals().size()
                        + " class portals in cloned world '"
                        + game.worldId() + "'.");
            }
        } catch (RuntimeException failure) {
            getLogger().log(
                    Level.SEVERE,
                    "Could not register class portals for game "
                            + game.displayId() + " in world "
                            + game.worldId(),
                    failure);
            classPortals.unregister(game.id());
        }
    }

    private MapFeatureStore.Snapshot sourceFeaturesFor(
            GameInstance game
    ) {
        if (game.mapTemplateId().equals(
                mapSettings.activeMap().id())) {
            return sourceMapFeatures;
        }
        String mapFile = configurationManager.active()
                .require("maps.yml")
                .text("maps." + game.mapTemplateId() + ".file");
        return new MapFeatureStore(
                getDataFolder().toPath(),
                mapFile,
                game.mapTemplateId())
                .load(bossSystemSettings.worldName());
    }

    private MapConfigurationSettings forCurrentArena(
            MapConfigurationSettings activated
    ) {
        MapConfigurationSettings checked = Objects.requireNonNull(
                activated, "activated");
        if (publicGame == null) {
            return checked;
        }
        if (!publicGame.mapTemplateId().equals(checked.activeMap().id())) {
            throw new IllegalStateException(
                    "Changing the active map template requires a match restart");
        }
        return checked.inActiveWorld(publicGame.worldId());
    }

    private void reloadBossConfiguration() {
        ConfigurationReloadResult result = configurationManager.reload();
        if (!result.successful()) {
            String problems = result.problems().stream()
                    .map(problem -> problem.file() + ":" + problem.path()
                            + " " + problem.message())
                    .collect(java.util.stream.Collectors.joining("; "));
            throw new IllegalStateException(
                    "Boss configuration reload was rejected"
                            + (problems.isBlank() ? "." : ": " + problems));
        }
        activateConfiguration(configurationManager.active());
        bossSystemSettings = BossSystemSettings.from(configurationManager.active());
        bossItemSettings = BossItemSettings.from(configurationManager.active());
        if (portalWands != null) {
            portalWands.replaceSettings(bossSystemSettings);
        }
        if (itemStash != null) {
            itemStash.replaceDefaultExpiry(bossSystemSettings.stashExpiry());
        }
        applyMapFeatures(mapFeatureStore.load(bossSystemSettings.worldName()));
        if (bossLifecycle != null) {
            bossLifecycle.revalidate();
        }
    }

    private boolean isEligibleBossParticipant(Player player) {
        return publicGame != null
                && publicGame.lifecycle()
                == GameLifecycleState.RUNNING
                && activeParticipant(
                        publicGame, player.getUniqueId());
    }

    private void startAnticheatContextSync() {
        anticheatContextTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            AnticheatIntegration anticheat = getServer().getServicesManager().load(AnticheatIntegration.class);
            if (anticheat == null || classFramework == null) {
                return;
            }
            for (Player player : Bukkit.getOnlinePlayers()) {
                GameInstance game = gameInstances
                        .findByPlayer(player.getUniqueId())
                        .filter(candidate -> activeParticipant(
                                candidate, player.getUniqueId()))
                        .orElse(null);
                String classId = classFramework.players().active(player.getUniqueId())
                        .orElseGet(() -> classFramework.players().selected(player.getUniqueId())).value();
                String team = game == null
                        ? "unknown"
                        : game.teams().teamOf(player.getUniqueId())
                        .map(Enum::name).orElse("unknown");
                String phase = game == null
                        ? "WAITING"
                        : game.phases().current()
                        .map(Enum::name).orElse(game.lifecycle().name());
                anticheat.updatePlayerContext(new PlayerContextRequest(new PlayerKey(player.getUniqueId()),
                        player.getName(), classId, team, phase,
                        game == null ? "waiting" : game.displayId(),
                        game == null
                                ? mapSettings.activeMap().id()
                                : game.mapTemplateId()));
            }
        }, 1L, 10L);
    }

    private String anticheatClassId(Player player) {
        if (classFramework == null) return "unknown";
        return classFramework.players().active(player.getUniqueId())
                .orElseGet(() -> classFramework.players().selected(player.getUniqueId())).value();
    }

    @Override
    public void onDisable() {
        if (!runtimeInitialized) {
            if (playerListVisibility != null) {
                playerListVisibility.close();
                playerListVisibility = null;
            }
            if (scoreboardService != null) {
                scoreboardService.close();
                scoreboardService = null;
            }
            if (adminModeService != null) {
                adminModeService.close();
                adminModeService = null;
            }
            configurationManager = null;
            messageService = null;
            themeService = null;
            closeGameInfrastructure();
            return;
        }
        runtimeInitialized = false;
        if (adminModeService != null) {
            adminModeService.close();
            adminModeService = null;
        }
        if (anticheatContextTask != null) {
            anticheatContextTask.cancel();
            anticheatContextTask = null;
        }
        if (rankProgressionListener != null) {
            rankProgressionListener.shutdown();
            rankProgressionListener = null;
        }
        if (rankMatches != null) {
            rankMatches.abortMatch();
        }
        if (mapWorkshops != null) {
            mapWorkshops.close();
            mapWorkshops = null;
        }
        cancelPhaseProgression();
        if (classFramework != null) {
            classFramework.shutdown();
            classFramework = null;
        }
        stopStatsApi();
        cancelEndGameCountdown();
        if (fairyArmorTask != null) {
            fairyArmorTask.cancel();
            fairyArmorTask = null;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            setPlayerMaxHealth(player, 20.0D);
        }
        stopBossSystem();
        if (bossLifecycle != null) {
            bossLifecycle.close();
        }
        if (bossItemRuntime != null) {
            bossItemRuntime.close();
            bossItemRuntime = null;
        }
        if (classPortals != null) {
            classPortals.clear();
        }
        if (itemStash != null) {
            itemStash.close();
        }
        if (stashGui != null) {
            stashGui.close();
        }
        clearPluginScoreboardTeamEntries(
                Bukkit.getScoreboardManager().getMainScoreboard());
        endRoundToLobby(false);
        if (playerListVisibility != null) {
            playerListVisibility.close();
            playerListVisibility = null;
        }
        if (scoreboardService != null) {
            scoreboardService.close();
            scoreboardService = null;
        }
        closeGameInfrastructure();
        bossLifecycle = null;
        configurationManager = null;
        messageService = null;
        themeService = null;
        menuDefinitionService = null;
        savePlayerData();
    }

    private void closeGameInfrastructure() {
        RuntimeException failure = null;
        if (combatLogouts != null) {
            combatLogouts.close();
            combatLogouts = null;
        }
        combatTags.clearAll();
        new ArrayList<>(gameWorldBaselines.keySet())
                .forEach(this::restoreGameWorldBaselines);
        if (hostedDraftCleanupTask != null) {
            hostedDraftCleanupTask.cancel();
            hostedDraftCleanupTask = null;
        }
        hostedPhaseBossBars.values().forEach(BossBar::removeAll);
        hostedPhaseBossBars.clear();
        hostedPhaseLockedDiamonds.clear();
        if (hostedRuntime != null) {
            hostedRuntime.close();
            hostedRuntime = null;
            hostedModifiers = null;
            gameModifierRegistry = null;
        }
        if (hostedGames != null) {
            hostedGames.close();
            hostedGames = null;
        }
        if (hostedGuiUpdates != null) {
            hostedGuiUpdates.close();
            hostedGuiUpdates = null;
            hostedGuiSessions = null;
        }
        hostedGameDrafts = null;
        hostedGameWizard = null;
        hostedGameControls = null;
        hostedKitBans = null;
        hostedLobbyItems = null;
        if (publicJoins != null) {
            publicJoins.clear();
            publicJoins = null;
        }
        if (abandonment != null) {
            abandonment.clear();
            abandonment = null;
        }
        publicVoting.clear();
        teamQueues.clear();
        spawnProtection.clear();
        playerRoutes.clearAll();
        for (GameInstance game : gameInstances.games()) {
            try {
                game.close();
            } catch (RuntimeException error) {
                if (failure == null) {
                    failure = error;
                } else {
                    failure.addSuppressed(error);
                }
            }
        }
        if (gameWorlds != null) {
            try {
                gameWorlds.close();
            } catch (RuntimeException error) {
                if (failure == null) {
                    failure = error;
                } else {
                    failure.addSuppressed(error);
                }
            }
        }
        if (hostedLobbyWorlds != null) {
            try {
                hostedLobbyWorlds.close();
            } catch (RuntimeException error) {
                if (failure == null) {
                    failure = error;
                } else {
                    failure.addSuppressed(error);
                }
            }
        }
        if (hostedBossWorlds != null) {
            try {
                hostedBossWorlds.close();
            } catch (RuntimeException error) {
                if (failure == null) {
                    failure = error;
                } else {
                    failure.addSuppressed(error);
                }
            }
        }
        try {
            gameInstances.close();
        } catch (RuntimeException error) {
            if (failure == null) {
                failure = error;
            } else {
                failure.addSuppressed(error);
            }
        }
        gameWorlds = null;
        hostedLobbyWorlds = null;
        hostedBossWorlds = null;
        gameProvisioner = null;
        publicGame = null;
        if (failure != null) {
            getLogger().log(
                    java.util.logging.Level.SEVERE,
                    "One or more disposable game worlds could not be cleaned safely.",
                    failure);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("nexusreset")) {
            return handleNexusReset(sender);
        }
        if (command.getName().equalsIgnoreCase("gameadmin")) {
            return handleGameAdmin(sender, args);
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("This command can only be used by a player."));
            return true;
        }

        if (classFramework != null && classFramework.dispatchClassCommand(
                player, command.getName(), args)) {
            return true;
        }

        if (command.getName().equalsIgnoreCase("join")) {
            return handleJoin(player, args);
        }

        if (command.getName().equalsIgnoreCase("lobby")) {
            return handleLobby(player);
        }

        if (command.getName().equalsIgnoreCase("games")) {
            openGameBrowser(player);
            return true;
        }
        if (command.getName().equalsIgnoreCase("gamerules")) {
            return handleGameRules(player);
        }

        if (command.getName().equalsIgnoreCase("shop")) {
            openShopGui(player);
            return true;
        }

        if (command.getName().equalsIgnoreCase("cosmetics") || command.getName().equalsIgnoreCase("c")) {
            openCosmeticsGui(player);
            return true;
        }

        if (command.getName().equalsIgnoreCase("stats")) {
            return handleStatsCommand(player, args);
        }

        if (command.getName().equalsIgnoreCase("prefs") || command.getName().equalsIgnoreCase("preferences")) {
            openPreferencesKitGui(player);
            return true;
        }

        if (command.getName().equalsIgnoreCase("kill")) {
            return handleKill(player);
        }

        if (command.getName().equalsIgnoreCase("bossloot")) {
            return handleBossLoot(player);
        }

        return false;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (!command.getName().equalsIgnoreCase("gameadmin")
                || !sender.hasPermission(
                "annihilation.admin.games")) {
            return List.of();
        }
        if (args.length == 1) {
            return completeOptions(
                    List.of(
                            "list", "inspect", "stop",
                            "join", "cleanup", "voting-status"),
                    args[0]);
        }
        if (args.length == 2
                && Set.of("inspect", "stop", "join")
                .contains(args[0].toLowerCase(Locale.ROOT))) {
            return completeOptions(
                    gameInstances.games().stream()
                            .map(GameInstance::displayId)
                            .toList(),
                    args[1]);
        }
        return List.of();
    }

    private static List<String> completeOptions(
            List<String> values,
            String prefix
    ) {
        String normalized = prefix.toLowerCase(Locale.ROOT);
        return values.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT)
                        .startsWith(normalized))
                .toList();
    }

    private void initializeLobbyPresentation() {
        gameBrowserDirectory = new GameBrowserDirectory(
                gameInstances,
                mapTemplates,
                this::nextVotingBrowserEntries,
                this::isCurrentNextVotingEntry);
        gameBrowserController = new GameBrowserController(
                this,
                gameBrowserDirectory,
                () -> menuDefinitionService.require("game-browser"),
                player -> player.hasPermission(
                        "annihilation.hosted.whitelist.bypass"),
                playerId -> playerNames.getOrDefault(
                        playerId, playerId.toString()),
                this::selectVotingFromBrowser,
                this::selectGameFromBrowser,
                hostedGuiUpdates,
                Clock.systemUTC());
        hostedKitBans = new HostedKitBanController(
                this,
                hostedGames,
                hostedRules,
                () -> classFramework.registry().all().stream()
                        .map(annihilationClass ->
                                annihilationClass.metadata())
                        .toList(),
                hostedGuiUpdates,
                Clock.systemUTC());
        hostedGameControls = new HostedGameControlController(
                this,
                hostedGames,
                hostedRules,
                mapTemplates,
                () -> menuDefinitionService.require("hosted-controls"),
                playerId -> playerNames.getOrDefault(
                        playerId, playerId.toString()),
                this::updateSidebar,
                hostedKitBans::open,
                hostedGuiUpdates,
                Clock.systemUTC());
        hostedGameWizard = new HostedGameWizardController(
                this,
                hostedGameDrafts,
                hostedGames,
                mapTemplates,
                player -> player.hasPermission(
                        "annihilation.hosted.create"),
                () -> menuDefinitionService.require(
                        "hosted-map-selector"),
                () -> menuDefinitionService.require(
                        "hosted-visibility"),
                () -> menuDefinitionService.require("hosted-review"),
                this::enterCreatedHostedLobby,
                hostedGameControls::open,
                hostedGuiUpdates,
                Clock.systemUTC());
        hostedLobbyItems = new HostedLobbyItems(
                lobbyItemKey,
                hostedLobbyActionKey,
                hostedGameControls::open,
                this::handleLobby);
        lobbyNavigationItems = new LobbyNavigationItems(
                lobbyItemKey,
                lobbyNavigationActionKey,
                this::openGameBrowser,
                this::openHostedGameEntry);
        scoreboardService = new AnnihilationScoreboardService(
                this,
                new ShotbowSidebarRenderer(Clock.systemUTC()),
                this::sidebarView,
                () -> scoreboardSettings,
                () -> serverPresentationSettings,
                this::copyPluginTeams);
        playerListVisibility = new PlayerListVisibilityService(
                this, this::playerListScope);
    }

    private void openGameBrowser(Player player) {
        gameBrowserController.open(player);
    }

    private void openHostedGameEntry(Player player) {
        if (hostedGames.controlledBy(player.getUniqueId()).isPresent()) {
            hostedGameControls.open(player);
            return;
        }
        hostedGameWizard.open(player);
    }

    private void selectVotingFromBrowser(
            Player player,
            GameBrowserEntry selected
    ) {
        Optional<PublicVotingService.Snapshot> nextVoting =
                publicVoting.current();
        if (nextVoting.isPresent()
                && nextVoting.orElseThrow().id().equals(selected.gameId())) {
            joinNextPublicVoting(player, nextVoting.orElseThrow());
            return;
        }
        Optional<GameInstance> selectedGame =
                gameInstances.find(selected.gameId());
        if (publicGame == null
                || selectedGame.isEmpty()
                || !publicGame.id().equals(selected.gameId())
                || (selectedGame.orElseThrow().lifecycle()
                != GameLifecycleState.LOBBY
                && selectedGame.orElseThrow().lifecycle()
                != GameLifecycleState.COUNTDOWN)) {
            player.sendMessage(Component.text(
                    "That voting lobby is no longer available.",
                    NamedTextColor.RED));
            return;
        }
        joinVotingLobby(player);
    }

    private void selectGameFromBrowser(
            Player player,
            GameBrowserEntry selected
    ) {
        if (selected.action() == GameBrowserEntry.Action.REJOIN) {
            rejoinGame(player, selected.gameId());
            return;
        }
        Optional<GameInstance> selectedGame =
                gameInstances.find(selected.gameId());
        if (selectedGame.isEmpty()) {
            player.sendMessage(Component.text(
                    "That game is no longer available.",
                    NamedTextColor.RED));
            return;
        }
        GameInstance game = selectedGame.orElseThrow();
        if (game.category() == GameCategory.HOSTED
                && game.lifecycle() == GameLifecycleState.LOBBY) {
            joinHostedLobby(player, game);
            return;
        }
        if (game.category() == GameCategory.HOSTED
                && game.lifecycle() == GameLifecycleState.RUNNING) {
            beginHostedLateJoin(player, game);
            return;
        }
        if (game.category() == GameCategory.PUBLIC
                && game.lifecycle() == GameLifecycleState.RUNNING) {
            beginPublicLateJoin(player, game);
            return;
        }
        player.sendMessage(Component.text(
                "That game is not currently joinable.",
                NamedTextColor.RED));
    }

    private void joinHostedLobby(Player player, GameInstance game) {
        HostedGameService.JoinStatus result = hostedGames.joinLobby(
                player.getUniqueId(),
                game.id(),
                player.hasPermission(
                        "annihilation.hosted.whitelist.bypass"));
        if (result != HostedGameService.JoinStatus.JOINED) {
            String message = switch (result) {
                case UNAVAILABLE ->
                        "That Hosted lobby is no longer available.";
                case NOT_ALLOWED ->
                        "You are not allowed to join that Hosted lobby.";
                case ALREADY_IN_GAME ->
                        activeLogoutMessage(
                                player.getUniqueId(),
                                "Leave your current game before joining another.");
                case JOINED -> throw new IllegalStateException(
                        "JOINED was handled as a failure");
            };
            player.sendMessage(Component.text(message, NamedTextColor.RED));
            return;
        }
        if (!enterHostedLobby(player, game)) {
            hostedGames.leaveLobby(player.getUniqueId());
            if (!hostedGames.closeIfEmptyLobby(game.id())) {
                hostedUiChanged(game);
            }
            restorePersistentClassSelection(player.getUniqueId());
            playerRoutes.transition(
                    player.getUniqueId(), PlayerRoute.mainLobby());
            teleport(player, lobbySpawn());
            giveLobbyItems(player);
            player.sendMessage(Component.text(
                    "The isolated lobby could not be entered "
                            + "for this Hosted game.",
                    NamedTextColor.RED));
            return;
        }
        player.sendMessage(Component.text(
                "Joined the Hosted pregame lobby. "
                        + "Choose your team and class.",
                NamedTextColor.GREEN));
        if (hostedGuiUpdates != null) {
            hostedGuiUpdates.publish(HostedGameStateChange.game(
                    game.id(),
                    HostedGameStateChangeType.PLAYER_JOINED,
                    game.uiRevision()));
        }
    }

    private void beginHostedLateJoin(
            Player player,
            GameInstance game
    ) {
        beginHostedLateJoin(player, game, false);
    }

    private void beginHostedLateJoin(
            Player player,
            GameInstance game,
            boolean administrativeBypass
    ) {
        if (game.rejoins().find(
                player.getUniqueId()).isPresent()) {
            rejoinGame(player, game.id());
            return;
        }
        HostedGameService.RunningJoinStatus result =
                hostedGames.joinRunning(
                        player.getUniqueId(),
                        game.id(),
                        administrativeBypass
                                || player.hasPermission(
                                "annihilation.hosted.whitelist.bypass"),
                        administrativeBypass);
        if (result != HostedGameService.RunningJoinStatus.JOINED) {
            String message = switch (result) {
                case UNAVAILABLE ->
                        "That Hosted game is no longer available.";
                case NOT_ALLOWED ->
                        "You are not allowed to join that Hosted game.";
                case ALREADY_IN_GAME ->
                        activeLogoutMessage(
                                player.getUniqueId(),
                                "Leave your current game before joining another.");
                case LATE_JOINING_DISABLED ->
                        "That Hosted game has late joining disabled.";
                case REJOIN_REQUIRED ->
                        "Use the Rejoin entry to restore your saved match.";
                case JOINED -> throw new IllegalStateException(
                        "JOINED was handled as a failure");
            };
            player.sendMessage(Component.text(
                    message, NamedTextColor.RED));
            return;
        }
        World world = Bukkit.getWorld(game.worldId());
        if (world == null) {
            gameInstances.releasePlayer(player.getUniqueId());
            player.sendMessage(Component.text(
                    "The Hosted match world is unavailable.",
                    NamedTextColor.RED));
            return;
        }
        MapPoint staging = mapForGame(game).teams().values()
                .stream()
                .sorted(Comparator.comparing(
                        team -> team.team().ordinal()))
                .map(team -> team.spawn())
                .findFirst()
                .orElseThrow();
        resetNonGamePlayerState(player);
        clearInventory(player);
        removeBukkitTeamEntries(player);
        playerRoutes.transition(
                player.getUniqueId(),
                PlayerRoute.targeted(
                        PlayerContext.GAME_STAGING, game.id()));
        teleport(player, worldLocation(
                game.worldId(),
                staging.x(), staging.y(), staging.z()));
        player.setGameMode(GameMode.ADVENTURE);
        giveLobbyItems(player);
        openTeamGui(player);
        player.sendMessage(Component.text(
                "Choose a team and kit before entering the Hosted match.",
                NamedTextColor.GREEN));
        hostedUiChanged(game);
    }

    private void completeHostedLateJoin(
            Player player,
            GameInstance game
    ) {
        TeamId team = game.teams().teamOf(
                player.getUniqueId()).orElse(null);
        if (team == null
                || game.nexuses().require(team).destroyed()) {
            player.sendMessage(Component.text(
                    "Choose an available team before entering.",
                    NamedTextColor.RED));
            openTeamGui(player);
            return;
        }
        playerRoutes.transition(
                player.getUniqueId(),
                PlayerRoute.targeted(
                        PlayerContext.ACTIVE_GAME, game.id()));
        teleport(player, teamSpawn(game, team));
        player.setGameMode(GameMode.SURVIVAL);
        applyKit(player);
        spawnProtection.grant(
                player.getUniqueId(),
                publicRoutingSettings.spawnProtection());
        reconcileGameBars(game);
        player.closeInventory();
        player.sendMessage(Component.text(
                "Entered the Hosted match.",
                NamedTextColor.GREEN));
        updateGameSidebar(game);
    }

    private void enterCreatedHostedLobby(
            Player host,
            GameInstance game
    ) {
        if (enterHostedLobby(host, game)) {
            host.sendMessage(Component.text(
                    "Hosted lobby created in its own world. "
                            + "Choose your team and class, and use the "
                            + "Blaze Rod or /hostgame settings to manage it.",
                    NamedTextColor.GREEN));
            return;
        }
        try {
            hostedGames.cancel(host.getUniqueId(), game.id());
        } catch (RuntimeException failure) {
            getLogger().log(
                    Level.SEVERE,
                    "Could not roll back inaccessible Hosted game "
                            + game.id(),
                    failure);
        }
        playerRoutes.transition(
                host.getUniqueId(), PlayerRoute.mainLobby());
        teleport(host, lobbySpawn());
        giveLobbyItems(host);
        host.sendMessage(Component.text(
                "The Hosted world was created but could not be entered; "
                        + "the lobby was cancelled.",
                NamedTextColor.RED));
    }

    private boolean enterHostedLobby(
            Player player,
            GameInstance game
    ) {
        World arenaWorld = Bukkit.getWorld(game.worldId());
        World stagingWorld = game.stagingWorldId()
                .map(Bukkit::getWorld)
                .orElse(null);
        if (arenaWorld == null
                || stagingWorld == null
                || game.category() != GameCategory.HOSTED
                || game.lifecycle() != GameLifecycleState.LOBBY) {
            return false;
        }
        MapPoint stagingPoint = mapSettings.votingSpawn();
        Location destination = new Location(
                stagingWorld,
                stagingPoint.x(),
                stagingPoint.y(),
                stagingPoint.z());
        resetNonGamePlayerState(player);
        clearInventory(player);
        removeBukkitTeamEntries(player);
        if (!player.teleport(destination)) {
            return false;
        }
        applyWorldPlayerRules(player, stagingWorld);
        player.setGameMode(GameMode.ADVENTURE);
        player.setAllowFlight(false);
        player.setFlying(false);
        playerRoutes.transition(
                player.getUniqueId(),
                PlayerRoute.targeted(
                        PlayerContext.GAME_STAGING, game.id()));
        ensureInstanceDefaultKit(game, player.getUniqueId());
        giveHostedPregameItems(player, game);
        player.closeInventory();
        updateSidebar();
        return true;
    }

    private void cleanupHostedLobby(GameInstance game) {
        if (hostedGuiUpdates != null) {
            hostedGuiUpdates.publish(HostedGameStateChange.game(
                    game.id(),
                    HostedGameStateChangeType.GAME_DELETED,
                    game.uiRevision()));
        }
        Set<UUID> members = new HashSet<>(game.participants());
        members.addAll(game.spectators());
        for (UUID playerId : members) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.closeInventory();
                resetNonGamePlayerState(player);
                clearInventory(player);
                removeBukkitTeamEntries(player);
                playerRoutes.transition(
                        playerId, PlayerRoute.mainLobby());
                teleport(player, lobbySpawn());
                giveLobbyItems(player);
                player.sendMessage(Component.text(
                        "The Hosted lobby was closed.",
                        NamedTextColor.GRAY));
            } else {
                playerRoutes.clear(playerId);
            }
            gameInstances.releasePlayer(playerId);
            restorePersistentClassSelection(playerId);
        }
        updateSidebar();
    }

    private void destroyHostedInstance(UUID gameId) {
        UUID checkedGameId = Objects.requireNonNull(
                gameId, "gameId");
        if (classPortals != null) {
            classPortals.unregister(checkedGameId);
        }
        restoreGameWorldBaselines(checkedGameId);
        hostedBossWorlds.destroy(checkedGameId);
        hostedLobbyWorlds.destroy(checkedGameId);
        gameProvisioner.destroy(checkedGameId);
    }

    private Optional<UUID> findKnownHostedPlayer(String name) {
        String checked = Objects.requireNonNull(name, "name").trim();
        Player online = Bukkit.getOnlinePlayers().stream()
                .filter(candidate -> candidate.getName()
                        .equalsIgnoreCase(checked))
                .findFirst()
                .orElse(null);
        if (online != null) {
            return Optional.of(online.getUniqueId());
        }
        return playerNames.entrySet().stream()
                .filter(entry -> entry.getValue()
                        .equalsIgnoreCase(checked))
                .map(Map.Entry::getKey)
                .findFirst();
    }

    private List<GameBrowserEntry> nextVotingBrowserEntries() {
        return publicVoting.current().stream().map(voting ->
                new GameBrowserEntry(
                        GameBrowserEntry.Type.VOTING,
                        voting.id(),
                        "next-public-voting",
                        mapTemplates.require(
                                voting.mapTemplateId()).displayName(),
                        GameCategory.PUBLIC,
                        GameLifecycleState.LOBBY,
                        me.jadehypixel.annihilation.game.instance.GameVisibility.PUBLIC,
                        Optional.empty(),
                        voting.participants().size(),
                        "Voting open",
                        GameBrowserEntry.Action.JOIN_VOTING))
                .toList();
    }

    private boolean isCurrentNextVotingEntry(GameBrowserEntry entry) {
        return entry.type() == GameBrowserEntry.Type.VOTING
                && entry.action() == GameBrowserEntry.Action.JOIN_VOTING
                && publicVoting.matches(entry.gameId());
    }

    private void joinNextPublicVoting(
            Player player,
            PublicVotingService.Snapshot voting
    ) {
        Optional<GameInstance> owner = gameInstances.findByPlayer(
                player.getUniqueId());
        if (owner.isPresent()) {
            player.sendMessage(Component.text(
                    activeLogoutMessage(
                            player.getUniqueId(),
                            "Leave your current game before joining the next vote."),
                    NamedTextColor.RED));
            return;
        }
        if (!publicVoting.contains(player.getUniqueId())
                && voting.participants().size()
                >= publicRoutingSettings.maximumParticipants()) {
            player.sendMessage(Component.text(
                    "That voting lobby is full.",
                    NamedTextColor.RED));
            return;
        }
        if (!publicVoting.join(voting.id(), player.getUniqueId())) {
            player.sendMessage(Component.text(
                    "That voting lobby is no longer available.",
                    NamedTextColor.RED));
            return;
        }
        // Voting choices are match-scoped. Account ownership never pre-selects
        // a kit for a newly joined Public vote.
        publicVoting.selectClass(player.getUniqueId(), OfficialClassIds.CIVILIAN);
        classFramework.players().select(player.getUniqueId(), OfficialClassIds.CIVILIAN);
        playerRoutes.transition(
                player.getUniqueId(),
                PlayerRoute.targeted(
                        PlayerContext.PUBLIC_VOTING, voting.id()));
        teleport(player, votingSpawn());
        giveLobbyItems(player);
        player.sendMessage(Component.text(
                "Joined voting for the next Public game.",
                NamedTextColor.GREEN));
        updateSidebar();
    }

    private void beginPublicLateJoin(Player player, GameInstance game) {
        beginPublicLateJoin(player, game, false);
    }

    private void beginPublicLateJoin(
            Player player,
            GameInstance game,
            boolean administrativeBypass
    ) {
        if (game.rejoins().find(
                player.getUniqueId()).isPresent()) {
            rejoinGame(player, game.id());
            return;
        }
        GamePhase phase = game.phases().current()
                .orElse(GamePhase.PHASE_1);
        PublicGameJoinService.BeginResult result =
                administrativeBypass
                        ? publicJoins.beginQueued(
                        player.getUniqueId(), game)
                        : publicJoins.begin(
                        player.getUniqueId(),
                        game,
                        phase,
                        player.hasPermission(
                                "annihilation.public.latejoin.phase3"));
        if (result == PublicGameJoinService.BeginResult.STARTED
                || result == PublicGameJoinService.BeginResult.ALREADY_STAGING) {
            if (result == PublicGameJoinService.BeginResult.STARTED) {
                ensureInstanceDefaultKit(game, player.getUniqueId());
                publicJoins.selectClass(
                        player.getUniqueId(), OfficialClassIds.CIVILIAN);
            }
            playerRoutes.transition(
                    player.getUniqueId(),
                    PlayerRoute.targeted(
                            PlayerContext.GAME_STAGING, game.id()));
            teleport(player, votingSpawn());
            giveLobbyItems(player);
            openTeamGui(player);
            player.sendMessage(Component.text(
                    "Choose a team and kit before entering the match.",
                    NamedTextColor.GREEN));
            updatePublicAbandonment();
            updateSidebar();
            return;
        }
        String message = switch (result) {
            case ALREADY_IN_GAME ->
                    activeLogoutMessage(
                            player.getUniqueId(),
                            "You already belong to an active game.");
            case ALREADY_PARTICIPATED ->
                    "You already entered this match. Rejoin restoration is not available yet.";
            case LATE_JOINING_DISABLED ->
                    "Late joining is disabled.";
            case PHASE_LOCKED ->
                    "New players cannot enter during this phase.";
            case GAME_FULL ->
                    "That game is full.";
            case GAME_UNAVAILABLE ->
                    "That game is no longer available.";
            case STARTED, ALREADY_STAGING ->
                    throw new IllegalStateException(
                            "Handled staging result " + result);
        };
            player.sendMessage(Component.text(message, NamedTextColor.RED));
    }

    private void rejoinGame(Player player, UUID gameId) {
        GameInstance game = gameInstances.find(gameId).orElse(null);
        if (game == null
                || game.lifecycle() != GameLifecycleState.RUNNING) {
            player.sendMessage(Component.text(
                    "That match can no longer be rejoined.",
                    NamedTextColor.RED));
            return;
        }
        GameRejoinSession available = game.rejoins()
                .find(player.getUniqueId()).orElse(null);
        if (available == null) {
            player.sendMessage(Component.text(
                    "Your saved rejoin state is no longer available.",
                    NamedTextColor.RED));
            return;
        }
        CombatLogoutService.RejoinClaim logoutClaim =
                combatLogouts == null
                        ? new CombatLogoutService.RejoinClaim(
                        available, available, null)
                        : combatLogouts.prepareRejoin(game, available)
                        .orElse(null);
        if (logoutClaim == null) {
            player.sendMessage(Component.text(
                    "Your logout body is being resolved. Try again.",
                    NamedTextColor.YELLOW));
            return;
        }
        GameRejoinSession session = logoutClaim.effective();
        World world = Bukkit.getWorld(game.worldId());
        if (world == null) {
            if (combatLogouts != null) {
                combatLogouts.cancelRejoin(logoutClaim);
            }
            player.sendMessage(Component.text(
                    "The match world is not loaded.",
                    NamedTextColor.RED));
            return;
        }
        Location destination;
        try {
            destination = session.outcome()
                    == RejoinOutcome.RESPAWN_WITH_KIT
                    ? teamSpawn(game, session.team())
                    : safeRejoinLocation(game, session, world);
        } catch (RuntimeException failure) {
            if (combatLogouts != null) {
                combatLogouts.cancelRejoin(logoutClaim);
            }
            getLogger().log(
                    Level.SEVERE,
                    "Could not resolve a safe rejoin location for "
                            + player.getUniqueId(),
                    failure);
            player.sendMessage(Component.text(
                    "Your saved match location could not be restored safely.",
                    NamedTextColor.RED));
            return;
        }

        try {
            clearMatchPlayerState(player);
            gameInstances.assignParticipant(
                    game.id(), player.getUniqueId(), session.team());
            removeBukkitTeamEntries(player);
            Team scoreboardTeam = ensureTeam(
                    scoreboardTeamName(session.team()),
                    displayTeamName(session.team()),
                    teamColor(session.team()));
            scoreboardTeam.addEntry(player.getName());
            if (game.category() == GameCategory.PUBLIC) {
                selectedClasses.put(
                        player.getUniqueId(), session.classId());
            } else {
                game.kitRules().select(
                        player.getUniqueId(),
                        session.classId(),
                        getFrameworkClassAccess(
                                player.getUniqueId())
                                .canUse(classFramework.registry()
                                        .require(session.classId())
                                        .metadata()));
            }
            activeClasses.put(player.getUniqueId(), session.classId());
            classFramework.players().select(
                    player.getUniqueId(), session.classId());
            if (session.outcome()
                    == RejoinOutcome.RESTORE_SNAPSHOT) {
                classFramework.players().activate(
                        player.getUniqueId(), session.classId());
            }
            if (!player.teleport(destination)) {
                throw new IllegalStateException(
                        "Rejoin teleport was rejected");
            }
            applyWorldPlayerRules(player, world);
            arenaExpSnapshots.remove(player.getUniqueId());
            if (session.outcome()
                    == RejoinOutcome.RESPAWN_WITH_KIT) {
                clearMatchPlayerState(player);
                setPlayerMaxHealth(player, 20.0D);
                player.setHealth(20.0D);
                player.setFoodLevel(20);
                player.setSaturation(20.0F);
                player.setFireTicks(0);
                player.setFreezeTicks(0);
                clearExperienceBar(player);
                applyKit(player);
                spawnProtection.grant(
                        player.getUniqueId(),
                        publicRoutingSettings.spawnProtection());
            } else {
                session.playerState().restore(player);
                spawnProtection.revoke(player.getUniqueId());
            }
            playerRoutes.transition(
                    player.getUniqueId(),
                    PlayerRoute.targeted(
                            PlayerContext.ACTIVE_GAME, game.id()));
            reconcileGameBars(game);
            player.closeInventory();
            if (game.rejoins().consume(player.getUniqueId())
                    .filter(logoutClaim.expected()::equals)
                    .isEmpty()) {
                throw new IllegalStateException(
                        "Rejoin reservation changed during restoration");
            }
            if (combatLogouts != null) {
                combatLogouts.completeRejoin(logoutClaim);
            }
            savePlayerData();
            if (game.category() == GameCategory.PUBLIC) {
                updatePublicAbandonment();
            }
            if (session.enemyNexusRestricted()) {
                player.sendMessage(Component.text(
                        "You logged out inside an enemy Nexus area "
                                + "and your gear was lost.",
                        NamedTextColor.RED));
            } else if (session.outcome()
                    == RejoinOutcome.RESPAWN_WITH_KIT) {
                player.sendMessage(Component.text(
                        "Your logout body was killed. "
                                + "You respawned with your kit.",
                        NamedTextColor.RED));
            } else {
                player.sendMessage(Component.text(
                        "Rejoined your active match.",
                        NamedTextColor.GREEN));
            }
            updateSidebar();
        } catch (RuntimeException failure) {
            if (combatLogouts != null) {
                combatLogouts.cancelRejoin(logoutClaim);
            }
            getLogger().log(
                    Level.SEVERE,
                    "Could not restore rejoin state for "
                            + player.getUniqueId(),
                    failure);
            classFramework.players().deactivate(
                    player.getUniqueId(), UnequipReason.DISCONNECT);
            clearMatchPlayerState(player);
            removeBukkitTeamEntries(player);
            removePlayerFromBars(player);
            playerRoutes.transition(
                    player.getUniqueId(), PlayerRoute.mainLobby());
            teleport(player, lobbySpawn());
            giveLobbyItems(player);
            player.sendMessage(Component.text(
                    "Your match state could not be restored safely.",
                    NamedTextColor.RED));
            if (game.category() == GameCategory.PUBLIC) {
                updatePublicAbandonment();
            }
        }
    }

    private String activeLogoutMessage(
            UUID playerId,
            String fallback
    ) {
        return combatLogouts != null
                && combatLogouts.hasUnresolved(playerId)
                ? "You still have an active logout body in another match."
                : fallback;
    }

    private Location safeRejoinLocation(
            GameInstance game,
            GameRejoinSession session,
            World world
    ) {
        return rejoinLocations.resolve(
                mapForGame(game),
                world,
                session.playerState().location(),
                teamSpawnReference(game, session.team())).location();
    }

    private Location teamSpawnReference(TeamId team) {
        MapPoint point = mapSettings.activeMap()
                .requireTeam(team).spawn();
        return mapLocation(point);
    }

    private Location teamSpawnReference(
            GameInstance game,
            TeamId team
    ) {
        MapPoint point = mapForGame(game)
                .requireTeam(team).spawn();
        return worldLocation(
                game.worldId(), point.x(), point.y(), point.z());
    }

    private boolean handleBossLoot(Player player) {
        openBossLootMainGui(player);
        return true;
    }

    private void openBossLootMainGui(Player player) {
        Inventory inventory = menuDefinitionService.create(
                new BossLootGuiHolder(BossLootScreen.MAIN), "boss-loot");
        player.openInventory(inventory);
    }

    private void openFairyBossLootGui(Player player) {
        MenuDefinition menu = menuDefinitionService.require("boss-fairy-loot");
        Inventory inventory = menuDefinitionService.create(
                new BossLootGuiHolder(BossLootScreen.FAIRY_WARLORD), "boss-fairy-loot");
        int index = 0;
        for (BossLootItem loot : BossLootItem.values()) {
            inventory.setItem(menu.contentSlots().get(index++), createBossLootPreviewItem(loot));
        }
        player.openInventory(inventory);
    }

    private boolean handleKill(Player player) {
        boolean activeParticipant = gameInstances
                .findByPlayer(player.getUniqueId())
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING)
                .flatMap(game -> game.teams()
                        .teamOf(player.getUniqueId()))
                .isPresent();
        if (!activeParticipant) {
            player.sendMessage(Component.text("You can only use /kill during a game.", NamedTextColor.RED));
            return true;
        }

        pluginKillDeaths.add(player.getUniqueId());
        player.setHealth(0.0D);
        return true;
    }

    private boolean handleJoin(Player player, String[] args) {
        if (args.length != 1) {
            player.sendMessage(Component.text("Use /join red or /join blue.", NamedTextColor.YELLOW));
            return true;
        }

        String choice = args[0].toLowerCase(Locale.ROOT);
        TeamId requested = switch (choice) {
            case "red" -> TeamId.RED;
            case "blue" -> TeamId.BLUE;
            default -> null;
        };
        if (requested == null) {
            player.sendMessage(Component.text(
                    "Use /join red or /join blue.",
                    NamedTextColor.YELLOW));
            return true;
        }
        Optional<GameInstance> hostedStaging =
                hostedLateJoinStaging(player);
        if (hostedStaging.isPresent()) {
            selectHostedLateJoinTeam(
                    player,
                    hostedStaging.orElseThrow(),
                    requested);
            return true;
        }
        Optional<GameInstance> hostedPregame =
                hostedPregameStaging(player);
        if (hostedPregame.isPresent()) {
            player.sendMessage(Component.text(
                    "Only the Hosted game host can assign pregame teams.",
                    NamedTextColor.YELLOW));
            return true;
        }
        if (roundState() == RoundState.ENDING) {
            player.sendMessage(Component.text(
                    "That game is ending.", NamedTextColor.RED));
            return true;
        }
        if (roundState() == RoundState.RUNNING) {
            if (publicJoins.staging(player.getUniqueId())) {
                selectLateJoinTeam(player, requested);
            } else if (publicVoting.contains(player.getUniqueId())) {
                selectNextVotingTeam(player, requested);
            } else {
                player.sendMessage(Component.text(
                        "Select the running game in /games before choosing a team.",
                        NamedTextColor.RED));
            }
            return true;
        }
        selectPregameTeam(player, requested);
        return true;
    }

    private Optional<GameInstance> hostedLateJoinStaging(
            Player player
    ) {
        return gameInstances.findByPlayer(player.getUniqueId())
                .filter(game -> game.category() == GameCategory.HOSTED)
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING)
                .filter(game -> game.allowLateJoining())
                .filter(game -> game.teams()
                        .teamOf(player.getUniqueId()).isEmpty())
                .filter(game -> playerRoutes.route(
                                player.getUniqueId())
                        .filter(route -> route.context()
                                == PlayerContext.GAME_STAGING)
                        .filter(route -> route.targetId()
                                .filter(game.id()::equals)
                                .isPresent())
                        .isPresent());
    }

    private Optional<GameInstance> hostedPregameStaging(
            Player player
    ) {
        return gameInstances.findByPlayer(player.getUniqueId())
                .filter(game -> game.category() == GameCategory.HOSTED)
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.LOBBY)
                .filter(game -> playerRoutes.route(
                                player.getUniqueId())
                        .filter(route -> route.context()
                                == PlayerContext.GAME_STAGING)
                        .filter(route -> route.targetId()
                                .filter(game.id()::equals)
                                .isPresent())
                        .isPresent());
    }

    private void selectHostedLateJoinTeam(
            Player player,
            GameInstance game,
            TeamId requested
    ) {
        if (!game.teams().configuredTeams().contains(requested)
                || game.nexuses().require(requested).destroyed()) {
            player.sendMessage(Component.text(
                    "That team is not available in this Hosted game.",
                    NamedTextColor.RED));
            openTeamGui(player);
            return;
        }
        gameInstances.assignParticipant(
                game.id(), player.getUniqueId(), requested);
        removeBukkitTeamEntries(player);
        ensureTeam(
                scoreboardTeamName(requested),
                displayTeamName(requested),
                teamColor(requested)).addEntry(player.getName());
        player.sendMessage(Component.text(
                "Selected " + displayTeamName(requested)
                        + " Team. Now choose a kit.",
                teamColor(requested)));
        openKitGui(player);
    }

    private boolean handleLobby(Player player) {
        UUID playerId = player.getUniqueId();
        GameInstance leavingGame = gameInstances.findByPlayer(
                playerId).orElse(null);
        boolean rejoinReserved = leavingGame != null
                && leavingGame.lifecycle()
                == GameLifecycleState.RUNNING
                && reserveRejoin(player, leavingGame);
        Set<UUID> queueScopes = teamQueues.position(playerId)
                .map(position -> Set.of(position.scopeId()))
                .orElse(Set.of());
        player.closeInventory();
        if (classFramework != null) {
            classFramework.players().deactivate(
                    playerId, UnequipReason.ROUND_END);
        }
        clearMatchPlayerState(player);
        removePlayerFromBars(player);
        if (classPortals != null) {
            classPortals.clearPlayer(playerId);
        }
        teamQueues.remove(playerId);
        publicJoins.cancel(playerId);
        publicVoting.leave(playerId);
        spawnProtection.revoke(playerId);
        combatTags.clear(playerId);
        if (rejoinReserved) {
            removeBukkitTeamEntries(player);
        } else {
            removeFromTeams(player);
        }
        boolean closedEmptyHostedLobby = false;
        if (leavingGame != null
                && leavingGame.category() == GameCategory.HOSTED) {
            try {
                closedEmptyHostedLobby =
                        hostedGames.closeIfEmptyLobby(leavingGame.id());
                if (!closedEmptyHostedLobby) {
                    hostedUiChanged(leavingGame);
                }
            } catch (RuntimeException failure) {
                getLogger().log(
                        Level.SEVERE,
                        "Could not clean empty Hosted game "
                                + leavingGame.displayId()
                                + " after " + player.getName()
                                + " used /lobby",
                        failure);
            }
        }
        mapVotes.remove(playerId);
        playerRoutes.transition(
                playerId, PlayerRoute.mainLobby());
        teleport(player, lobbySpawn());
        giveLobbyItems(player);
        player.sendMessage(Component.text("You returned to the lobby.", NamedTextColor.GRAY));
        player.sendActionBar(Component.text("Returned to Lobby", NamedTextColor.GRAY));
        updateSidebar();
        if (roundState() == RoundState.COUNTDOWN) {
            checkCountdownTeams();
        }
        queueScopes.forEach(this::processTeamQueues);
        if (publicGame != null) {
            processTeamQueues(publicGame.id());
        }
        publicVoting.current().ifPresent(voting ->
                processTeamQueues(voting.id()));
        updatePublicAbandonment();
        return true;
    }

    private boolean reserveRejoin(
            Player player,
            GameInstance game
    ) {
        UUID playerId = Objects.requireNonNull(
                player, "player").getUniqueId();
        GameInstance checkedGame = Objects.requireNonNull(
                game, "game");
        if (checkedGame.lifecycle() != GameLifecycleState.RUNNING
                || !checkedGame.participants().contains(playerId)
                || checkedGame.spectators().contains(playerId)
                || player.isDead()
                || player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        Optional<TeamId> team = checkedGame.teams().teamOf(playerId);
        if (team.isEmpty()) {
            return false;
        }
        if (checkedGame.rejoins().find(playerId).isPresent()) {
            return true;
        }
        try {
            ClassId classId = classFramework.players().active(playerId)
                    .orElseGet(() -> activeClasses.getOrDefault(
                            playerId, getSelectedClass(player)));
            if (combatLogouts != null) {
                return combatLogouts.reserve(
                        player,
                        checkedGame,
                        team.orElseThrow(),
                        classId,
                        combatTags.isTagged(playerId));
            }
            checkedGame.rejoins().save(new GameRejoinSession(
                    playerId,
                    checkedGame.id(),
                    team.orElseThrow(),
                    classId,
                    PlayerStateSnapshot.capture(player),
                    Instant.now()));
            return true;
        } catch (RuntimeException failure) {
            getLogger().log(
                    Level.SEVERE,
                    "Could not save rejoin state for " + playerId
                            + " in " + checkedGame.displayId(),
                    failure);
            return false;
        }
    }

    private boolean handleGameRules(Player player) {
        GameInstance game = gameInstances.findByPlayer(
                player.getUniqueId()).orElse(null);
        if (game == null) {
            player.sendMessage(Component.text(
                    "You are not currently assigned to a game.",
                    NamedTextColor.YELLOW));
            return true;
        }
        GameMapDefinition map = mapForGame(game);
        player.sendMessage(Component.text(
                "Game Rules", NamedTextColor.GOLD)
                .decorate(TextDecoration.BOLD));
        player.sendMessage(Component.text(
                "Category: " + game.category(),
                NamedTextColor.WHITE));
        player.sendMessage(Component.text(
                "Map: " + map.displayName(),
                NamedTextColor.AQUA));
        player.sendMessage(Component.text(
                "State: " + game.lifecycle()
                        + game.phases().current()
                        .map(phase -> " (Phase "
                                + phase.number() + ")")
                        .orElse(""),
                NamedTextColor.WHITE));
        if (game.category() == GameCategory.HOSTED) {
            player.sendMessage(Component.text(
                    "Host: " + game.hostId()
                            .map(id -> playerNames.getOrDefault(
                                    id, id.toString()))
                            .orElse("None"),
                    NamedTextColor.GREEN));
            player.sendMessage(Component.text(
                    "Visibility: " + game.visibility()
                            + " | Late joining: "
                            + (game.allowLateJoining()
                            ? "enabled" : "disabled"),
                    NamedTextColor.GRAY));
        }
        int startingHealth = game.nexuses().snapshot()
                .values().stream().findFirst()
                .map(nexus -> nexus.startingHealth())
                .orElse(0);
        player.sendMessage(Component.text(
                "Starting Nexus HP: " + startingHealth,
                NamedTextColor.LIGHT_PURPLE));
        for (TeamId team : game.teams().configuredTeams()
                .stream().sorted().toList()) {
            player.sendMessage(Component.text(
                    displayTeamName(team) + " Nexus: "
                            + game.nexuses().require(team)
                            .currentHealth(),
                    teamColor(team)));
        }
        player.sendMessage(Component.text(
                "All kits unlocked: "
                        + game.kitRules().allKitsUnlocked(),
                NamedTextColor.WHITE));
        player.sendMessage(Component.text(
                "Banned kits: "
                        + (game.kitRules().bannedKits().isEmpty()
                        ? "none"
                        : game.kitRules().bannedKits()),
                NamedTextColor.RED));
        player.sendMessage(Component.text(
                "Modifiers: "
                        + (game.modifiers().enabled().isEmpty()
                        ? "none" : game.modifiers().enabled()),
                NamedTextColor.LIGHT_PURPLE));
        return true;
    }

    private boolean handleGameAdmin(
            CommandSender sender,
            String[] args
    ) {
        if (!sender.hasPermission("annihilation.admin.games")) {
            sender.sendMessage(Component.text(
                    "You do not have permission to use this command.",
                    NamedTextColor.RED));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(Component.text(
                    "Use /gameadmin <list|inspect|stop|join|cleanup|voting-status> [game-id].",
                    NamedTextColor.YELLOW));
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        if (action.equals("list")) {
            List<GameInstance> games = gameInstances.games();
            sender.sendMessage(Component.text(
                    "Registered games: " + games.size(),
                    NamedTextColor.GOLD));
            games.forEach(game -> sender.sendMessage(
                    Component.text(
                            game.displayId() + " | "
                                    + game.category() + " | "
                                    + game.lifecycle() + " | "
                                    + game.worldId() + " | "
                                    + game.participants().size()
                                    + " players",
                            game.category() == GameCategory.HOSTED
                                    ? NamedTextColor.GOLD
                                    : NamedTextColor.AQUA)));
            return true;
        }
        if (action.equals("voting-status")) {
            Optional<PublicVotingService.Snapshot> voting =
                    publicVoting.current();
            sender.sendMessage(Component.text(
                    voting.map(value ->
                                    "Voting " + value.id()
                                            + ": "
                                            + value.participants().size()
                                            + " players")
                            .orElse("No public voting lobby is open."),
                    NamedTextColor.AQUA));
            return true;
        }
        if (action.equals("cleanup")) {
            int removed = 0;
            for (GameInstance game : gameInstances.games()) {
                if (!game.lifecycle().terminal()) {
                    continue;
                }
                if (game.category() == GameCategory.HOSTED) {
                    destroyHostedInstance(game.id());
                } else {
                    gameProvisioner.destroy(game.id());
                }
                removed++;
            }
            sender.sendMessage(Component.text(
                    "Removed " + removed
                            + " terminal registrations. Pending world "
                            + "cleanup: "
                            + gameWorlds.pendingCleanupCount() + ".",
                    NamedTextColor.GREEN));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(Component.text(
                    "That action requires a game ID.",
                    NamedTextColor.YELLOW));
            return true;
        }
        GameInstance game = findGame(args[1]).orElse(null);
        if (game == null) {
            sender.sendMessage(Component.text(
                    "No registered game matches '" + args[1] + "'.",
                    NamedTextColor.RED));
            return true;
        }
        if (action.equals("inspect")) {
            if (!sender.hasPermission(
                    "annihilation.admin.games.inspect")) {
                sender.sendMessage(Component.text(
                        "You cannot inspect game instances.",
                        NamedTextColor.RED));
                return true;
            }
            sender.sendMessage(Component.text(
                    "Game " + game.displayId(),
                    NamedTextColor.GOLD)
                    .decorate(TextDecoration.BOLD));
            sender.sendMessage(Component.text(
                    "UUID: " + game.id()
                            + " | " + game.category()
                            + " | " + game.lifecycle(),
                    NamedTextColor.WHITE));
            sender.sendMessage(Component.text(
                    "Map/world: " + game.mapTemplateId()
                            + " / " + game.worldId(),
                    NamedTextColor.AQUA));
            sender.sendMessage(Component.text(
                    "Host: " + game.hostId()
                            .map(UUID::toString).orElse("none")
                            + " | visibility: " + game.visibility(),
                    NamedTextColor.GRAY));
            sender.sendMessage(Component.text(
                    "Players: " + game.participants().size()
                            + " | spectators: "
                            + game.spectators().size()
                            + " | rejoins: "
                            + game.rejoins().size(),
                    NamedTextColor.WHITE));
            sender.sendMessage(Component.text(
                    "Phase: " + game.phases().current()
                            .map(phase -> String.valueOf(
                                    phase.number()))
                            .orElse("none")
                            + " | Nexus: "
                            + game.nexuses().snapshot()
                            + " | tasks: "
                            + game.tasks().activeTaskCount(),
                    NamedTextColor.LIGHT_PURPLE));
            sender.sendMessage(Component.text(
                    "Modifiers: " + game.modifiers().enabled()
                            + " | bans: "
                            + game.kitRules().bannedKits(),
                    NamedTextColor.YELLOW));
            sender.sendMessage(Component.text(
                    "Reward policy: " + game.rewardPolicy()
                            + " | stats: "
                            + (game.category() == GameCategory.PUBLIC
                            ? GameStatisticsCategory.PUBLIC_GAME_STATS
                            : GameStatisticsCategory.HOSTED_GAME_STATS),
                    NamedTextColor.GREEN));
            return true;
        }
        if (action.equals("stop")) {
            if (!sender.hasPermission(
                    "annihilation.admin.games.stop")) {
                sender.sendMessage(Component.text(
                        "You cannot stop game instances.",
                        NamedTextColor.RED));
                return true;
            }
            if (game.category() == GameCategory.PUBLIC) {
                endRoundToLobby(true);
            } else if (game.lifecycle()
                    == GameLifecycleState.RUNNING) {
                hostedRuntime.cancel(game);
            } else {
                cleanupHostedLobby(game);
                if (!game.lifecycle().terminal()) {
                    game.transitionTo(
                            GameLifecycleState.ENDING,
                            Instant.now());
                    game.transitionTo(
                            GameLifecycleState.ENDED,
                            Instant.now());
                }
                destroyHostedInstance(game.id());
            }
            sender.sendMessage(Component.text(
                    "Stopped " + game.displayId() + ".",
                    NamedTextColor.GREEN));
            return true;
        }
        if (action.equals("join")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(Component.text(
                        "Only a player can force-join a game.",
                        NamedTextColor.RED));
                return true;
            }
            if (!sender.hasPermission(
                    "annihilation.admin.games.forcejoin")) {
                sender.sendMessage(Component.text(
                        "You cannot force-join game instances.",
                        NamedTextColor.RED));
                return true;
            }
            if (game.lifecycle() == GameLifecycleState.RUNNING) {
                if (game.category() == GameCategory.HOSTED) {
                    beginHostedLateJoin(player, game, true);
                } else {
                    beginPublicLateJoin(player, game, true);
                }
            } else if (game.category() == GameCategory.HOSTED
                    && game.lifecycle()
                    == GameLifecycleState.LOBBY) {
                joinHostedLobby(player, game);
            } else {
                player.sendMessage(Component.text(
                        "That game is not currently joinable.",
                        NamedTextColor.RED));
            }
            return true;
        }
        sender.sendMessage(Component.text(
                "Unknown gameadmin action.",
                NamedTextColor.RED));
        return true;
    }

    private Optional<GameInstance> findGame(String value) {
        Optional<GameInstance> display =
                gameInstances.findByDisplayId(value);
        if (display.isPresent()) {
            return display;
        }
        try {
            return gameInstances.find(UUID.fromString(value));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    private boolean handleNexusReset(CommandSender sender) {
        if (!sender.isOp()) {
            sender.sendMessage(Component.text("You do not have permission to use this command.", NamedTextColor.RED));
            return true;
        }

        cancelPhaseProgression();
        cleanupGameClassRuntimes(
                publicGame, UnequipReason.ROUND_END);
        stopBossSystem();
        cancelCountdown(false);
        cancelEndGameCountdown();
        mapVotes.clear();
        if (rankMatches != null) {
            rankMatches.abortMatch();
        }
        completePublicGameAndPrepareNext();
        resetNexuses();
        sendPublicMessage(Component.text(
                "Nexuses reset.", NamedTextColor.GREEN));
        return true;
    }

    private void selectPregameTeam(Player player, TeamId requested) {
        Optional<TeamId> current = publicGame.teams()
                .teamOf(player.getUniqueId());
        TeamAdmissionPolicy.Decision decision = teamAdmission.evaluate(
                requested,
                current,
                publicGame.teams().teamSizes(),
                publicGame.teams().configuredTeams(),
                publicGame.participants().size(),
                publicRoutingSettings.maximumParticipants());
        if (!decision.accepted()) {
            if (decision.denial()
                    == TeamAdmissionPolicy.Denial.TEAM_QUEUE_REQUIRED
                    && publicRoutingSettings.teamQueueEnabled()) {
                queueTeamSelection(player, publicGame.id(), requested);
                return;
            }
            sendTeamAdmissionDenied(player, decision.denial());
            return;
        }
        assignPregameTeam(player, requested);
        processTeamQueues(publicGame.id());
    }

    private void assignPregameTeam(Player player, TeamId requested) {
        teamQueues.remove(player.getUniqueId());
        String teamName = scoreboardTeamName(requested);
        NamedTextColor color = teamColor(requested);
        removeBukkitTeamEntries(player);
        Team team = ensureTeam(
                teamName, displayTeamName(requested), color);
        team.addEntry(player.getName());
        gameInstances.assignParticipant(
                publicGame.id(),
                player.getUniqueId(),
                requested);
        ensureInstanceDefaultKit(
                publicGame, player.getUniqueId());

        playerRoutes.transition(
                player.getUniqueId(),
                PlayerRoute.targeted(
                        PlayerContext.PUBLIC_VOTING, publicGame.id()));
        if (!mapSettings.votingWorld().equals(
                player.getWorld().getName())) {
            teleport(player, votingSpawn());
        }
        giveLobbyItems(player);
        String message = "You joined " + displayTeamName(requested) + " Team.";
        player.sendMessage(Component.text(message, color));
        player.sendActionBar(Component.text(message.replace(".", ""), color));
        updateSidebar();
        if (roundState() == RoundState.COUNTDOWN) {
            checkCountdownTeams();
        } else {
            checkStartCondition();
        }
    }

    private void selectLateJoinTeam(Player player, TeamId requested) {
        PublicGameJoinService.Session session = publicJoins
                .session(player.getUniqueId()).orElse(null);
        if (session == null || publicGame == null
                || !publicGame.id().equals(session.gameId())) {
            player.sendMessage(Component.text(
                    "Your staging session is no longer available.",
                    NamedTextColor.RED));
            return;
        }
        Map<TeamId, Integer> sizes = new EnumMap<>(
                publicGame.teams().teamSizes());
        publicJoins.stagedTeamSizes(publicGame.id()).forEach(
                (team, count) -> sizes.merge(team, count, Integer::sum));
        TeamAdmissionPolicy.Decision decision = teamAdmission.evaluate(
                requested,
                session.team(),
                sizes,
                alivePublicTeams(),
                Math.max(
                        0,
                        publicGame.participants().size() - 1),
                publicRoutingSettings.maximumParticipants());
        if (!decision.accepted()) {
            if (decision.denial()
                    == TeamAdmissionPolicy.Denial.TEAM_QUEUE_REQUIRED
                    && publicRoutingSettings.teamQueueEnabled()) {
                queueTeamSelection(player, publicGame.id(), requested);
                return;
            }
            sendTeamAdmissionDenied(player, decision.denial());
            return;
        }
        teamQueues.remove(player.getUniqueId());
        if (publicJoins.selectTeam(
                player.getUniqueId(),
                requested) != PublicGameJoinService.SelectionResult.SELECTED) {
            player.sendMessage(Component.text(
                    "That game is no longer available.",
                    NamedTextColor.RED));
            return;
        }
        player.sendMessage(Component.text(
                "Selected " + displayTeamName(requested)
                        + " Team. Now choose a kit.",
                teamColor(requested)));
        if (!completeLateJoin(player)) {
            openKitGui(player);
        }
        processTeamQueues(publicGame.id());
    }

    private void selectNextVotingTeam(Player player, TeamId requested) {
        TeamAdmissionPolicy.Decision decision = teamAdmission.evaluate(
                requested,
                publicVoting.selectedTeam(player.getUniqueId()),
                publicVoting.teamSizes(),
                Set.of(TeamId.RED, TeamId.BLUE),
                publicVoting.current()
                        .map(voting -> Math.max(
                                0, voting.participants().size() - 1))
                        .orElse(0),
                publicRoutingSettings.maximumParticipants());
        if (!decision.accepted()) {
            if (decision.denial()
                    == TeamAdmissionPolicy.Denial.TEAM_QUEUE_REQUIRED
                    && publicRoutingSettings.teamQueueEnabled()) {
                publicVoting.current().ifPresent(voting ->
                        queueTeamSelection(
                                player, voting.id(), requested));
                return;
            }
            sendTeamAdmissionDenied(player, decision.denial());
            return;
        }
        teamQueues.remove(player.getUniqueId());
        if (!publicVoting.selectTeam(player.getUniqueId(), requested)) {
            player.sendMessage(Component.text(
                    "That voting lobby is no longer available.",
                    NamedTextColor.RED));
            return;
        }
        player.sendMessage(Component.text(
                "Selected " + displayTeamName(requested)
                        + " Team for the next game.",
                teamColor(requested)));
        openKitGui(player);
        updateSidebar();
        publicVoting.current().ifPresent(voting ->
                processTeamQueues(voting.id()));
    }

    private boolean completeLateJoin(Player player) {
        PublicGameJoinService.Session session = publicJoins
                .session(player.getUniqueId()).orElse(null);
        if (session == null || !session.ready()) {
            return false;
        }
        TeamId requested = session.team().orElseThrow();
        Map<TeamId, Integer> sizes = new EnumMap<>(
                publicGame.teams().teamSizes());
        publicJoins.stagedTeamSizes(publicGame.id()).forEach(
                (team, count) -> sizes.merge(team, count, Integer::sum));
        TeamAdmissionPolicy.Decision decision = teamAdmission.evaluate(
                requested,
                session.team(),
                sizes,
                alivePublicTeams(),
                Math.max(
                        0,
                        publicGame.participants().size() - 1),
                publicRoutingSettings.maximumParticipants());
        if (!decision.accepted()) {
            sendTeamAdmissionDenied(player, decision.denial());
            openTeamGui(player);
            return false;
        }
        Optional<PublicGameJoinService.CompletedJoin> completed =
                publicJoins.complete(player.getUniqueId());
        if (completed.isEmpty()) {
            player.sendMessage(Component.text(
                    "That game is no longer available.",
                    NamedTextColor.RED));
            return false;
        }
        PublicGameJoinService.CompletedJoin join = completed.orElseThrow();
        removeBukkitTeamEntries(player);
        Team team = ensureTeam(
                scoreboardTeamName(join.team()),
                displayTeamName(join.team()),
                teamColor(join.team()));
        team.addEntry(player.getName());
        playerRoutes.transition(
                player.getUniqueId(),
                PlayerRoute.targeted(
                        PlayerContext.ACTIVE_GAME, join.gameId()));
        teleport(player, teamSpawn(join.team()));
        applyKit(player);
        spawnProtection.grant(
                player.getUniqueId(),
                publicRoutingSettings.spawnProtection());
        if (rankMatches != null
                && publicGame.rewardPolicy().awardsRankXp()) {
            rankMatches.joinMatch(
                    player.getUniqueId(), join.team(), Instant.now());
        }
        player.closeInventory();
        player.sendMessage(Component.text(
                "Entered the match as "
                        + displayTeamName(join.team()) + " "
                        + classFramework.registry().require(join.classId())
                        .metadata().displayName() + ".",
                teamColor(join.team())));
        updatePublicAbandonment();
        updateSidebar();
        return true;
    }

    private Set<TeamId> alivePublicTeams() {
        if (publicGame == null) {
            return Set.of();
        }
        Set<TeamId> alive = new HashSet<>();
        publicGame.nexuses().snapshot().forEach((team, nexus) -> {
            if (!nexus.destroyed()) {
                alive.add(team);
            }
        });
        return Set.copyOf(alive);
    }

    private void queueTeamSelection(
            Player player,
            UUID scopeId,
            TeamId requested
    ) {
        TeamQueueService.QueuePosition queued = teamQueues.enqueue(
                scopeId, player.getUniqueId(), requested);
        String teamName = displayTeamName(requested);
        player.sendMessage(Component.text(
                teamName + " Team is currently two players ahead. "
                        + "You are #" + queued.position()
                        + " in the " + teamName + " queue.",
                teamColor(requested)));
        player.sendActionBar(Component.text(
                teamName + " queue: #" + queued.position(),
                teamColor(requested)));
        updateSidebar();
    }

    /**
     * Admits FIFO queue heads whenever their chosen team falls within the
     * configured two-player window. Selection remains entirely player-owned.
     */
    private void processTeamQueues(UUID scopeId) {
        if (processingTeamQueues || scopeId == null) {
            return;
        }
        processingTeamQueues = true;
        try {
            boolean progressed;
            do {
                progressed = false;
                for (TeamId team : List.of(TeamId.RED, TeamId.BLUE)) {
                    Optional<TeamQueueService.QueuedPlayer> next =
                            teamQueues.peek(scopeId, team);
                    if (next.isEmpty()) {
                        continue;
                    }
                    TeamQueueService.QueuedPlayer queued =
                            next.orElseThrow();
                    Player player = Bukkit.getPlayer(queued.playerId());
                    if (player == null || !player.isOnline()) {
                        teamQueues.admit(queued);
                        progressed = true;
                        continue;
                    }
                    QueueAdmission admission = evaluateQueuedAdmission(
                            scopeId, queued);
                    if (admission == QueueAdmission.WAIT) {
                        continue;
                    }
                    teamQueues.admit(queued);
                    progressed = true;
                    if (admission == QueueAdmission.INVALID) {
                        player.sendMessage(Component.text(
                                "Your team queue entry is no longer valid.",
                                NamedTextColor.RED));
                        continue;
                    }
                    admitQueuedPlayer(scopeId, player, team);
                }
            } while (progressed);
        } finally {
            processingTeamQueues = false;
        }
    }

    private QueueAdmission evaluateQueuedAdmission(
            UUID scopeId,
            TeamQueueService.QueuedPlayer queued
    ) {
        TeamAdmissionPolicy.Decision decision;
        if (publicVoting.matches(scopeId)) {
            decision = teamAdmission.evaluate(
                    queued.team(),
                    publicVoting.selectedTeam(queued.playerId()),
                    publicVoting.teamSizes(),
                    Set.of(TeamId.RED, TeamId.BLUE),
                    publicVoting.current()
                            .map(voting -> Math.max(
                                    0,
                                    voting.participants().size() - 1))
                            .orElse(0),
                    publicRoutingSettings.maximumParticipants());
        } else if (publicGame != null
                && publicGame.id().equals(scopeId)) {
            if (publicGame.lifecycle() == GameLifecycleState.RUNNING) {
                Map<TeamId, Integer> sizes = new EnumMap<>(
                        publicGame.teams().teamSizes());
                publicJoins.stagedTeamSizes(scopeId).forEach(
                        (team, count) ->
                                sizes.merge(team, count, Integer::sum));
                decision = teamAdmission.evaluate(
                        queued.team(),
                        publicJoins.session(queued.playerId())
                                .flatMap(PublicGameJoinService.Session::team),
                        sizes,
                        alivePublicTeams(),
                        Math.max(
                                0,
                                publicGame.participants().size()
                                        - (publicJoins.session(
                                        queued.playerId()).isPresent()
                                        ? 1 : 0)),
                        publicRoutingSettings.maximumParticipants());
            } else if (publicGame.lifecycle()
                    == GameLifecycleState.LOBBY
                    || publicGame.lifecycle()
                    == GameLifecycleState.COUNTDOWN) {
                decision = teamAdmission.evaluate(
                        queued.team(),
                        publicGame.teams().teamOf(queued.playerId()),
                        publicGame.teams().teamSizes(),
                        publicGame.teams().configuredTeams(),
                        publicGame.participants().size(),
                        publicRoutingSettings.maximumParticipants());
            } else {
                return QueueAdmission.INVALID;
            }
        } else {
            return QueueAdmission.INVALID;
        }
        if (decision.accepted()) {
            return QueueAdmission.ADMIT;
        }
        return decision.denial()
                == TeamAdmissionPolicy.Denial.TEAM_QUEUE_REQUIRED
                || decision.denial()
                == TeamAdmissionPolicy.Denial.GAME_FULL
                ? QueueAdmission.WAIT
                : QueueAdmission.INVALID;
    }

    private void admitQueuedPlayer(
            UUID scopeId,
            Player player,
            TeamId team
    ) {
        if (publicVoting.matches(scopeId)) {
            if (publicVoting.selectTeam(player.getUniqueId(), team)) {
                player.sendMessage(Component.text(
                        "A place opened on " + displayTeamName(team)
                                + " Team for the next game.",
                        teamColor(team)));
                openKitGui(player);
                updateSidebar();
            }
            return;
        }
        if (publicGame == null || !publicGame.id().equals(scopeId)) {
            return;
        }
        if (publicGame.lifecycle() == GameLifecycleState.RUNNING) {
            PublicGameJoinService.BeginResult begin =
                    publicJoins.beginQueued(player.getUniqueId(), publicGame);
            if (begin == PublicGameJoinService.BeginResult.STARTED
                    || begin
                    == PublicGameJoinService.BeginResult.ALREADY_STAGING) {
                playerRoutes.transition(
                        player.getUniqueId(),
                        PlayerRoute.targeted(
                                PlayerContext.GAME_STAGING, scopeId));
                teleport(player, votingSpawn());
                giveLobbyItems(player);
                selectLateJoinTeam(player, team);
            }
            return;
        }
        selectPregameTeam(player, team);
    }

    private enum QueueAdmission {
        ADMIT,
        WAIT,
        INVALID
    }

    private void sendTeamAdmissionDenied(
            Player player,
            TeamAdmissionPolicy.Denial denial
    ) {
        String message = switch (denial) {
            case GAME_FULL -> "That game is full.";
            case TEAM_ELIMINATED ->
                    "That team's Nexus has been destroyed.";
            case TEAM_QUEUE_REQUIRED ->
                    "That team has reached its current size limit.";
            case NONE -> throw new IllegalArgumentException(
                    "NONE is not a denied admission");
        };
        player.sendMessage(Component.text(message, NamedTextColor.RED));
    }

    static String scoreboardTeamName(TeamId team) {
        return switch (Objects.requireNonNull(team, "team")) {
            case RED -> RED_TEAM;
            case BLUE -> BLUE_TEAM;
            case YELLOW -> "annihilation_yellow";
            case GREEN -> "annihilation_green";
        };
    }

    private static String displayTeamName(TeamId team) {
        return switch (Objects.requireNonNull(team, "team")) {
            case RED -> "Red";
            case BLUE -> "Blue";
            case YELLOW -> "Yellow";
            case GREEN -> "Green";
        };
    }

    private static NamedTextColor teamColor(TeamId team) {
        return switch (Objects.requireNonNull(team, "team")) {
            case RED -> NamedTextColor.RED;
            case BLUE -> NamedTextColor.BLUE;
            case YELLOW -> NamedTextColor.YELLOW;
            case GREEN -> NamedTextColor.GREEN;
        };
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (mapWorkshops != null
                && mapWorkshops.isWorkshopWorld(event.getBlock().getWorld())) {
            return;
        }
        Location blockLocation = event.getBlock().getLocation();
        if (isTemporaryBlock(blockLocation)) {
            event.setCancelled(true);
            return;
        }

        Optional<GameInstance> hostedOwner = gameInstances
                .findByWorld(event.getBlock().getWorld().getName())
                .filter(game -> game.category() == GameCategory.HOSTED);
        TeamId hostedNexus = hostedOwner
                .map(game -> getNexusAt(game, blockLocation))
                .orElse(null);
        NexusTeam earlyNexus = getNexusAt(blockLocation);
        if (earlyNexus == null && hostedNexus == null
                && !hasDesiredTool(event.getBlock(),
                event.getPlayer().getInventory().getItemInMainHand())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text(
                    "Use the correct tool to break this block.", NamedTextColor.RED));
            return;
        }

        if (hostedNexus != null) {
            event.setCancelled(true);
            GameInstance game = hostedOwner.orElseThrow();
            if (game.lifecycle() != GameLifecycleState.RUNNING
                    || hostedRuntime == null
                    || !hostedRuntime.active(game.id())) {
                event.getPlayer().sendActionBar(Component.text(
                        "The Hosted game has not started.",
                        NamedTextColor.YELLOW));
                return;
            }
            HostedMatchRuntimeService.NexusHit hit =
                    hostedRuntime.damageNexus(
                            game,
                            event.getPlayer().getUniqueId(),
                            hostedNexus);
            switch (hit.status()) {
                case OWN_NEXUS -> event.getPlayer().sendActionBar(
                        Component.text(
                                "You cannot damage your own Nexus.",
                                NamedTextColor.RED));
                case PHASE_PROTECTED -> event.getPlayer().sendActionBar(
                        Component.text(
                                "Nexuses cannot be damaged during Phase 1.",
                                NamedTextColor.YELLOW));
                case ALREADY_DESTROYED -> event.getPlayer().sendActionBar(
                        Component.text(
                                "That Nexus is already destroyed.",
                                NamedTextColor.GRAY));
                case DAMAGED -> {
                    // Presentation and victory cleanup are emitted by
                    // the owning Hosted runtime.
                }
            }
            return;
        }

        Optional<MapActionRegionPolicy.Decision> breakRegion =
                mapActionDecision(blockLocation);
        if (earlyNexus == null
                && breakRegion.filter(decision ->
                !decision.breakAllowed()).isPresent()) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text(
                    "You can't break blocks here.",
                    NamedTextColor.RED));
            return;
        }

        if (handleGravelBreak(event)) {
            return;
        }

        if (handleMelonBreak(event, blockLocation)) {
            return;
        }

        NexusTeam nexus = getNexusAt(blockLocation);
        if (nexus == null) {
            if (handleLogBreak(event, blockLocation)) {
                return;
            }

            if (handleOreBreak(event, blockLocation)) {
                return;
            }

            runningGameFor(event.getPlayer()).ifPresent(game ->
                    trackPublicBlockChange(
                            game, blockLocation,
                            event.getBlock().getBlockData()));
            return;
        }

        event.setCancelled(true);

        if (roundState() != RoundState.RUNNING) {
            event.getPlayer().sendMessage(Component.text("The game has not started yet.", NamedTextColor.YELLOW));
            return;
        }

        Player player = event.getPlayer();
        boolean redPlayer = isOnTeam(player, RED_TEAM);
        boolean bluePlayer = isOnTeam(player, BLUE_TEAM);

        if (!redPlayer && !bluePlayer) {
            player.sendMessage(Component.text("Join a team before attacking a Nexus.", NamedTextColor.YELLOW));
            return;
        }

        if ((nexus == NexusTeam.RED && redPlayer) || (nexus == NexusTeam.BLUE && bluePlayer)) {
            player.sendMessage(Component.text("You cannot damage your own Nexus.", NamedTextColor.RED));
            return;
        }

        GamePhase phase = classFramework.phases().current().orElse(GamePhase.PHASE_1);
        if (!phase.nexusVulnerable()) {
            player.sendActionBar(Component.text(
                    "Nexuses cannot be damaged during Phase 1.", NamedTextColor.YELLOW));
            return;
        }

        damageNexus(nexus, player);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (mapWorkshops != null
                && mapWorkshops.isWorkshopWorld(
                event.getBlockPlaced().getWorld())) {
            return;
        }
        Material placed = event.getItemInHand().getType();
        if (isOreBlock(placed)
                && isArenaWorld(event.getBlockPlaced().getLocation())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text(
                    "Ore blocks cannot be placed during a match.",
                    NamedTextColor.RED));
            return;
        }
        if (Tag.LOGS.isTagged(placed)
                && classFramework.itemTagger().identify(event.getItemInHand()).isEmpty()) {
            event.setCancelled(true);
            convertHeldLogsToPlanks(event.getPlayer());
            return;
        }

        if (mapActionDecision(event.getBlockPlaced().getLocation())
                .filter(decision -> !decision.placeAllowed())
                .isPresent()) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text("You can't place blocks here.", NamedTextColor.RED));
            return;
        }

        Optional<GameInstance> placedGame = gameInstances.findByWorld(
                event.getBlockPlaced().getWorld().getName());
        boolean runningGame = placedGame
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING)
                .isPresent();
        if (!runningGame && roundState() != RoundState.RUNNING) {
            return;
        }

        int maximumBuildY = arenaMap(
                event.getBlockPlaced().getLocation())
                .map(GameMapDefinition::maximumBuildY)
                .orElse(mapSettings.activeMap().maximumBuildY());
        if (event.getBlockPlaced().getY() > maximumBuildY) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text(
                    "You can't build above Y:" + maximumBuildY + ".",
                    NamedTextColor.RED));
            return;
        }

        if (isOutsideArenaBounds(event.getBlockPlaced().getLocation())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text("You can't build outside the map.", NamedTextColor.RED));
            return;
        }

        trackRoundBlockChange(event.getBlockPlaced().getLocation(), event.getBlockReplacedState().getBlockData());
    }

    @EventHandler
    public void onBlockFromTo(BlockFromToEvent event) {
        Material type = event.getBlock().getType();
        if (type != Material.WATER
                || !isArenaWorld(event.getBlock().getLocation())) {
            return;
        }

        MapActionRegionPolicy.Decision source = mapActionDecision(
                event.getBlock().getLocation()).orElse(null);
        MapActionRegionPolicy.Decision target = mapActionDecision(
                event.getToBlock().getLocation()).orElse(null);
        if (source == null || target == null
                || !mapActionRegions.waterFlowAllowed(
                source, target)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onWaterBucketEmpty(PlayerBucketEmptyEvent event) {
        if (event.getBucket() == Material.WATER_BUCKET
                && isArenaWorld(event.getBlock().getLocation())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text(
                    "Water buckets cannot be emptied during a match.",
                    NamedTextColor.RED));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onWaterBucketDispense(BlockDispenseEvent event) {
        if (event.getItem().getType() == Material.WATER_BUCKET
                && isArenaWorld(event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBlockPhysics(BlockPhysicsEvent event) {
        if (roundState() != RoundState.RUNNING || event.getBlock().getType() != Material.GRAVEL) {
            return;
        }

        if (isArenaWorld(event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onFarmlandTrample(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL
                && event.getClickedBlock() != null
                && event.getClickedBlock().getType()
                == Material.FARMLAND
                && isArenaWorld(
                event.getClickedBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntityFarmlandTrample(
            EntityChangeBlockEvent event
    ) {
        if (event.getBlock().getType() == Material.FARMLAND
                && event.getTo() == Material.DIRT
                && isArenaWorld(event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(
            priority = EventPriority.MONITOR,
            ignoreCancelled = true)
    public void onCropGrow(BlockGrowEvent event) {
        if (cropGrowthSettings == null
                || !cropGrowthSettings.accelerates(
                event.getNewState().getType())
                || !(event.getNewState().getBlockData()
                instanceof Ageable grown)
                || grown.getAge() >= grown.getMaximumAge()
                || gameInstances.findByWorld(
                        event.getBlock().getWorld().getName())
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING)
                .isEmpty()) {
            return;
        }
        int expectedAge = grown.getAge();
        Bukkit.getScheduler().runTask(this, () -> {
            Block block = event.getBlock();
            if (!cropGrowthSettings.accelerates(
                    block.getType())
                    || !(block.getBlockData()
                    instanceof Ageable current)
                    || current.getAge() != expectedAge
                    || current.getAge()
                    >= current.getMaximumAge()) {
                return;
            }
            current.setAge(Math.min(
                    current.getMaximumAge(),
                    current.getAge()
                            + cropGrowthSettings.growthMultiplier() - 1));
            block.setBlockData(current, false);
        });
    }

    private static boolean isOreBlock(Material material) {
        return material != null
                && material.isBlock()
                && material.name().endsWith("_ORE");
    }

    private boolean handleLogBreak(BlockBreakEvent event, Location blockLocation) {
        GameInstance game = runningGameFor(event.getPlayer())
                .orElse(null);
        if (game == null) {
            return false;
        }

        Material material = event.getBlock().getType();
        if (!Tag.LOGS.isTagged(material)) {
            return false;
        }

        Location key = blockLocation.toBlockLocation();
        event.setCancelled(true);
        trackPublicBlockChange(
                game, event.getBlock().getLocation(),
                event.getBlock().getBlockData());
        respawningOres.put(key, material);
        publishResourceMiningRule(event.getPlayer(), key);
        event.getBlock().setType(Material.AIR);
        classFramework.logRewards().award(event.getPlayer(), oakLogVariant(material), 1);
        classFramework.resourceExperience().award(event.getPlayer(), 1);

        scheduleGameLater(game, Duration.ofSeconds(10), () -> {
            Material logType = respawningOres.remove(key);
            World world = key.getWorld();
            if (logType == null || world == null) {
                return;
            }
            if (world.getBlockAt(key).getType() == Material.AIR) {
                world.getBlockAt(key).setType(logType);
            }
        });

        return true;
    }

    private Material getLogPlanks(Material log) {
        String name = log.name();
        if (name.contains("SPRUCE"))
            return Material.SPRUCE_PLANKS;
        if (name.contains("BIRCH"))
            return Material.BIRCH_PLANKS;
        if (name.contains("JUNGLE"))
            return Material.JUNGLE_PLANKS;
        if (name.contains("DARK_OAK"))
            return Material.DARK_OAK_PLANKS;
        if (name.contains("ACACIA"))
            return Material.ACACIA_PLANKS;
        if (name.contains("MANGROVE"))
            return Material.MANGROVE_PLANKS;
        if (name.contains("CHERRY"))
            return Material.CHERRY_PLANKS;
        if (name.contains("BAMBOO"))
            return Material.BAMBOO_PLANKS;
        if (name.contains("CRIMSON"))
            return Material.CRIMSON_PLANKS;
        if (name.contains("WARPED"))
            return Material.WARPED_PLANKS;
        return Material.OAK_PLANKS; // Oak logs, oak wood, any future wood defaults to oak
    }

    static Material oakLogVariant(Material material) {
        String name = material.name();
        if (name.startsWith("STRIPPED_") && (name.endsWith("_WOOD") || name.endsWith("_HYPHAE"))) {
            return Material.STRIPPED_OAK_WOOD;
        }
        if (name.startsWith("STRIPPED_")) {
            return Material.STRIPPED_OAK_LOG;
        }
        if (name.endsWith("_WOOD") || name.endsWith("_HYPHAE")) {
            return Material.OAK_WOOD;
        }
        return Material.OAK_LOG;
    }

    private boolean handleGravelBreak(BlockBreakEvent event) {
        Location key = event.getBlock().getLocation().toBlockLocation();
        GameInstance game = runningGameFor(event.getPlayer())
                .orElse(null);
        if (game == null
                || event.getBlock().getType() != Material.GRAVEL) {
            return false;
        }

        event.setCancelled(true);
        trackPublicBlockChange(
                game, event.getBlock().getLocation(),
                event.getBlock().getBlockData());
        respawningOres.put(key, Material.GRAVEL);
        publishResourceMiningRule(event.getPlayer(), key);
        event.getBlock().setType(Material.COBBLESTONE);
        giveGravelReward(event.getPlayer());

        scheduleGameLater(game, Duration.ofSeconds(10), () -> {
            Material originalType = respawningOres.remove(key);
            World world = key.getWorld();
            if (originalType == null || world == null) {
                return;
            }

            if (world.getBlockAt(key).getType() == Material.COBBLESTONE) {
                world.getBlockAt(key).setType(originalType);
            }
        });

        return true;
    }

    private void giveGravelReward(Player player) {
        Material reward = getRandomGravelReward();
        if (reward != null) {
            int amount = ThreadLocalRandom.current().nextInt(1, 5);
            player.getInventory().addItem(new ItemStack(reward, amount));
        }
        classFramework.resourceExperience().award(player, 1);
    }

    private Material getRandomGravelReward() {
        if (ThreadLocalRandom.current().nextDouble() >= 0.65D) {
            return null;
        }

        Material[] rewards = {
                Material.FLINT,
                Material.BONE,
                Material.FEATHER,
                Material.STRING
        };
        return rewards[ThreadLocalRandom.current().nextInt(rewards.length)];
    }

    private boolean handleMelonBreak(BlockBreakEvent event, Location blockLocation) {
        Location key = blockLocation.toBlockLocation();
        GameInstance game = runningGameFor(event.getPlayer())
                .orElse(null);
        if (game == null
                || event.getBlock().getType() != Material.MELON) {
            return false;
        }

        event.setCancelled(true);
        trackPublicBlockChange(
                game, event.getBlock().getLocation(),
                event.getBlock().getBlockData());
        respawningOres.put(key, Material.MELON);
        publishResourceMiningRule(event.getPlayer(), key);
        event.getBlock().setType(Material.AIR);
        int slices = ThreadLocalRandom.current().nextInt(4, 10);
        event.getPlayer().getInventory().addItem(new ItemStack(Material.MELON_SLICE, slices));

        scheduleGameLater(game, Duration.ofSeconds(10), () -> {
            Material originalType = respawningOres.remove(key);
            World world = key.getWorld();
            if (originalType == null || world == null) {
                return;
            }

            if (world.getBlockAt(key).getType() == Material.AIR) {
                world.getBlockAt(key).setType(originalType);
            }
        });

        return true;
    }

    private boolean handleOreBreak(BlockBreakEvent event, Location blockLocation) {
        Location key = blockLocation.toBlockLocation();
        GameInstance game = runningGameFor(event.getPlayer())
                .orElse(null);
        if (game == null) {
            return false;
        }

        Material originalType = event.getBlock().getType();
        long respawnTicks = getOreRespawnTicks(originalType);
        if (respawnTicks <= 0L) {
            return false;
        }

        event.setCancelled(true);

        Player player = event.getPlayer();
        if (!hasRequiredPickaxe(player, originalType)) {
            player.sendActionBar(Component.text(
                    "Requires a " + getRequiredPickaxeName(originalType) + " or better.", NamedTextColor.RED));
            return true;
        }

        trackPublicBlockChange(
                game, event.getBlock().getLocation(),
                event.getBlock().getBlockData());
        respawningOres.put(key, originalType);
        publishResourceMiningRule(player, key);
        event.getBlock().setType(Material.COBBLESTONE);
        giveOreReward(player, originalType);

        scheduleGameLater(
                game,
                Duration.ofMillis(respawnTicks * 50L),
                () -> {
            Material oreType = respawningOres.remove(key);
            World world = key.getWorld();
            if (oreType == null || world == null) {
                return;
            }

            if (classFramework != null) {
                classFramework.onResourceRegeneration(key);
            }
            if (world.getBlockAt(key).getType() == Material.COBBLESTONE) {
                world.getBlockAt(key).setType(oreType);
            }
                });

        return true;
    }

    private boolean isTemporaryBlock(Location location) {
        return respawningOres.containsKey(location.toBlockLocation());
    }

    private void publishResourceMiningRule(Player player, Location block) {
        AnticheatIntegration anticheat = getServer().getServicesManager().load(AnticheatIntegration.class);
        if (anticheat == null || block.getWorld() == null) return;
        String classId = anticheatClassId(player);
        anticheat.registerMiningModifier(new dev.annihilation.anticheat.api.MiningModifierRequest(
                new PlayerKey(player.getUniqueId()),
                new dev.annihilation.anticheat.api.ActionSource(getName(),
                        classId + "_resource_regeneration", anticheatMatchId),
                new dev.annihilation.anticheat.api.ActionLifetime(java.time.Duration.ofSeconds(2)),
                dev.annihilation.anticheat.api.MiningModifierType.RESOURCE_REGENERATION,
                new dev.annihilation.anticheat.api.WorldKey(block.getWorld().getKey().toString()),
                block.getBlockX(), block.getBlockY(), block.getBlockZ(), 1.0D,
                "Annihilation infinite resource node replaces the mined block"));
    }

    private void convertHeldLogsToPlanks(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || !Tag.LOGS.isTagged(hand.getType())) {
            return;
        }

        Material planks = getLogPlanks(hand.getType());
        int logCount = hand.getAmount();
        player.getInventory().setItemInMainHand(null);
        player.getInventory().addItem(new ItemStack(planks, logCount * 4));
        player.sendActionBar(Component.text("Converted logs to planks.", NamedTextColor.GREEN));
    }

    private boolean areOnSamePluginTeam(Player first, Player second) {
        if (classFramework != null) {
            return classFramework.teams().areAllies(
                    first.getUniqueId(), second.getUniqueId());
        }
        return (isOnTeam(first, RED_TEAM) && isOnTeam(second, RED_TEAM))
                || (isOnTeam(first, BLUE_TEAM) && isOnTeam(second, BLUE_TEAM));
    }

    private boolean areEnemyPluginTeams(Player first, Player second) {
        if (classFramework != null) {
            return classFramework.teams().areEnemies(
                    first.getUniqueId(), second.getUniqueId());
        }
        return (isOnTeam(first, RED_TEAM) && isOnTeam(second, BLUE_TEAM))
                || (isOnTeam(first, BLUE_TEAM) && isOnTeam(second, RED_TEAM));
    }

    private void startFairyArmorSync() {
        if (fairyArmorTask != null) {
            fairyArmorTask.cancel();
        }

        fairyArmorTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                syncFairyArmorHealth(player);
            }
        }, 20L, 20L);
    }

    private void giveOreReward(Player player, Material oreType) {
        Material rewardType = getOreRewardMaterial(oreType);
        if (hasAutoSmelt(player.getInventory().getItemInMainHand())) {
            rewardType = getAutoSmeltRewardMaterial(oreType);
        }
        classFramework.oreRewards().award(player, oreType, rewardType, 1);
        classFramework.resourceExperience().award(player, getOreXp(oreType));
    }

    private Material getOreRewardMaterial(Material oreType) {
        return switch (oreType) {
            case COAL_ORE, DEEPSLATE_COAL_ORE -> Material.COAL;
            case IRON_ORE, DEEPSLATE_IRON_ORE -> Material.RAW_IRON;
            case GOLD_ORE, DEEPSLATE_GOLD_ORE -> Material.RAW_GOLD;
            case REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE -> Material.REDSTONE;
            case LAPIS_ORE, DEEPSLATE_LAPIS_ORE -> Material.LAPIS_LAZULI;
            case DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE -> Material.DIAMOND;
            case EMERALD_ORE, DEEPSLATE_EMERALD_ORE -> Material.EMERALD;
            default -> oreType;
        };
    }

    private Material getAutoSmeltRewardMaterial(Material oreType) {
        return switch (oreType) {
            case IRON_ORE, DEEPSLATE_IRON_ORE -> Material.IRON_INGOT;
            case GOLD_ORE, DEEPSLATE_GOLD_ORE -> Material.GOLD_INGOT;
            default -> getOreRewardMaterial(oreType);
        };
    }

    private long getOreRespawnTicks(Material material) {
        return switch (material) {
            case COAL_ORE, DEEPSLATE_COAL_ORE -> 10L * 20L;
            case IRON_ORE, DEEPSLATE_IRON_ORE -> 15L * 20L;
            case GOLD_ORE, DEEPSLATE_GOLD_ORE,
                    REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE,
                    LAPIS_ORE, DEEPSLATE_LAPIS_ORE ->
                20L * 20L;
            case DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE,
                    EMERALD_ORE, DEEPSLATE_EMERALD_ORE ->
                30L * 20L;
            default -> 0L;
        };
    }

    private int getOreXp(Material oreType) {
        // Local balance override: ore experience is half of the original progression table.
        return switch (oreType) {
            case COAL_ORE, DEEPSLATE_COAL_ORE -> 5;
            case IRON_ORE, DEEPSLATE_IRON_ORE -> 10;
            case GOLD_ORE, DEEPSLATE_GOLD_ORE -> 10;
            case REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE -> 10;
            case LAPIS_ORE, DEEPSLATE_LAPIS_ORE -> 10;
            case DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE -> 15;
            case EMERALD_ORE, DEEPSLATE_EMERALD_ORE -> 17;
            default -> 1;
        };
    }

    private boolean hasDesiredTool(Block block, ItemStack item) {
        Material material = block.getType();
        Material tool = item == null ? Material.AIR : item.getType();
        return hasDesiredTool(material, tool, getNexusAt(block.getLocation()) != null);
    }

    static boolean hasDesiredTool(Material material, Material tool, boolean nexus) {
        if (Tag.LOGS.isTagged(material) || Tag.PLANKS.isTagged(material) || nexus) {
            return true;
        }
        if (material == Material.COBWEB) {
            return tool == Material.SHEARS || tool.name().endsWith("_SWORD");
        }
        if (Tag.LEAVES.isTagged(material) && tool.name().endsWith("_SWORD")) {
            return true;
        }
        if (Tag.MINEABLE_PICKAXE.isTagged(material)) {
            return tool.name().endsWith("_PICKAXE");
        }
        if (Tag.MINEABLE_SHOVEL.isTagged(material)) {
            return tool.name().endsWith("_SHOVEL");
        }
        if (Tag.MINEABLE_AXE.isTagged(material)) {
            return tool.name().endsWith("_AXE");
        }
        if (Tag.MINEABLE_HOE.isTagged(material)) {
            return tool.name().endsWith("_HOE");
        }
        return true;
    }

    private boolean hasRequiredPickaxe(Player player, Material oreType) {
        Material tool = player.getInventory().getItemInMainHand().getType();
        return switch (oreType) {
            case IRON_ORE, DEEPSLATE_IRON_ORE ->
                tool == Material.STONE_PICKAXE || tool == Material.IRON_PICKAXE
                        || tool == Material.DIAMOND_PICKAXE || tool == Material.NETHERITE_PICKAXE;
            case GOLD_ORE, DEEPSLATE_GOLD_ORE,
                    REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE,
                    LAPIS_ORE, DEEPSLATE_LAPIS_ORE,
                    DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE,
                    EMERALD_ORE, DEEPSLATE_EMERALD_ORE ->
                tool == Material.IRON_PICKAXE
                        || tool == Material.DIAMOND_PICKAXE || tool == Material.NETHERITE_PICKAXE;
            default -> true; // Coal and others: any tool is fine
        };
    }

    private String getRequiredPickaxeName(Material oreType) {
        return switch (oreType) {
            case IRON_ORE, DEEPSLATE_IRON_ORE -> "Stone Pickaxe";
            case GOLD_ORE, DEEPSLATE_GOLD_ORE,
                    REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE,
                    LAPIS_ORE, DEEPSLATE_LAPIS_ORE,
                    DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE,
                    EMERALD_ORE, DEEPSLATE_EMERALD_ORE ->
                "Iron Pickaxe";
            default -> "Pickaxe";
        };
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getType() == InventoryType.BREWING
                && event.getRawSlot() == 4) {
            event.setCancelled(true);
            ensureBrewingFuel(event.getView().getTopInventory());
            return;
        }
        if (event.getInventory().getHolder() instanceof ShopGuiHolder) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) {
                handleShopClick(player, event.getCurrentItem());
            }
            return;
        }

        if (event.getInventory().getHolder()
                instanceof TeamGuiHolder holder) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player
                    && event.getRawSlot() >= 0
                    && event.getRawSlot()
                    < event.getView().getTopInventory().getSize()
                    && holder.viewerId().equals(
                    player.getUniqueId())) {
                if (holder.gameId() != null) {
                    GameInstance current = gameInstances.find(
                            holder.gameId()).orElse(null);
                    if (current == null
                            || current.uiRevision()
                            != holder.revision()) {
                        if (current != null
                                && hostedGuiUpdates != null) {
                            hostedGuiUpdates.refreshNow(
                                    player.getUniqueId(),
                                    current.uiRevision());
                        }
                        player.sendActionBar(Component.text(
                                "Team availability changed. "
                                        + "The menu was refreshed.",
                                NamedTextColor.YELLOW));
                        player.playSound(
                                player.getLocation(),
                                Sound.ENTITY_VILLAGER_NO,
                                0.5F,
                                1.0F);
                        return;
                    }
                }
                handleTeamClick(player, event.getRawSlot());
            }
            return;
        }

        if (event.getInventory().getHolder() instanceof MapVoteGuiHolder) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) {
                handleMapVoteClick(player, event.getCurrentItem());
            }
            return;
        }

        if (event.getInventory().getHolder() instanceof CosmeticsGuiHolder holder) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) {
                handleCosmeticsClick(player, holder.category, event.getSlot());
            }
            return;
        }

        if (event.getInventory().getHolder() instanceof StatsGuiHolder) {
            event.setCancelled(true);
            return;
        }

        if (event.getInventory().getHolder() instanceof BossLootGuiHolder) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player
                    && event.getRawSlot() < event.getView().getTopInventory().getSize()) {
                handleBossLootClick(player, event.getInventory().getHolder(), event.getSlot());
            }
            return;
        }

        if (event.getInventory().getHolder() instanceof PreferencesKitGuiHolder) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) {
                handlePreferencesKitClick(player, event.getCurrentItem());
            }
            return;
        }

        if (event.getInventory().getHolder() instanceof PreferencesLayoutHolder holder) {
            if (event.getRawSlot() >= event.getView().getTopInventory().getSize()
                    || event.isShiftClick()
                    || event.getClick() == ClickType.DROP
                    || event.getClick() == ClickType.CONTROL_DROP
                    || event.getHotbarButton() >= 0
                    || (event.getCursor() != null && !event.getCursor().getType().isAir()
                            && getKitItemId(event.getCursor()) == null)) {
                event.setCancelled(true);
            }
            return;
        }

        if (event.getInventory().getHolder() instanceof KitGuiHolder) {
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player player)) {
                return;
            }
            ItemStack clicked = event.getCurrentItem();
            ClassId classId = getMenuClassId(clicked);
            if (classId != null) {
                selectClass(player, classId);
                player.closeInventory();
            }
            return;
        }

        // Prevent manually removing lapis from the enchanting table lapis slot
        if (event.getInventory().getType() == InventoryType.ENCHANTING && event.getRawSlot() == 1) {
            event.setCancelled(true);
            return;
        }

        if (event.getWhoClicked() instanceof Player player) {
            int hotbarButton = event.getHotbarButton();
            int topInventorySize = event.getView().getTopInventory().getSize();
            boolean externalInventoryOpen = event.getView().getTopInventory().getType() != InventoryType.CRAFTING;
            if (externalInventoryOpen) {
                boolean movingKitItemIntoTop = event.getRawSlot() < topInventorySize
                        && (isKitDefaultItem(event.getCursor())
                                || (event.getHotbarButton() >= 0
                                        && isKitDefaultItem(player.getInventory().getItem(event.getHotbarButton())))
                                || (event.getClick() == ClickType.SWAP_OFFHAND
                                        && isKitDefaultItem(player.getInventory().getItemInOffHand())));
                boolean shiftMovingKitItem = event.isShiftClick() && isKitDefaultItem(event.getCurrentItem());
                if (movingKitItemIntoTop || shiftMovingKitItem) {
                    event.setCancelled(true);
                    player.sendActionBar(Component.text("Kit items stay in your inventory.", NamedTextColor.GRAY));
                    return;
                }
            }

            if (event.isShiftClick()
                    && isKitAbilityItem(event.getCurrentItem())
                    && event.getView().getTopInventory().getType() != InventoryType.CRAFTING) {
                event.setCancelled(true);
                player.sendActionBar(Component.text("Ability items stay in your inventory.", NamedTextColor.GRAY));
                return;
            }

            if (isKitAbilityItem(event.getCurrentItem()) || isKitAbilityItem(event.getCursor())) {
                if (!isPlayerInventorySlot(event.getRawSlot(), event.getView().getTopInventory().getSize())) {
                    event.setCancelled(true);
                    player.sendActionBar(Component.text("Ability items stay in your inventory.", NamedTextColor.GRAY));
                    return;
                }
            }

            if (hotbarButton >= 0
                    && isKitAbilityItem(player.getInventory().getItem(hotbarButton))
                    && !isPlayerInventorySlot(event.getRawSlot(), event.getView().getTopInventory().getSize())) {
                event.setCancelled(true);
                player.sendActionBar(Component.text("Ability items stay in your inventory.", NamedTextColor.GRAY));
                return;
            }

            if (event.getClick() == ClickType.SWAP_OFFHAND
                    && isKitAbilityItem(player.getInventory().getItemInOffHand())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getType() == InventoryType.BREWING
                && event.getRawSlots().contains(4)) {
            event.setCancelled(true);
            ensureBrewingFuel(event.getView().getTopInventory());
            return;
        }
        if (event.getInventory().getHolder() instanceof BossLootGuiHolder) {
            event.setCancelled(true);
            return;
        }

        if (event.getInventory().getHolder() instanceof PreferencesLayoutHolder) {
            int topInventorySize = event.getView().getTopInventory().getSize();
            for (int rawSlot : event.getRawSlots()) {
                if (rawSlot >= topInventorySize) {
                    event.setCancelled(true);
                    return;
                }
            }
        }

        if (isKitAbilityItem(event.getOldCursor())) {
            int topInventorySize = event.getView().getTopInventory().getSize();
            for (int rawSlot : event.getRawSlots()) {
                if (!isPlayerInventorySlot(rawSlot, topInventorySize)) {
                    event.setCancelled(true);
                    return;
                }
            }
        }

        if (isKitDefaultItem(event.getOldCursor())
                && event.getView().getTopInventory().getType() != InventoryType.CRAFTING) {
            int topInventorySize = event.getView().getTopInventory().getSize();
            for (int rawSlot : event.getRawSlots()) {
                if (rawSlot < topInventorySize) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }

    @EventHandler
    public void onCraftItem(CraftItemEvent event) {
        if (!(event.getInventory() instanceof CraftingInventory craftingInventory)) {
            return;
        }

        for (ItemStack item : craftingInventory.getMatrix()) {
            if (isKitDefaultItem(item)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getInventory().getType() == InventoryType.ENCHANTING) {
            fillEnchantLapis(event.getInventory());
        } else if (event.getInventory().getType() == InventoryType.BREWING) {
            ensureBrewingFuel(event.getInventory());
        }
    }

    @EventHandler
    public void onBrew(BrewEvent event) {
        ensureBrewingFuel(event.getContents());
        Bukkit.getScheduler().runTask(this, () -> ensureBrewingFuel(event.getContents()));
    }

    private void ensureBrewingFuel(Inventory inventory) {
        if (inventory instanceof BrewerInventory brewer) {
            brewer.setFuel(new ItemStack(Material.BLAZE_POWDER, 64));
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof KitGuiHolder
                && event.getPlayer() instanceof Player player
                && classPortals != null
                && classPortals.awaitingSelection(
                player.getUniqueId())) {
            classPortals.cancelSelection(player.getUniqueId());
            return;
        }

        if (event.getInventory().getHolder() instanceof PreferencesLayoutHolder holder
                && event.getPlayer() instanceof Player player) {
            saveKitLayout(player, holder.classId, event.getInventory());
            return;
        }

        if (event.getInventory().getType() == InventoryType.ENCHANTING) {
            event.getInventory().setItem(1, null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEnchantItem(EnchantItemEvent event) {
        if (isKitDefaultItem(event.getItem())) {
            event.setCancelled(true);
            event.getEnchanter().sendActionBar(Component.text("Kit items cannot be enchanted.", NamedTextColor.RED));
            return;
        }

        int fullLevelCost = EnchantingLevelCharge.fullCost(
                event.getExpLevelCost());
        Player enchanter = event.getEnchanter();
        int startingLevel = enchanter.getLevel();
        float startingProgress = enchanter.getExp();
        if (startingLevel < fullLevelCost) {
            event.setCancelled(true);
            enchanter.sendActionBar(Component.text("Not enough levels.", NamedTextColor.RED));
            return;
        }

        if (enchanter.getGameMode() != GameMode.CREATIVE) {
            chargeSupplementalEnchantLevels(
                    enchanter, startingLevel, fullLevelCost, event.whichButton());
        }
        // Lapis is consumed when enchanting; restore it on the next tick
        Inventory inv = event.getInventory();
        ItemStack enchantedItem = event.getItem();
        Bukkit.getScheduler().runTask(this, () -> {
            if (event.isCancelled()) {
                if (enchanter.getGameMode() != GameMode.CREATIVE) {
                    enchanter.setLevel(startingLevel);
                    enchanter.setExp(startingProgress);
                }
                return;
            }
            maybeApplyCustomEnchant(enchanter, enchantedItem, fullLevelCost);
            fillEnchantLapis(inv);
        });
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        ItemStack result = event.getResult();
        if (result == null || result.getType().isAir()) {
            return;
        }

        ItemStack left = event.getInventory().getFirstItem();
        ItemStack right = event.getInventory().getSecondItem();
        if (left == null || right == null) {
            return;
        }

        if (isKitDefaultItem(left) || isKitDefaultItem(right)) {
            event.setResult(null);
            return;
        }

        boolean changed = false;
        if (isPickaxe(result.getType()) && (hasAutoSmelt(left) || hasAutoSmelt(right)) && !hasAutoSmelt(result)) {
            applyAutoSmelt(result);
            changed = true;
        }

        if (isThorWeapon(result.getType())) {
            int mergedThorLevel = mergeThorLevels(getThorLevel(left), getThorLevel(right));
            if (mergedThorLevel > getThorLevel(result)) {
                applyThor(result, mergedThorLevel);
                changed = true;
            }
        }

        if (isArmor(result.getType())) {
            int mergedReplenishLevel = mergeThorLevels(getReplenishLevel(left), getReplenishLevel(right));
            if (mergedReplenishLevel > getReplenishLevel(result)) {
                applyReplenish(result, mergedReplenishLevel);
                changed = true;
            }
        }

        if (changed) {
            event.setResult(result);
        }
    }

    private void fillEnchantLapis(Inventory inventory) {
        inventory.setItem(1, new ItemStack(Material.LAPIS_LAZULI, 64));
    }

    private void handleShopClick(Player player, ItemStack clicked) {
        ClassId classId = getMenuClassId(clicked);
        if (classId == null || classFramework.registry().find(classId).isEmpty()) {
            return;
        }

        ensureDefaultKits(player);
        if (canUseClass(player, classId)) {
            player.sendActionBar(Component.text("You already have "
                    + classFramework.registry().require(classId).metadata().displayName() + ".",
                    NamedTextColor.GREEN));
            return;
        }

        ClassMetadata metadata = classFramework.registry().require(classId).metadata();
        Integer cost = getPurchaseCost(metadata.unlockRequirement());
        if (cost == null) {
            player.sendMessage(Component.text(
                    metadata.displayName() + " unlocks with " + metadata.unlockRequirement().description() + ".",
                    NamedTextColor.RED));
            return;
        }

        if (!spendCurrency(player, cost)) {
            player.sendMessage(Component.text("Not enough XP. Need " + cost + " XP.", NamedTextColor.RED));
            player.sendActionBar(Component.text("Need " + cost + " XP", NamedTextColor.RED));
            return;
        }

        ownedClasses.get(player.getUniqueId()).add(classId);
        savePlayerData();
        player.closeInventory();
        player.sendMessage(Component.text("Purchased " + metadata.displayName() + " for " + cost + " XP.",
                NamedTextColor.GREEN));
        player.sendActionBar(Component.text("Purchased " + metadata.displayName()
                + " — choose it in a kit portal.", NamedTextColor.GREEN));
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (mapWorkshops != null
                && mapWorkshops.isWorkshopWorld(
                event.getPlayer().getWorld())) {
            return;
        }
        Action action = event.getAction();
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Player player = event.getPlayer();
        ItemStack heldItem = event.getItem();

        if (action == Action.RIGHT_CLICK_BLOCK
                && heldItem != null
                && heldItem.getType() == Material.GLASS_BOTTLE
                && event.getClickedBlock() != null
                && event.getClickedBlock().getType()
                == Material.WATER
                && isArenaWorld(event.getClickedBlock().getLocation())) {
            event.setCancelled(true);
            return;
        }

        if ((action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK)
                && heldItem != null
                && Tag.LOGS.isTagged(heldItem.getType())
                && classFramework.itemTagger().identify(heldItem).isEmpty()) {
            event.setCancelled(true);
            convertHeldLogsToPlanks(player);
            return;
        }

        if ((action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) && isLobbyItem(heldItem)) {
            event.setCancelled(true);
            Optional<GameInstance> hostedLobby = gameInstances
                    .findByPlayer(player.getUniqueId())
                    .filter(game -> game.category()
                            == GameCategory.HOSTED)
                    .filter(game -> game.lifecycle()
                            == GameLifecycleState.LOBBY);
            if (hostedLobby.isPresent()
                    && hostedLobbyItems != null
                    && hostedLobbyItems.activate(
                    player, hostedLobby.orElseThrow(), heldItem)) {
                return;
            }
            if (isInLobbyWorld(player)
                    && lobbyNavigationItems != null
                    && lobbyNavigationItems.activate(player, heldItem)) {
                return;
            }
            if (heldItem.getType() == Material.FEATHER) {
                openKitGui(player);
            } else if (heldItem.getType() == Material.NETHER_STAR
                    && !isInLobbyWorld(player)) {
                openTeamGui(player);
            } else if (heldItem.getType() == Material.FILLED_MAP) {
                openMapVoteGui(player);
            }
            return;
        }

        if ((action == Action.RIGHT_CLICK_BLOCK || action == Action.LEFT_CLICK_BLOCK)
                && event.getClickedBlock() != null) {
            if (mapActionDecision(event.getClickedBlock().getLocation())
                    .filter(decision -> !decision.interactionAllowed())
                    .isPresent()) {
                event.setCancelled(true);
                return;
            }
        }

        if (roundState() != RoundState.RUNNING) {
            return;
        }

        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        if (heldItem == null) {
            return;
        }

        if (getBossLootId(heldItem).equals(BossLootItem.FAIRY_PICKAXE.modelId)) {
            event.setCancelled(true);
            activateFairyHaste(player);
        }
    }

    @EventHandler
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || roundState() != RoundState.RUNNING) {
            return;
        }

        if (!(event.getRightClicked() instanceof Player target)) {
            return;
        }

        Player player = event.getPlayer();
        if (player.equals(target) || !areOnSamePluginTeam(player, target)) {
            return;
        }

        String bossLootId = getBossLootId(player.getInventory().getItemInMainHand());
        if (bossLootId.equals(BossLootItem.FAIRY_SWORD.modelId)) {
            event.setCancelled(true);
            activateFairyBlessing(player, target);
        } else if (bossLootId.equals(BossLootItem.FAIRY_AXE.modelId)) {
            event.setCancelled(true);
            activateFairyReprieve(player, target);
        }
    }

    @EventHandler
    public void onEntityShootBow(EntityShootBowEvent event) {
        if (event.getEntity() instanceof Player
                && getBossLootId(event.getBow()).equals(BossLootItem.FAIRY_BOW.modelId)) {
            event.getProjectile().getPersistentDataContainer().set(fairyBowProjectileKey, PersistentDataType.BYTE,
                    (byte) 1);
        }
    }

    @EventHandler
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim
                && isNoCombatWorld(victim.getWorld())) {
            event.setCancelled(true);
            return;
        }

        // Resolve attacking player (direct hit or projectile)
        Player attacker = event.getDamageSource().getCausingEntity() instanceof Player p ? p : null;
        if (attacker == null && event.getDamager() instanceof Player p) {
            attacker = p;
        } else if (event.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            attacker = p;
        }

        if (attacker == null) {
            return; // Not a player attack — don't interfere
        }

        int fairyArmorPieces = countEquippedFairyArmor(attacker);
        if (fairyArmorPieces > 0) {
            double multiplier = Math.max(0.0D, 1.0D
                    - (fairyArmorPieces * gameplaySettings.fairyArmorDamagePenaltyPerPiece()));
            event.setDamage(event.getDamage() * multiplier);
        }

        // PvP requires: game running AND both parties on a team
        if (event.getEntity() instanceof Player victim) {
            Optional<GameInstance> attackerGame =
                    gameInstances.findByPlayer(attacker.getUniqueId());
            Optional<GameInstance> victimGame =
                    gameInstances.findByPlayer(victim.getUniqueId());
            boolean sameRunningGame = attackerGame.isPresent()
                    && victimGame.isPresent()
                    && attackerGame.orElseThrow().id().equals(
                    victimGame.orElseThrow().id())
                    && attackerGame.orElseThrow().lifecycle()
                    == GameLifecycleState.RUNNING;
            boolean attackerOnTeam =
                    getFrameworkTeam(attacker.getUniqueId()).isPresent();
            boolean victimOnTeam =
                    getFrameworkTeam(victim.getUniqueId()).isPresent();
            if (!sameRunningGame || !attackerOnTeam || !victimOnTeam) {
                event.setCancelled(true);
                return;
            }
            if (areEnemyPluginTeams(attacker, victim)) {
                if (spawnProtection.protectedNow(
                        victim.getUniqueId())) {
                    event.setCancelled(true);
                    attacker.sendActionBar(Component.text(
                            "That player still has spawn protection.",
                            NamedTextColor.YELLOW));
                    return;
                }
                spawnProtection.revoke(attacker.getUniqueId());
                damageAttributions.put(victim.getUniqueId(), new DamageAttribution(
                        attacker.getUniqueId(), System.currentTimeMillis() + 15_000L));
                UUID contributingAttackerId =
                        attacker.getUniqueId();
                attackerGame.filter(game ->
                                game.category() == GameCategory.HOSTED)
                        .ifPresent(game -> hostedDamageContributions
                                .computeIfAbsent(
                                        victim.getUniqueId(),
                                        ignored -> new HashMap<>())
                                .put(
                                        contributingAttackerId,
                                        new DamageContribution(
                                                Math.max(
                                                        0.0D,
                                                        event.getFinalDamage()),
                                                System.currentTimeMillis()
                                                        + 15_000L)));
            }
            tryTriggerReplenish(victim);
        }

        if (event.getEntity() instanceof Player victim) {
            tryTriggerThor(attacker, victim);
            tryTriggerFairyBowLift(event, attacker, victim);
        }

        if (!event.isCancelled() && isNexusBoss(event.getEntity())) {
            Bukkit.getScheduler().runTask(this, () -> updateNexusBossBar(event.getEntity()));
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onEntityDamage(EntityDamageEvent event) {
        trackCombatTag(event);
        if (isNexusBoss(event.getEntity()) && !event.isCancelled()) {
            Bukkit.getScheduler().runTask(this, () -> updateNexusBossBar(event.getEntity()));
        }

    }

    private void trackCombatTag(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)
                || event.getFinalDamage() <= 0.0D
                || switch (event.getCause()) {
                    case FIRE, FIRE_TICK, LAVA, FALL, SUFFOCATION,
                            DROWNING, VOID, CONTACT, CRAMMING,
                            STARVATION, FREEZE, HOT_FLOOR,
                            FLY_INTO_WALL, WORLD_BORDER, KILL -> true;
                    default -> false;
                }) {
            return;
        }
        UUID attackerId = PlayerDamageSourceResolver.resolve(
                event, classFramework.fires()).orElse(null);
        Player attacker = attackerId == null
                ? null : Bukkit.getPlayer(attackerId);
        if (attacker == null
                || attacker.equals(victim)
                || !areEnemyPluginTeams(attacker, victim)) {
            return;
        }
        Optional<GameInstance> attackerGame =
                gameInstances.findByPlayer(attackerId);
        Optional<GameInstance> victimGame =
                gameInstances.findByPlayer(victim.getUniqueId());
        if (attackerGame.isEmpty()
                || victimGame.isEmpty()
                || !attackerGame.orElseThrow().id().equals(
                victimGame.orElseThrow().id())
                || attackerGame.orElseThrow().lifecycle()
                != GameLifecycleState.RUNNING) {
            return;
        }
        combatTags.tag(attackerId, gameplaySettings.combatTag());
        combatTags.tag(
                victim.getUniqueId(), gameplaySettings.combatTag());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()
                || !spawnProtection.protectedNow(
                event.getPlayer().getUniqueId())) {
            return;
        }
        Player player = event.getPlayer();
        Optional<TeamId> team = getFrameworkTeam(
                player.getUniqueId());
        Location destination = event.getTo();
        GameMapDefinition destinationMap =
                arenaMap(destination).orElse(null);
        if (team.isEmpty()
                || destinationMap == null
                || !destinationMap.requireTeam(
                team.orElseThrow()).isProtected(
                destination.getBlockX(),
                destination.getBlockY(),
                destination.getBlockZ())) {
            spawnProtection.revoke(player.getUniqueId());
            player.sendActionBar(Component.text(
                    "Spawn protection ended.",
                    NamedTextColor.GRAY));
        }
    }

    @EventHandler
    public void onItemSpawn(ItemSpawnEvent event) {
        if (isLobbyOrVotingWorld(event.getLocation().getWorld())) {
            event.setCancelled(true);
            return;
        }
        if (isArenaWorld(event.getLocation())
                && isOreBlock(event.getEntity()
                .getItemStack().getType())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        gameInstances.findByWorld(event.getWorld().getName())
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING)
                .filter(game -> game.phases().current()
                        .orElse(GamePhase.PHASE_1).number() < 3)
                .ifPresent(game -> {
                    if (game.category() == GameCategory.HOSTED) {
                        suppressHostedDiamonds(
                                game, event.getChunk());
                    } else {
                        suppressDiamonds(event.getChunk());
                    }
                });
        if (!isLobbyOrVotingWorld(event.getWorld())) {
            return;
        }

        for (Entity entity : event.getChunk().getEntities()) {
            if (entity instanceof Item || entity instanceof Mob) {
                entity.remove();
            }
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        hostedGames.hostConnected(playerId);
        playerNames.put(player.getUniqueId(), player.getName());
        savePlayerData();
        ensureDefaultKits(player);
        Optional<GameInstance> rejoinGame = gameInstances
                .findByPlayer(playerId)
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING)
                .filter(game -> game.rejoins()
                        .find(playerId).isPresent());
        Optional<GameInstance> hostedLobby = gameInstances
                .findByPlayer(playerId)
                .filter(game -> game.category()
                        == GameCategory.HOSTED)
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.LOBBY);
        if (hostedLobby.isPresent()) {
            if (!enterHostedLobby(player, hostedLobby.orElseThrow())) {
                hostedGames.leaveLobby(playerId);
                hostedGames.closeIfEmptyLobby(
                        hostedLobby.orElseThrow().id());
                playerRoutes.transition(
                        playerId, PlayerRoute.mainLobby());
                teleport(player, lobbySpawn());
                giveLobbyItems(player);
                player.sendMessage(Component.text(
                        "Your Hosted lobby is unavailable, so you "
                                + "were returned to the main lobby.",
                        NamedTextColor.RED));
            }
        } else if (rejoinGame.isPresent()) {
            GameInstance game = rejoinGame.orElseThrow();
            GameRejoinSession session = game.rejoins()
                    .find(playerId).orElseThrow();
            if (session.outcome() == RejoinOutcome.LOGGER_ACTIVE) {
                Bukkit.getScheduler().runTask(
                        this, () -> rejoinGame(player, game.id()));
            } else {
                removeBukkitTeamEntries(player);
                playerRoutes.transition(
                        playerId, PlayerRoute.mainLobby());
                teleport(player, lobbySpawn());
                giveLobbyItems(player);
                player.sendMessage(Component.text(
                        "Your previous match is still running. "
                                + "Use /games and select Rejoin Game.",
                        NamedTextColor.GOLD));
            }
        } else {
            // GameInstance ownership is authoritative. Bukkit's main
            // scoreboard is persisted by the world and may still contain a
            // team entry from a previous server process.
            removeFromTeams(player);
            playerRoutes.transition(
                    playerId, PlayerRoute.mainLobby());
            teleport(player, lobbySpawn());
            giveLobbyItems(player);
        }
        gameInstances.findByPlayer(playerId)
                .ifPresent(this::reconcileGameBars);
        updateSidebar();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        if (scoreboardService != null) {
            scoreboardService.remove(playerId);
        }
        GameInstance assignedGame = gameInstances.findByPlayer(
                playerId).orElse(null);
        hostedGames.hostDisconnected(playerId);
        Optional<GameInstance> activeGame = gameInstances
                .findByPlayer(playerId)
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING);
        Optional<TeamId> activeTeam = activeGame
                .flatMap(game -> game.teams().teamOf(playerId));
        boolean savedRejoin = activeGame
                .map(game -> reserveRejoin(player, game))
                .orElse(false);
        combatTags.clear(playerId);
        if (classFramework != null) {
            classFramework.players().deactivate(
                    playerId, UnequipReason.DISCONNECT);
        }
        clearMatchPlayerState(player);
        removePlayerFromBars(player);
        if (classPortals != null) {
            classPortals.clearPlayer(playerId);
        }
        publicJoins.cancel(playerId);
        publicVoting.leave(playerId);
        teamQueues.remove(playerId);
        spawnProtection.revoke(playerId);
        playerRoutes.clear(playerId);
        boolean wasOnTeam = activeTeam.isPresent()
                || isOnTeam(player, RED_TEAM)
                || isOnTeam(player, BLUE_TEAM);
        boolean hostedPregame = assignedGame != null
                && assignedGame.category() == GameCategory.HOSTED
                && assignedGame.lifecycle() == GameLifecycleState.LOBBY;
        if (savedRejoin || hostedPregame) {
            removeBukkitTeamEntries(player);
        } else if (wasOnTeam) {
            removeFromTeams(player);
        }
        mapVotes.remove(playerId);

        Bukkit.getScheduler().runTask(this, () -> {
            if (roundState() == RoundState.COUNTDOWN) {
                checkCountdownTeams();
            }
            if (publicGame != null) {
                processTeamQueues(publicGame.id());
            }
            publicVoting.current().ifPresent(voting ->
                    processTeamQueues(voting.id()));
            updatePublicAbandonment();
            if (assignedGame != null
                    && assignedGame.category()
                    == GameCategory.HOSTED) {
                try {
                    boolean closed = assignedGame.lifecycle()
                            == GameLifecycleState.LOBBY
                            && hostedGames.closeIfNoOnlineLobbyPlayers(
                            assignedGame.id());
                    if (!closed) {
                        hostedUiChanged(assignedGame);
                    }
                } catch (RuntimeException failure) {
                    getLogger().log(
                            Level.SEVERE,
                            "Could not clean empty Hosted game "
                                    + assignedGame.displayId()
                                    + " after its final player disconnected",
                            failure);
                }
            }
            updateSidebar();
        });
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        if (runtimeInitialized && isEnabled()) {
            Bukkit.getScheduler().runTask(this, this::updateSidebar);
        }
    }

    @EventHandler
    public void onPlayerChangedWorld(
            PlayerChangedWorldEvent event
    ) {
        Player player = event.getPlayer();
        GameInstance game = gameInstances.findByPlayer(
                player.getUniqueId()).orElse(null);
        if (game != null
                && approvedGameWorld(game, player.getWorld())) {
            reconcileGameBars(game);
        } else {
            removePlayerFromBars(player);
        }
        if (isInLobbyWorld(player)
                && classFramework != null
                && classFramework.players().active(
                player.getUniqueId()).isPresent()) {
            classFramework.players().deactivate(
                    player.getUniqueId(),
                    UnequipReason.ROUND_END);
            clearMatchPlayerState(player);
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getPlayer();
        boolean voluntaryKill = voluntaryKillDeaths.remove(victim.getUniqueId());
        combatTags.clear(victim.getUniqueId());
        if (classFramework != null) {
            classFramework.players().deactivate(victim.getUniqueId(), UnequipReason.DEATH);
        }
        clearMatchPlayerState(victim);
        if (classPortals != null) {
            classPortals.clearPlayer(victim.getUniqueId());
        }

        Optional<GameInstance> activeGame = gameInstances
                .findByPlayer(victim.getUniqueId())
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING);
        if (activeGame.isEmpty()) {
            // Outside a game: wipe all drops so lobby/kit items don't scatter
            event.getDrops().clear();
            Bukkit.getScheduler().runTask(this, () -> {
                if (victim.isDead()) {
                    victim.spigot().respawn();
                }
            });
            return;
        }

        // During a game: suppress kit-default and lobby items from dropping
        GameInstance game = activeGame.orElseThrow();
        event.getDrops().removeIf(item -> isKitDefaultItem(item) || isLobbyItem(item));
        boolean pluginKill = pluginKillDeaths.remove(victim.getUniqueId());
        if (!voluntaryKill && (!pluginKill || isCombatTagged(victim))) {
            statistics.recordDeath(game, victim.getUniqueId());
        }
        Player killer = victim.getKiller();
        if (killer == null) {
            DamageAttribution attribution = damageAttributions.get(victim.getUniqueId());
            if (attribution != null && attribution.expiresAtMillis() >= System.currentTimeMillis()) {
                Player attributed = Bukkit.getPlayer(attribution.attackerId());
                if (attributed != null && areEnemyPluginTeams(attributed, victim)) {
                    killer = attributed;
                }
            }
        }
        damageAttributions.remove(victim.getUniqueId());
        RankMatchService.DeathReward deathReward =
                RankMatchService.DeathReward.none();
        if (!voluntaryKill && rankMatches != null
                && awardsRankXp(victim.getUniqueId())) {
            deathReward = rankMatches.processDeath(
                    killer == null ? null : killer.getUniqueId(),
                    victim.getUniqueId(),
                    isInArenaBaseProtection(victim.getLocation()),
                    killer != null && isInsideOwnNexusDefence(
                            killer, victim.getLocation()),
                    Instant.now());
        }
        if (!voluntaryKill) {
            deathReward.assistedPlayers().forEach(
                    playerId -> statistics.recordAssist(game, playerId));
        }
        if (!voluntaryKill && game.category() == GameCategory.HOSTED) {
            Map<UUID, DamageContribution> contributions =
                    hostedDamageContributions.remove(
                            victim.getUniqueId());
            if (contributions != null) {
                UUID killerId = killer == null
                        ? null : killer.getUniqueId();
                long now = System.currentTimeMillis();
                contributions.forEach((attackerId, contribution) -> {
                    if (!attackerId.equals(killerId)
                            && contribution.expiresAtMillis() >= now
                            && contribution.damage() > 0.0D) {
                        statistics.recordAssist(game, attackerId);
                    }
                });
            }
        } else {
            hostedDamageContributions.remove(victim.getUniqueId());
        }
        if (!voluntaryKill && killer != null) {
            event.deathMessage(null);
            boolean bowKill = wasBowKill(victim, killer);
            statistics.recordKill(
                    game, killer.getUniqueId(), bowKill);
            int reward = bowKill ? gameplaySettings.bowKillXp() : gameplaySettings.killXp();
            giveExperience(killer, reward, bowKill ? "Bow kill" : "Kill");
            playKillCosmetics(killer, victim);
            if (game.category() == GameCategory.PUBLIC) {
                sendPublicMessage(getKillMessage(killer, victim));
            } else {
                Component killMessage = getKillMessage(killer, victim);
                forEachHostedPlayer(
                        game,
                        player -> player.sendMessage(killMessage));
            }
            savePlayerData();
        }

        Bukkit.getScheduler().runTask(this, () -> {
            if (victim.isDead()) {
                victim.spigot().respawn();
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerCommandPreprocess(PlayerCommandPreprocessEvent event) {
        String command = event.getMessage().trim().toLowerCase(Locale.ROOT);
        if (command.equals("/kill") || command.equals("/minecraft:kill")
                || command.equals("/kill @s") || command.equals("/minecraft:kill @s")) {
            voluntaryKillDeaths.add(event.getPlayer().getUniqueId());
        }
    }

    private void recordCombatLogoutKill(
            CombatLogoutService.Kill kill,
            Location location
    ) {
        GameInstance game = kill.game();
        if (game.lifecycle() != GameLifecycleState.RUNNING) {
            return;
        }
        statistics.recordDeath(game, kill.victimId());
        statistics.recordKill(game, kill.killerId(), false);
        Player killer = Bukkit.getPlayer(kill.killerId());
        if (killer != null && killer.isOnline()) {
            giveExperience(killer, gameplaySettings.killXp(),
                    "Combat logout kill");
        }
        TeamId killerTeam = game.teams().teamOf(kill.killerId())
                .orElse(TeamId.RED);
        TeamId victimTeam = game.teams().teamOf(kill.victimId())
                .orElse(TeamId.RED);
        Component message = Component.text(
                        killer == null
                                ? playerNames.getOrDefault(
                                kill.killerId(), "Unknown")
                                : killer.getName(),
                        teamColor(killerTeam))
                .append(Component.text(
                        " killed " + kill.victimName()
                                + "'s logout body",
                        NamedTextColor.GRAY))
                .append(Component.text(".", teamColor(victimTeam)));
        if (game.category() == GameCategory.PUBLIC) {
            sendPublicMessage(message);
        } else {
            forEachHostedPlayer(
                    game, player -> player.sendMessage(message));
        }
        savePlayerData();
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        if (!isNexusBoss(event.getEntity())) {
            return;
        }

        event.getDrops().clear();
        if (event.getEntity().getUniqueId().equals(activeBossId)) {
            activeBossId = null;
        }
        Player killer = event.getEntity().getKiller();
        if (killer != null) {
            ItemStack reward = randomBossLoot();
            killer.getInventory().addItem(reward);
            sendPublicMessage(Component.text(killer.getName(), getPlayerTeamColor(killer))
                    .append(Component.text(" defeated the Fairy Warlord and received ", NamedTextColor.GRAY))
                    .append(getItemDisplayName(reward)));
        } else {
            sendPublicMessage(Component.text(
                    "The Fairy Warlord was defeated.",
                    NamedTextColor.LIGHT_PURPLE));
        }

        bossSpawnSeconds = gameplaySettings.bossSpawnIntervalSeconds();
        updateSidebar();
        Bukkit.getScheduler().runTask(this, () -> {
            Entity remaining = findActiveNexusBoss();
            if (remaining == null) {
                hideNexusBossBar();
                deactivateBossPortal();
            } else {
                activeBossId = remaining.getUniqueId();
                showNexusBossBar(remaining);
                activateBossPortal();
            }
        });
    }

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        ItemStack dropped = event.getItemDrop().getItemStack();
        if (destroysWhenDropped(dropped)) {
            event.getItemDrop().remove();
            event.getPlayer().sendActionBar(Component.text("Kit item broke.", NamedTextColor.GRAY));
            return;
        }
        if (isKitAbilityItem(dropped)) {
            event.setCancelled(true);
            event.getPlayer()
                    .sendActionBar(Component.text("Ability items cannot be dropped.", NamedTextColor.GRAY));
            return;
        }

        if (isKitDefaultItem(dropped)) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text("Kit items cannot be dropped.", NamedTextColor.GRAY));
        }
    }

    private boolean wasBowKill(Player victim, Player killer) {
        if (!(victim.getLastDamageCause() instanceof EntityDamageByEntityEvent damageEvent)) {
            return false;
        }

        return damageEvent.getDamager() instanceof Projectile projectile && projectile.getShooter() == killer;
    }

    private boolean isCombatTagged(Player player) {
        return combatTags.isTagged(player.getUniqueId());
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Location location = lobbySpawn();

        Optional<GameInstance> runningGame = gameInstances
                .findByPlayer(player.getUniqueId())
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING);
        Optional<TeamId> team = runningGame.flatMap(game ->
                game.teams().teamOf(player.getUniqueId()));
        if (runningGame.isPresent() && team.isPresent()) {
            location = teamSpawn(
                    runningGame.orElseThrow(),
                    team.orElseThrow());
            Bukkit.getScheduler().runTask(this, () -> {
                applyKit(player);
                spawnProtection.grant(
                        player.getUniqueId(),
                        publicRoutingSettings.spawnProtection());
                reconcileGameBars(runningGame.orElseThrow());
            });
        } else {
            Bukkit.getScheduler().runTask(this, () -> giveLobbyItems(player));
        }

        World world = location.getWorld();
        if (world == null) {
            player.sendMessage(Component.text("Respawn world could not be found.", NamedTextColor.RED));
            return;
        }

        Optional<GameMapDefinition> respawnMap = arenaMap(location);
        if (respawnMap.isPresent()) {
            faceArenaCenter(location, respawnMap.orElseThrow());
        }
        event.setRespawnLocation(location);
        Bukkit.getScheduler().runTask(this, () -> applyWorldPlayerRules(player, world));
        Bukkit.getScheduler().runTask(this, () -> applyWorldExperienceRules(player, world));
    }

    private Team ensureTeam(String name, String displayName, NamedTextColor color) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam(name);
        if (team == null) {
            team = scoreboard.registerNewTeam(name);
        }

        team.displayName(Component.text(displayName, color));
        team.color(color);
        team.setAllowFriendlyFire(false);
        return team;
    }

    private void removeFromTeams(Player player) {
        removeBukkitTeamEntries(player);
        gameInstances.releasePlayer(player.getUniqueId());
        restorePersistentClassSelection(player.getUniqueId());
    }

    private void restorePersistentClassSelection(UUID playerId) {
        if (classFramework == null) {
            return;
        }
        ClassId persistent = selectedClasses.getOrDefault(
                playerId, OfficialClassIds.CIVILIAN);
        if (classFramework.registry().find(persistent).isEmpty()
                || !getFrameworkClassAccess(playerId)
                .canUse(classFramework.registry()
                        .require(persistent).metadata())) {
            persistent = OfficialClassIds.CIVILIAN;
        }
        classFramework.players().select(playerId, persistent);
    }

    /**
     * Restores saved selections only after both the class registry and player
     * ownership data are available. A class that is no longer owned must not
     * prevent the complete plugin (and therefore lobby routing) from starting.
     */
    private void restorePersistedClassSelections() {
        for (UUID playerId : List.copyOf(selectedClasses.keySet())) {
            ClassId requested = selectedClasses.get(playerId);
            ClassId restored = requested;
            if (requested == null
                    || classFramework.registry().find(requested).isEmpty()
                    || !getFrameworkClassAccess(playerId).canUse(
                    classFramework.registry().require(requested).metadata())) {
                restored = OfficialClassIds.CIVILIAN;
                selectedClasses.put(playerId, restored);
                getLogger().warning("Reset unavailable saved class '"
                        + (requested == null ? "unknown" : requested.value())
                        + "' to Civilian for " + playerId + ".");
            }
            classFramework.players().select(playerId, restored);
        }
    }

    private Optional<GamePhase> shopPhaseFor(Player player) {
        return gameInstances.findByPlayer(player.getUniqueId())
                .filter(game -> game.lifecycle() == GameLifecycleState.RUNNING)
                .filter(game -> game.worldId().equals(player.getWorld().getName()))
                .flatMap(game -> game.phases().current());
    }

    private boolean isActiveArenaParticipant(Player player) {
        return gameInstances.findByPlayer(player.getUniqueId())
                .filter(game -> game.lifecycle() == GameLifecycleState.RUNNING)
                .filter(game -> game.worldId().equals(player.getWorld().getName()))
                .flatMap(game -> game.teams().teamOf(player.getUniqueId()))
                .isPresent();
    }

    private void removeBukkitTeamEntries(Player player) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Team team : scoreboard.getTeams()) {
            if (team.hasEntry(player.getName())) {
                team.removeEntry(player.getName());
            }
        }
    }

    static void clearPluginScoreboardTeamEntries(Scoreboard scoreboard) {
        Objects.requireNonNull(scoreboard, "scoreboard");
        scoreboard.getTeams().stream()
                .filter(team -> isPluginScoreboardTeam(team.getName()))
                .forEach(team -> List.copyOf(team.getEntries())
                        .forEach(team::removeEntry));
    }

    private static boolean isPluginScoreboardTeam(String teamName) {
        return teamName.equals(RED_TEAM)
                || teamName.equals(BLUE_TEAM)
                || teamName.equals(scoreboardTeamName(TeamId.YELLOW))
                || teamName.equals(scoreboardTeamName(TeamId.GREEN))
                || teamName.startsWith("anni_t_");
    }

    private boolean isOnTeam(Player player, String teamName) {
        Team team = Bukkit.getScoreboardManager().getMainScoreboard().getTeam(teamName);
        return team != null && team.hasEntry(player.getName());
    }

    private boolean isOnArenaTeam(Player player) {
        return isOnTeam(player, RED_TEAM) || isOnTeam(player, BLUE_TEAM);
    }

    private String getPluginTeamName(Player player) {
        if (isOnTeam(player, RED_TEAM)) {
            return RED_TEAM;
        }
        if (isOnTeam(player, BLUE_TEAM)) {
            return BLUE_TEAM;
        }
        return null;
    }

    private java.util.Optional<TeamId> getFrameworkTeam(UUID playerId) {
        Optional<TeamId> instanceTeam = gameInstances.findByPlayer(playerId)
                .flatMap(game -> game.teams().teamOf(playerId));
        if (instanceTeam.isPresent()) {
            return instanceTeam;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) {
            return java.util.Optional.empty();
        }
        if (isOnTeam(player, RED_TEAM)) {
            return java.util.Optional.of(TeamId.RED);
        }
        if (isOnTeam(player, BLUE_TEAM)) {
            return java.util.Optional.of(TeamId.BLUE);
        }
        return java.util.Optional.empty();
    }

    private void selectClass(Player player, ClassId classId) {
        ensureDefaultKits(player);
        ClassMetadata metadata = classFramework.registry().require(classId).metadata();
        if (!canUseClass(player, classId)) {
            player.sendMessage(Component.text(
                    gameInstances.findByPlayer(player.getUniqueId())
                            .filter(game -> game.kitRules()
                                    .isBanned(classId))
                            .isPresent()
                            ? metadata.displayName()
                            + " is banned in this game."
                            : metadata.displayName() + " requires "
                            + metadata.unlockRequirement().description() + ".",
                    NamedTextColor.RED));
            return;
        }

        Optional<GameInstance> hosted = gameInstances.findByPlayer(
                        player.getUniqueId())
                .filter(game -> game.category() == GameCategory.HOSTED)
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.LOBBY
                        || (game.lifecycle()
                        == GameLifecycleState.RUNNING
                        && playerRoutes.route(
                                        player.getUniqueId())
                                .filter(route -> route.context()
                                        == PlayerContext.GAME_STAGING)
                                .filter(route -> route.targetId()
                                        .filter(game.id()::equals)
                                        .isPresent())
                                .isPresent()));
        if (hosted.isPresent()) {
            GameInstance hostedGame = hosted.orElseThrow();
            HostedGameRuleService.ChangeResult result =
                    hostedGame.lifecycle()
                            == GameLifecycleState.RUNNING
                            ? hostedRules.selectLateJoinKit(
                            player.getUniqueId(),
                            hostedGame.id(),
                            classId)
                            : hostedRules.selectKit(
                            player.getUniqueId(),
                            hostedGame.id(),
                            classId);
            if (result
                    != HostedGameRuleService.ChangeResult.UPDATED) {
                player.sendMessage(Component.text(
                        "That kit cannot be selected in this Hosted game.",
                        NamedTextColor.RED));
                return;
            }
            classFramework.players().select(
                    player.getUniqueId(), classId);
            player.sendMessage(Component.text(
                    "Selected Hosted kit: " + metadata.displayName(),
                    getClassColor(classId)));
            hostedUiChanged(hostedGame);
            if (hostedGame.lifecycle()
                    == GameLifecycleState.RUNNING) {
                completeHostedLateJoin(player, hostedGame);
            }
            return;
        }

        if (publicJoins != null
                && publicJoins.staging(player.getUniqueId())) {
            gameInstances.findByPlayer(player.getUniqueId())
                    .ifPresent(game -> game.kitRules().select(
                            player.getUniqueId(),
                            classId,
                            getFrameworkClassAccess(player.getUniqueId())
                                    .canUse(metadata)));
            classFramework.players().select(
                    player.getUniqueId(), classId);
            if (publicJoins.selectClass(
                    player.getUniqueId(),
                    classId) != PublicGameJoinService.SelectionResult.SELECTED) {
                player.sendMessage(Component.text(
                        "That game is no longer available.",
                        NamedTextColor.RED));
                return;
            }
            player.sendMessage(Component.text(
                    "Selected kit: " + metadata.displayName(),
                    getClassColor(classId)));
            if (!completeLateJoin(player)) {
                openTeamGui(player);
            }
            return;
        }

        Optional<GameInstance> publicPregame = gameInstances
                .findByPlayer(player.getUniqueId())
                .filter(game -> game.category() == GameCategory.PUBLIC)
                .filter(game -> game.lifecycle() == GameLifecycleState.LOBBY
                        || game.lifecycle()
                        == GameLifecycleState.COUNTDOWN);
        if (publicPregame.isPresent()) {
            GameInstance game = publicPregame.orElseThrow();
            if (!game.kitRules().select(
                    player.getUniqueId(),
                    classId,
                    getFrameworkClassAccess(player.getUniqueId())
                            .canUse(metadata))) {
                player.sendMessage(Component.text(
                        "That kit cannot be selected in this game.",
                        NamedTextColor.RED));
                return;
            }
            classFramework.players().select(
                    player.getUniqueId(), classId);
            player.sendMessage(Component.text(
                    "Selected kit: " + metadata.displayName(),
                    getClassColor(classId)));
            return;
        }

        if (roundState() == RoundState.RUNNING
                && publicVoting.contains(player.getUniqueId())) {
            publicVoting.selectClass(
                    player.getUniqueId(), classId);
            classFramework.players().select(
                    player.getUniqueId(), classId);
            player.sendMessage(Component.text(
                    "Selected " + metadata.displayName()
                            + " for the next game.",
                    getClassColor(classId)));
            return;
        }

        Optional<GameInstance> portalGame = classPortals == null
                ? Optional.empty()
                : classPortals.pendingGame(player.getUniqueId())
                .flatMap(gameInstances::find)
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING);
        if (portalGame.isPresent()) {
            GameInstance game = portalGame.orElseThrow();
            classPortals.consumeSelection(player.getUniqueId());
            PortalClassLoadoutService.Result result = portalClassLoadouts.change(
                    player,
                    classId,
                    getSavedKitLayout(player.getUniqueId(), classId),
                    getTeamArmorColor(player),
                    game.displayId());
            if (game.category() == GameCategory.HOSTED) {
                game.kitRules().select(
                        player.getUniqueId(),
                        classId,
                        getFrameworkClassAccess(player.getUniqueId())
                                .canUse(metadata));
            } else {
                game.kitRules().select(
                        player.getUniqueId(),
                        classId,
                        getFrameworkClassAccess(player.getUniqueId())
                                .canUse(metadata));
            }
            if (result != PortalClassLoadoutService.Result.SAME_CLASS) {
                activeClasses.put(player.getUniqueId(), classId);
                classFramework.nexusCompass().prepare(player);
            }
            savePlayerData();
            if (result == PortalClassLoadoutService.Result.SAME_CLASS) {
                player.sendMessage(Component.text(
                        "You already have that class equipped.",
                        NamedTextColor.YELLOW));
            } else {
                player.sendMessage(Component.text(
                        "Changed class to " + metadata.displayName() + ".",
                        getClassColor(classId)));
                if (result == PortalClassLoadoutService.Result.CHANGED_WITH_STASH) {
                    player.sendMessage(Component.text(
                            "Some class items did not fit and were placed in /stash.",
                            NamedTextColor.YELLOW));
                }
            }
            return;
        }

        selectedClasses.put(player.getUniqueId(), classId);
        if (classFramework != null) {
            classFramework.players().select(player.getUniqueId(), classId);
        }
        savePlayerData();

        if (roundState() == RoundState.RUNNING) {
            player.sendMessage(
                    Component.text("Kit selected. It will apply on your next spawn.", NamedTextColor.YELLOW));
            player.sendActionBar(Component.text(
                    "Kit selected: " + metadata.displayName(), getClassColor(classId)));
            return;
        }

        activeClasses.put(player.getUniqueId(), classId);
        player.sendMessage(Component.text(
                "Selected kit: " + metadata.displayName(), getClassColor(classId)));
        player.sendActionBar(Component.text(
                "Selected kit: " + metadata.displayName(), getClassColor(classId)));
    }

    private ClassId getSelectedClass(Player player) {
        Optional<ClassId> instanceSelection = gameInstances
                .findByPlayer(player.getUniqueId())
                .map(GameInstance::kitRules)
                .map(rules -> rules.selections().get(
                        player.getUniqueId()));
        if (instanceSelection.isPresent()) {
            return instanceSelection.orElseThrow();
        }
        return selectedClasses.getOrDefault(player.getUniqueId(), OfficialClassIds.CIVILIAN);
    }

    private void ensureDefaultKits(Player player) {
        ownedClasses.computeIfAbsent(player.getUniqueId(), ignored -> {
            Set<ClassId> classes = new HashSet<>();
            classes.add(OfficialClassIds.CIVILIAN);
            return classes;
        });
    }

    private boolean canUseClass(Player player, ClassId classId) {
        ensureDefaultKits(player);
        return classFramework.players().canUse(player.getUniqueId(), classId);
    }

    private PlayerClassAccess getFrameworkClassAccess(UUID playerId) {
        Set<ClassId> compatibilityAccess = new HashSet<>(ownedClasses.getOrDefault(
                playerId, Set.of(OfficialClassIds.CIVILIAN)));
        compatibilityAccess.add(OfficialClassIds.CIVILIAN);
        long rankXp = rankXpService == null ? 0L : rankXpService.getRankXp(playerId);
        return new PlayerClassAccess(
                (int) Math.min(Integer.MAX_VALUE, rankXp),
                compatibilityAccess,
                compatibilityAccess,
                false);
    }

    private ClassId parseClassId(String input) {
        String normalized = input.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        try {
            ClassId classId = ClassId.of(normalized);
            if (classFramework.registry().find(classId).isPresent()) {
                return classId;
            }
        } catch (IllegalArgumentException ignored) {
        }
        return classFramework.registry().all().stream()
                .map(annihilationClass -> annihilationClass.metadata())
                .filter(metadata -> metadata.displayName().replace(" ", "_").equalsIgnoreCase(normalized))
                .map(ClassMetadata::id)
                .findFirst()
                .orElse(null);
    }

    private void openKitGui(Player player) {
        List<ClassMetadata> available = availableClassMetadata(player);
        Inventory inventory = Bukkit.createInventory(
                new KitGuiHolder(), menuSize(available.size()), Component.text("Choose Kit"));
        for (int i = 0; i < available.size(); i++) {
            ClassMetadata metadata = available.get(i);
            inventory.setItem(i, classMenuItems.selectionEntry(metadata, getClassColor(metadata.id())));
        }
        player.openInventory(inventory);
    }

    private void openPreferencesKitGui(Player player) {
        List<ClassMetadata> available = availableClassMetadata(player);
        Inventory inventory = Bukkit.createInventory(
                new PreferencesKitGuiHolder(), menuSize(available.size()), Component.text("Preferences"));
        for (int i = 0; i < available.size(); i++) {
            ClassMetadata metadata = available.get(i);
            inventory.setItem(i, classMenuItems.preferenceEntry(metadata, getClassColor(metadata.id())));
        }
        player.openInventory(inventory);
    }

    private void handlePreferencesKitClick(Player player, ItemStack clicked) {
        if (clicked == null || clicked.getType().isAir()) {
            return;
        }

        ClassId classId = getMenuClassId(clicked);
        if (classId == null || !canUseClass(player, classId)) {
            return;
        }

        openPreferencesLayoutGui(player, classId);
    }

    private void openPreferencesLayoutGui(Player player, ClassId classId) {
        ClassMetadata metadata = classFramework.registry().require(classId).metadata();
        Inventory inventory = Bukkit.createInventory(new PreferencesLayoutHolder(classId), 36,
                Component.text(metadata.displayName() + " Layout"));
        Map<String, ItemStack> templates = getKitItemTemplates(classId);
        Map<Integer, String> layout = getSavedKitLayout(player.getUniqueId(), classId);
        Set<String> placed = new HashSet<>();

        for (Map.Entry<Integer, String> entry : layout.entrySet()) {
            int slot = entry.getKey();
            String itemId = entry.getValue();
            ItemStack item = templates.get(itemId);
            if (slot >= 0 && slot < inventory.getSize() && item != null && !placed.contains(itemId)) {
                inventory.setItem(slot, item.clone());
                placed.add(itemId);
            }
        }

        for (Map.Entry<String, ItemStack> entry : templates.entrySet()) {
            if (!placed.contains(entry.getKey())) {
                inventory.addItem(entry.getValue().clone());
            }
        }

        player.openInventory(inventory);
        player.sendMessage(
                Component.text("Move the items around, then close the menu to save.", NamedTextColor.YELLOW));
    }

    private void openShopGui(Player player) {
        ensureDefaultKits(player);
        List<ClassMetadata> purchasable = classFramework.registry().all().stream()
                .map(annihilationClass -> annihilationClass.metadata())
                .filter(metadata -> getPurchaseCost(metadata.unlockRequirement()) != null)
                .sorted(Comparator.comparing(ClassMetadata::displayName))
                .toList();
        Inventory inventory = Bukkit.createInventory(
                new ShopGuiHolder(), menuSize(purchasable.size()), Component.text("Kit Shop"));
        for (int i = 0; i < purchasable.size(); i++) {
            ClassMetadata metadata = purchasable.get(i);
            boolean permanentlyOwned = ownedClasses.get(player.getUniqueId()).contains(metadata.id());
            inventory.setItem(i, classMenuItems.shopEntry(
                    metadata,
                    permanentlyOwned,
                    canUseClass(player, metadata.id()),
                    getPurchaseCost(metadata.unlockRequirement())));
        }
        player.openInventory(inventory);
    }

    private void openCosmeticsGui(Player player) {
        Inventory inventory = Bukkit.createInventory(new CosmeticsGuiHolder(null), 54, Component.text("Cosmetics"));
        setCosmeticCategoryButtons(inventory);
        inventory.setItem(13, cosmeticMenuItem(
                Material.CHEST,
                "Equipped Cosmetics",
                NamedTextColor.GOLD,
                "Kill Effect: "
                        + getKillEffectName(selectedKillEffects.getOrDefault(player.getUniqueId(), KillEffect.DEFAULT)),
                "Kill Sound: "
                        + getKillSoundName(selectedKillSounds.getOrDefault(player.getUniqueId(), KillSound.DEFAULT)),
                "Kill Message: " + getKillMessageName(
                        selectedKillMessages.getOrDefault(player.getUniqueId(), KillMessage.DEFAULT)),
                "Nexus Message: " + getNexusMessageName(
                        selectedNexusMessages.getOrDefault(player.getUniqueId(), NexusMessage.DEFAULT))));
        inventory.setItem(31, cosmeticMenuItem(
                Material.ARROW,
                "Choose a Category",
                NamedTextColor.YELLOW,
                "Click one of the top-row categories",
                "to change that cosmetic."));
        player.openInventory(inventory);
    }

    private void openCosmeticsCategoryGui(Player player, CosmeticCategory category) {
        Inventory inventory = Bukkit.createInventory(new CosmeticsGuiHolder(category), 54,
                Component.text(category.displayName));
        setCosmeticCategoryButtons(inventory);
        inventory.setItem(8,
                cosmeticMenuItem(Material.ARROW, "Back", NamedTextColor.YELLOW, "Return to equipped overview"));

        UUID uuid = player.getUniqueId();
        if (category == CosmeticCategory.KILL_EFFECT) {
            inventory.setItem(20,
                    cosmeticOption(Material.BARRIER, "Default Kill Effect", "Current normal kill feed only.",
                            selectedKillEffects.getOrDefault(uuid, KillEffect.DEFAULT) == KillEffect.DEFAULT));
            inventory.setItem(24,
                    cosmeticOption(Material.LIGHTNING_ROD, "Lightning Kill Effect", "Visual lightning on the victim.",
                            selectedKillEffects.getOrDefault(uuid, KillEffect.DEFAULT) == KillEffect.LIGHTNING));
        } else if (category == CosmeticCategory.KILL_SOUND) {
            inventory.setItem(20, cosmeticOption(Material.BARRIER, "Default Kill Sound", "No extra kill sound.",
                    selectedKillSounds.getOrDefault(uuid, KillSound.DEFAULT) == KillSound.DEFAULT));
            inventory.setItem(24,
                    cosmeticOption(Material.GOAT_HORN, "Thunder Kill Sound", "Thunder plays at the kill location.",
                            selectedKillSounds.getOrDefault(uuid, KillSound.DEFAULT) == KillSound.THUNDER));
        } else if (category == CosmeticCategory.KILL_MESSAGE) {
            inventory.setItem(20, cosmeticOption(Material.BARRIER, "Default Kill Message", "killer killed victim",
                    selectedKillMessages.getOrDefault(uuid, KillMessage.DEFAULT) == KillMessage.DEFAULT));
            inventory.setItem(24, cosmeticOption(Material.PAPER, "Pooped On Message", "killer pooped on victim",
                    selectedKillMessages.getOrDefault(uuid, KillMessage.DEFAULT) == KillMessage.POOPED_ON));
        } else if (category == CosmeticCategory.NEXUS_MESSAGE) {
            inventory.setItem(20,
                    cosmeticOption(Material.BARRIER, "Default Nexus Message", "Nexus was damaged by player",
                            selectedNexusMessages.getOrDefault(uuid, NexusMessage.DEFAULT) == NexusMessage.DEFAULT));
            inventory.setItem(24, cosmeticOption(Material.TNT, "Exploded Nexus Message", "player exploded team Nexus",
                    selectedNexusMessages.getOrDefault(uuid, NexusMessage.DEFAULT) == NexusMessage.EXPLODED));
        }

        player.openInventory(inventory);
    }

    private void setCosmeticCategoryButtons(Inventory inventory) {
        inventory.setItem(0, cosmeticMenuItem(Material.LIGHTNING_ROD, "Kill Effect", NamedTextColor.YELLOW,
                "Visual effect when you kill a player"));
        inventory.setItem(1, cosmeticMenuItem(Material.NOTE_BLOCK, "Kill Sound", NamedTextColor.YELLOW,
                "Sound effect when you kill a player"));
        inventory.setItem(2, cosmeticMenuItem(Material.PAPER, "Kill Chat Message", NamedTextColor.YELLOW,
                "Kill feed message style"));
        inventory.setItem(3, cosmeticMenuItem(Material.END_STONE, "Nexus Chat Message", NamedTextColor.YELLOW,
                "Nexus damage message style"));
    }

    private ItemStack cosmeticOption(Material material, String name, boolean selected) {
        return cosmeticOption(material, name, "Click to select", selected);
    }

    private ItemStack cosmeticOption(Material material, String name, String description, boolean selected) {
        return cosmeticMenuItem(
                material,
                name,
                selected ? NamedTextColor.GREEN : NamedTextColor.WHITE,
                selected ? "Selected" : "Click to select",
                description);
    }

    private ItemStack cosmeticMenuItem(Material material, String name, NamedTextColor color, String... loreLines) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        for (String line : loreLines) {
            lore.add(Component.text(line, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private void handleCosmeticsClick(Player player, CosmeticCategory category, int slot) {
        if (slot == 0) {
            openCosmeticsCategoryGui(player, CosmeticCategory.KILL_EFFECT);
            return;
        } else if (slot == 1) {
            openCosmeticsCategoryGui(player, CosmeticCategory.KILL_SOUND);
            return;
        } else if (slot == 2) {
            openCosmeticsCategoryGui(player, CosmeticCategory.KILL_MESSAGE);
            return;
        } else if (slot == 3) {
            openCosmeticsCategoryGui(player, CosmeticCategory.NEXUS_MESSAGE);
            return;
        } else if (slot == 8 && category != null) {
            openCosmeticsGui(player);
            return;
        }

        if (category == null) {
            return;
        }

        UUID uuid = player.getUniqueId();
        if (category == CosmeticCategory.KILL_EFFECT && slot == 20) {
            selectedKillEffects.put(uuid, KillEffect.DEFAULT);
        } else if (category == CosmeticCategory.KILL_EFFECT && slot == 24) {
            selectedKillEffects.put(uuid, KillEffect.LIGHTNING);
        } else if (category == CosmeticCategory.KILL_SOUND && slot == 20) {
            selectedKillSounds.put(uuid, KillSound.DEFAULT);
        } else if (category == CosmeticCategory.KILL_SOUND && slot == 24) {
            selectedKillSounds.put(uuid, KillSound.THUNDER);
        } else if (category == CosmeticCategory.KILL_MESSAGE && slot == 20) {
            selectedKillMessages.put(uuid, KillMessage.DEFAULT);
        } else if (category == CosmeticCategory.KILL_MESSAGE && slot == 24) {
            selectedKillMessages.put(uuid, KillMessage.POOPED_ON);
        } else if (category == CosmeticCategory.NEXUS_MESSAGE && slot == 20) {
            selectedNexusMessages.put(uuid, NexusMessage.DEFAULT);
        } else if (category == CosmeticCategory.NEXUS_MESSAGE && slot == 24) {
            selectedNexusMessages.put(uuid, NexusMessage.EXPLODED);
        } else {
            return;
        }

        savePlayerData();
        player.sendActionBar(Component.text("Cosmetic selected.", NamedTextColor.GREEN));
        openCosmeticsCategoryGui(player, category);
    }

    private void handleBossLootClick(Player player, InventoryHolder holder, int slot) {
        if (!(holder instanceof BossLootGuiHolder bossHolder)) {
            return;
        }

        if (bossHolder.screen == BossLootScreen.MAIN
                && menuDefinitionService.require("boss-loot").entryAtSlot(slot)
                .map(entry -> entry.item().action().equals("open:fairy-warlord"))
                .orElse(false)) {
            openFairyBossLootGui(player);
            return;
        }

        if (bossHolder.screen == BossLootScreen.FAIRY_WARLORD
                && menuDefinitionService.require("boss-fairy-loot").entryAtSlot(slot)
                .map(entry -> entry.item().action().equals("back"))
                .orElse(false)) {
            openBossLootMainGui(player);
        }
    }

    private String getKillEffectName(KillEffect effect) {
        return effect == KillEffect.LIGHTNING ? "Lightning" : "Default";
    }

    private String getKillSoundName(KillSound sound) {
        return sound == KillSound.THUNDER ? "Thunder" : "Default";
    }

    private String getKillMessageName(KillMessage message) {
        return message == KillMessage.POOPED_ON ? "Pooped On" : "Default";
    }

    private String getNexusMessageName(NexusMessage message) {
        return message == NexusMessage.EXPLODED ? "Exploded" : "Default";
    }

    private List<ClassMetadata> availableClassMetadata(Player player) {
        ensureDefaultKits(player);
        return classFramework.registry().all().stream()
                .map(annihilationClass -> annihilationClass.metadata())
                .filter(metadata -> canUseClass(player, metadata.id()))
                .sorted(Comparator.comparing(ClassMetadata::displayName))
                .toList();
    }

    private int menuSize(int itemCount) {
        return Math.max(9, Math.min(54, ((itemCount + 8) / 9) * 9));
    }

    private NamedTextColor getClassColor(ClassId classId) {
        Kit legacyKit = Kit.fromClassId(classId);
        return legacyKit == null ? NamedTextColor.GOLD : legacyKit.color;
    }

    private Integer getPurchaseCost(UnlockRequirement unlockRequirement) {
        if (unlockRequirement instanceof XpPurchase purchase) {
            return purchase.cost();
        }
        if (unlockRequirement instanceof RankOrPurchase rankOrPurchase) {
            return rankOrPurchase.cost();
        }
        return null;
    }

    private ItemStack shopEntryItem(
            Material material,
            String name,
            NamedTextColor nameColor,
            String lore,
            NamedTextColor loreColor
    ) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, nameColor).decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(Component.text(lore, loreColor).decoration(TextDecoration.ITALIC, false)));
        item.setItemMeta(meta);
        return item;
    }

    private ClassId getMenuClassId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        String stored = item.getItemMeta().getPersistentDataContainer()
                .get(classMenuIdKey, PersistentDataType.STRING);
        return stored == null ? null : parseClassId(stored);
    }

    private void giveExperience(Player player, int amount, String reason) {
        if (!awardsKitXp(player.getUniqueId())) {
            return;
        }
        gameInstances.findByPlayer(player.getUniqueId()).ifPresent(game ->
                statistics.recordKitXp(
                        game, player.getUniqueId(), amount));
        int balance = playerKitXp.merge(player.getUniqueId(), amount, Integer::sum);
        savePlayerData();
        player.sendActionBar(Component.text("+" + amount + " XP: " + reason, NamedTextColor.GREEN));
        player.sendMessage(
                Component.text("+" + amount + " XP (" + reason + "). Balance: " + balance, NamedTextColor.GREEN));
    }

    private Optional<AdminXpCommand.Recipient> findAdminXpRecipient(String query) {
        Player online = Bukkit.getOnlinePlayers().stream()
                .filter(player -> player.getName().equalsIgnoreCase(query))
                .findFirst()
                .orElse(null);
        if (online != null) {
            playerNames.put(online.getUniqueId(), online.getName());
            return Optional.of(AdminXpCommand.Recipient.online(online));
        }

        UUID playerId = findKnownPlayerId(query);
        if (playerId == null) {
            return Optional.empty();
        }
        return Optional.of(AdminXpCommand.Recipient.offline(
                playerId,
                playerNames.getOrDefault(playerId, query)));
    }

    private int addAdminXp(UUID playerId, int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Admin XP grant must be positive");
        }
        int balance = Math.addExact(playerKitXp.getOrDefault(playerId, 0), amount);
        playerKitXp.put(playerId, balance);
        savePlayerData();
        return balance;
    }

    private boolean spendCurrency(Player player, int amount) {
        int balance = getCurrency(player);
        if (balance < amount) {
            return false;
        }

        playerKitXp.put(player.getUniqueId(), balance - amount);
        savePlayerData();
        return true;
    }

    private int getCurrency(Player player) {
        return playerKitXp.getOrDefault(player.getUniqueId(), 0);
    }

    private boolean handleStatsCommand(Player player, String[] args) {
        if (args.length > 2) {
            player.sendMessage(Component.text(
                    "Usage: /stats [player] [public|hosted]",
                    NamedTextColor.RED));
            return true;
        }
        boolean firstIsCategory = args.length > 0
                && isStatsCategory(args[0]);
        if (args.length == 2 && !isStatsCategory(args[1])) {
            player.sendMessage(Component.text(
                    "Stats category must be public or hosted.",
                    NamedTextColor.RED));
            return true;
        }
        UUID targetId = args.length == 0 || firstIsCategory
                ? player.getUniqueId()
                : findKnownPlayerId(args[0]);
        if (targetId == null) {
            player.sendMessage(Component.text("No stats found for that player.", NamedTextColor.RED));
            return true;
        }

        String name = playerNames.getOrDefault(
                targetId,
                args.length == 0 || firstIsCategory
                        ? player.getName() : args[0]);
        String categoryArgument = firstIsCategory
                ? args[0]
                : args.length == 2 ? args[1] : "public";
        GameStatisticsCategory category =
                StatsApiPresenter.parseCategory(categoryArgument);
        PlayerStatistics stats = statistics.snapshot(targetId, category);
        openStatsGui(player, name, category, stats);
        return true;
    }

    private void openStatsGui(
            Player viewer,
            String playerName,
            GameStatisticsCategory category,
            PlayerStatistics stats
    ) {
        String categoryName =
                category == GameStatisticsCategory.PUBLIC_GAME_STATS
                        ? "Public" : "Hosted";
        Inventory inventory = Bukkit.createInventory(
                new StatsGuiHolder(),
                27,
                Component.text(playerName + "'s " + categoryName
                        + " Stats"));
        inventory.setItem(4, cosmeticMenuItem(
                Material.PLAYER_HEAD,
                playerName,
                NamedTextColor.GOLD,
                categoryName + " Annihilation stats",
                "K/D: " + stats.killDeathRatio()));
        inventory.setItem(10, cosmeticMenuItem(
                Material.IRON_SWORD,
                "Combat",
                NamedTextColor.RED,
                "Total Kills: " + stats.totalKills(),
                "Melee Kills: " + stats.kills(),
                "Bow Kills: " + stats.bowKills(),
                "Deaths: " + stats.deaths(),
                "Assists: " + stats.assists()));
        inventory.setItem(12, cosmeticMenuItem(
                Material.BOW,
                "Bow Kills",
                NamedTextColor.YELLOW,
                "Bow Kills: " + stats.bowKills()));
        inventory.setItem(14, cosmeticMenuItem(
                Material.END_STONE,
                "Nexus",
                NamedTextColor.LIGHT_PURPLE,
                "Nexus Damage: " + stats.nexusDamage(),
                "Nexus Hits: " + stats.nexusHits(),
                "Nexus Heals: " + stats.nexusHeals(),
                "Nexus Final Blows: " + stats.nexusFinalBlows()));
        inventory.setItem(16, cosmeticMenuItem(
                Material.GOLDEN_APPLE,
                "Rounds",
                NamedTextColor.GREEN,
                "Games: " + stats.gamesPlayed(),
                "Wins: " + stats.wins(),
                "Losses: " + stats.losses(),
                "Games Hosted: " + stats.gamesHosted()));
        viewer.openInventory(inventory);
    }

    private boolean isStatsCategory(String value) {
        return value.equalsIgnoreCase("public")
                || value.equalsIgnoreCase("hosted");
    }

    private UUID findKnownPlayerId(String input) {
        try {
            UUID uuid = UUID.fromString(input);
            return statistics.knownPlayerIds().contains(uuid)
                    || playerNames.containsKey(uuid) ? uuid : null;
        } catch (IllegalArgumentException ignored) {
            String normalized = input.toLowerCase(Locale.ROOT);
            for (Map.Entry<UUID, String> entry : playerNames.entrySet()) {
                if (entry.getValue().toLowerCase(Locale.ROOT).equals(normalized)) {
                    return entry.getKey();
                }
            }
        }
        return null;
    }

    private RankPlayerDirectory rankPlayerDirectory() {
        return new RankPlayerDirectory() {
            @Override
            public Optional<RankPlayer> find(String query) {
                Player online = Bukkit.getOnlinePlayers().stream()
                        .filter(player -> player.getName().equalsIgnoreCase(query))
                        .findFirst()
                        .orElse(null);
                if (online != null) {
                    playerNames.put(online.getUniqueId(), online.getName());
                    return Optional.of(RankPlayer.online(online));
                }
                UUID playerId = findKnownPlayerId(query);
                if (playerId == null) {
                    return Optional.empty();
                }
                return Optional.of(new RankPlayer(
                        playerId,
                        playerNames.getOrDefault(playerId, query),
                        Optional.empty()));
            }

            @Override
            public java.util.Collection<String> knownNames() {
                Set<String> names = new HashSet<>(playerNames.values());
                Bukkit.getOnlinePlayers().forEach(player -> names.add(player.getName()));
                return List.copyOf(names);
            }
        };
    }

    private void loadPlayerData() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().warning("Could not create plugin data folder.");
        }

        playerDataFile = new File(getDataFolder(), "playerdata.yml");
        playerData = YamlConfiguration.loadConfiguration(playerDataFile);
        GameStatisticsYaml.LoadResult loadedStatistics =
                GameStatisticsYaml.load(playerData);
        statistics = loadedStatistics.ledger();
        loadedStatistics.problems().forEach(problem ->
                getLogger().warning("Player statistics: " + problem));
        ConfigurationSection players = playerData.getConfigurationSection("players");
        if (players == null) {
            return;
        }

        for (String key : players.getKeys(false)) {
            UUID uuid;
            try {
                uuid = UUID.fromString(key);
            } catch (IllegalArgumentException ignored) {
                continue;
            }

            String path = "players." + key;
            String storedName = playerData.getString(path + ".name");
            if (storedName != null && !storedName.isBlank()) {
                playerNames.put(uuid, storedName);
            }
            playerKitXp.put(uuid, playerData.getInt(path + ".xp", 0));
            rankXpService.restoreRankXp(uuid, RankXpDataField.read(playerData, path));
            ClassId selected = parseStoredClassId(playerData.getString(path + ".selectedKit"));
            if (selected != null && classFramework.registry().find(selected).isPresent()) {
                selectedClasses.put(uuid, selected);
            }

            Set<ClassId> classes = new HashSet<>();
            classes.add(OfficialClassIds.CIVILIAN);
            for (String kitName : playerData.getStringList(path + ".ownedKits")) {
                ClassId classId = parseStoredClassId(kitName);
                if (classId != null) {
                    classes.add(classId);
                }
            }
            ownedClasses.put(uuid, classes);

            Map<ClassId, Map<Integer, String>> layouts = new HashMap<>();
            ConfigurationSection layoutsSection = playerData.getConfigurationSection(path + ".kitLayouts");
            if (layoutsSection != null) {
                for (String kitName : layoutsSection.getKeys(false)) {
                    ClassId classId = parseStoredClassId(kitName);
                    if (classId == null) {
                        continue;
                    }

                    Map<Integer, String> layout = new HashMap<>();
                    ConfigurationSection kitSection = layoutsSection.getConfigurationSection(kitName);
                    if (kitSection == null) {
                        continue;
                    }

                    for (String slotKey : kitSection.getKeys(false)) {
                        try {
                            int slot = Integer.parseInt(slotKey);
                            String itemId = kitSection.getString(slotKey);
                            if (slot >= 0 && slot < 36 && itemId != null && !itemId.isBlank()) {
                                layout.put(slot, itemId);
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                    layouts.put(classId, layout);
                }
            }
            if (!layouts.isEmpty()) {
                classLayouts.put(uuid, layouts);
            }

            selectedKillEffects.put(uuid, parseStoredCosmetic(
                    playerData.getString(path + ".cosmetics.killEffect"), KillEffect.class, KillEffect.DEFAULT));
            selectedKillSounds.put(uuid, parseStoredCosmetic(
                    playerData.getString(path + ".cosmetics.killSound"), KillSound.class, KillSound.DEFAULT));
            selectedKillMessages.put(uuid, parseStoredCosmetic(
                    playerData.getString(path + ".cosmetics.killMessage"), KillMessage.class, KillMessage.DEFAULT));
            selectedNexusMessages.put(uuid, parseStoredCosmetic(
                    playerData.getString(path + ".cosmetics.nexusMessage"), NexusMessage.class, NexusMessage.DEFAULT));
        }
    }

    private void savePlayerData() {
        if (playerDataFile == null) {
            return;
        }

        YamlConfiguration data = new YamlConfiguration();
        data.set("schemaVersion",
                GameStatisticsYaml.PLAYER_DATA_SCHEMA_VERSION);
        for (UUID uuid : getKnownPlayerIds()) {
            String path = "players." + uuid;
            data.set(path + ".name", playerNames.get(uuid));
            data.set(path + ".xp", playerKitXp.getOrDefault(uuid, 0));
            RankXpDataField.write(data, path, rankXpService == null
                    ? 0L : rankXpService.getRankXp(uuid));
            data.set(path + ".selectedKit", selectedClasses
                    .getOrDefault(uuid, OfficialClassIds.CIVILIAN).value());
            Set<ClassId> classes = new HashSet<>(ownedClasses.getOrDefault(
                    uuid, Set.of(OfficialClassIds.CIVILIAN)));
            classes.add(OfficialClassIds.CIVILIAN);
            List<String> kitNames = new ArrayList<>();
            for (ClassId classId : classes) {
                kitNames.add(classId.value());
            }
            kitNames.sort(String::compareTo);
            data.set(path + ".ownedKits", kitNames);

            Map<ClassId, Map<Integer, String>> layouts = classLayouts.get(uuid);
            if (layouts != null) {
                for (Map.Entry<ClassId, Map<Integer, String>> classEntry : layouts.entrySet()) {
                    for (Map.Entry<Integer, String> slotEntry : classEntry.getValue().entrySet()) {
                        data.set(path + ".kitLayouts." + classEntry.getKey().value() + "." + slotEntry.getKey(),
                                slotEntry.getValue());
                    }
                }
            }

            data.set(path + ".cosmetics.killEffect", selectedKillEffects.getOrDefault(uuid, KillEffect.DEFAULT).name());
            data.set(path + ".cosmetics.killSound", selectedKillSounds.getOrDefault(uuid, KillSound.DEFAULT).name());
            data.set(path + ".cosmetics.killMessage",
                    selectedKillMessages.getOrDefault(uuid, KillMessage.DEFAULT).name());
            data.set(path + ".cosmetics.nexusMessage",
                    selectedNexusMessages.getOrDefault(uuid, NexusMessage.DEFAULT).name());
        }
        GameStatisticsYaml.write(data, statistics);

        try {
            data.save(playerDataFile);
            playerData = data;
        } catch (IOException exception) {
            getLogger().warning("Could not save player data: " + exception.getMessage());
        }
    }

    private Set<UUID> getKnownPlayerIds() {
        Set<UUID> ids = new HashSet<>();
        ids.addAll(playerKitXp.keySet());
        if (rankXpService != null) {
            ids.addAll(rankXpService.knownPlayerIds());
        }
        ids.addAll(statistics.knownPlayerIds());
        ids.addAll(playerNames.keySet());
        ids.addAll(selectedClasses.keySet());
        ids.addAll(ownedClasses.keySet());
        ids.addAll(classLayouts.keySet());
        ids.addAll(selectedKillEffects.keySet());
        ids.addAll(selectedKillSounds.keySet());
        ids.addAll(selectedKillMessages.keySet());
        ids.addAll(selectedNexusMessages.keySet());
        return ids;
    }

    private <T extends Enum<T>> T parseStoredCosmetic(String value, Class<T> enumClass, T fallback) {
        if (value == null) {
            return fallback;
        }

        try {
            return Enum.valueOf(enumClass, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    private ClassId parseStoredClassId(String className) {
        if (className == null) {
            return null;
        }

        try {
            return ClassId.of(className);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private void applyKit(Player player) {
        ClassId classId = getSelectedClass(player);
        Kit legacyKit = Kit.fromClassId(classId);
        activeClasses.put(player.getUniqueId(), classId);
        if (classFramework != null) {
            classFramework.freshSpawns().recordSpawn(player.getUniqueId());
            classFramework.players().select(player.getUniqueId(), classId);
            classFramework.players().activate(player.getUniqueId(), classId);
        }
        if (classFramework != null
                && classFramework.registry().require(classId).frameworkManaged()) {
            classFramework.loadouts().apply(
                    player,
                    classFramework.registry().require(classId).loadout(),
                    getSavedKitLayout(player.getUniqueId(), classId),
                    getTeamArmorColor(player));
            classFramework.nexusCompass().prepare(player);
            return;
        }
        if (legacyKit == null) {
            throw new IllegalStateException("Non-framework class has no legacy adapter: " + classId);
        }
        clearInventory(player);
        Color armorColor = getTeamArmorColor(player);
        player.getInventory().setHelmet(coloredLeatherArmor(Material.LEATHER_HELMET, armorColor));
        player.getInventory().setChestplate(coloredLeatherArmor(Material.LEATHER_CHESTPLATE, armorColor));
        player.getInventory().setLeggings(coloredLeatherArmor(Material.LEATHER_LEGGINGS, armorColor));
        player.getInventory().setBoots(coloredLeatherArmor(Material.LEATHER_BOOTS, armorColor));
        applyKitInventoryLayout(player, legacyKit);
    }

    private void applyKitInventoryLayout(Player player, Kit kit) {
        Map<String, ItemStack> templates = getKitItemTemplates(kit.classId);
        Map<Integer, String> layout = getSavedKitLayout(player.getUniqueId(), kit.classId);
        Set<String> placed = new HashSet<>();

        for (Map.Entry<Integer, String> entry : layout.entrySet()) {
            int slot = entry.getKey();
            String itemId = entry.getValue();
            ItemStack item = templates.get(itemId);
            if (slot >= 0 && slot < 36 && item != null && !placed.contains(itemId)) {
                player.getInventory().setItem(slot, item.clone());
                placed.add(itemId);
            }
        }

        for (Map.Entry<String, ItemStack> entry : templates.entrySet()) {
            if (!placed.contains(entry.getKey())) {
                player.getInventory().addItem(entry.getValue().clone());
            }
        }
    }

    private Map<String, ItemStack> getKitItemTemplates(ClassId classId) {
        Map<String, ItemStack> items = new LinkedHashMap<>();
        if (classFramework != null
                && classFramework.registry().require(classId).frameworkManaged()) {
            classFramework.registry().require(classId).loadout().entries().stream()
                    .filter(entry -> entry.defaultPosition() instanceof InventoryPosition)
                    .forEach(entry -> items.put(
                            entry.item().id().itemId(), classFramework.itemFactory().create(entry.item())));
            return items;
        }
        Kit kit = Kit.fromClassId(classId);
        if (kit == null) {
            throw new IllegalStateException("Non-framework class has no legacy adapter: " + classId);
        }
        return getLegacyKitItemTemplates(kit);
    }

    private Map<String, ItemStack> getLegacyKitItemTemplates(Kit kit) {
        Map<String, ItemStack> items = new LinkedHashMap<>();
        items.put("sword", kitItem("sword", kitDefaultItem(Material.WOODEN_SWORD)));
        items.put("pickaxe", kitItem("pickaxe", kitDefaultItem(Material.WOODEN_PICKAXE)));
        items.put("shovel", kitItem("shovel", kitDefaultItem(Material.WOODEN_SHOVEL)));
        items.put("axe", kitItem("axe", kitDefaultItem(Material.WOODEN_AXE)));
        items.put("food", kitItem("food", kitDefaultItem(Material.COOKED_BEEF, 16)));

        if (kit == Kit.TRANSPORTER) {
            items.put("portal_quartz",
                    kitItem("portal_quartz", namedAbilityItem(Material.QUARTZ, "Portal Quartz", NamedTextColor.AQUA)));
        }

        return items;
    }

    private Map<Integer, String> getSavedKitLayout(UUID uuid, ClassId classId) {
        Map<Integer, String> saved = classLayouts.getOrDefault(uuid, Map.of()).getOrDefault(classId, Map.of());
        if (classFramework == null) {
            return saved;
        }
        Map<String, String> aliases = classFramework.registry().require(classId).legacyItemIdAliases();
        if (aliases.isEmpty()) {
            return saved;
        }
        Map<Integer, String> migrated = new HashMap<>();
        saved.forEach((slot, itemId) -> migrated.put(slot, aliases.getOrDefault(itemId, itemId)));
        return Map.copyOf(migrated);
    }

    private void saveKitLayout(Player player, ClassId classId, Inventory inventory) {
        Map<Integer, String> layout = new HashMap<>();
        Set<String> seen = new HashSet<>();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            String itemId = getKitItemId(inventory.getItem(slot));
            if (itemId != null && seen.add(itemId)) {
                layout.put(slot, itemId);
            }
        }

        classLayouts.computeIfAbsent(player.getUniqueId(), ignored -> new HashMap<>()).put(classId, layout);
        savePlayerData();
        String displayName = classFramework.registry().require(classId).metadata().displayName();
        player.sendActionBar(Component.text(displayName + " layout saved.", NamedTextColor.GREEN));
    }

    private ItemStack kitItem(String itemId, ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(kitItemIdKey, PersistentDataType.STRING, itemId);
        item.setItemMeta(meta);
        return item;
    }

    private String getKitItemId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }

        if (classFramework != null) {
            String frameworkItemId = classFramework.itemTagger().identify(item)
                    .map(id -> id.itemId())
                    .orElse(null);
            if (frameworkItemId != null) {
                return frameworkItemId;
            }
        }

        return item.getItemMeta().getPersistentDataContainer().get(kitItemIdKey, PersistentDataType.STRING);
    }

    private ItemStack namedItem(Material material, String name, NamedTextColor color) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack kitDefaultItem(Material material) {
        return kitDefaultItem(material, 1);
    }

    private ItemStack kitDefaultItem(Material material, int amount) {
        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(kitDefaultItemKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack namedKitItem(Material material, String name, NamedTextColor color) {
        ItemStack item = namedItem(material, name, color);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(kitDefaultItemKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack namedAbilityItem(Material material, String name, NamedTextColor color) {
        return namedAbilityItem(material, name, color, 1);
    }

    private ItemStack namedAbilityItem(Material material, String name, NamedTextColor color, int amount) {
        ItemStack item = namedKitItem(material, name, color);
        item.setAmount(amount);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(kitAbilityItemKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack coloredLeatherArmor(Material material, Color color) {
        ItemStack item = kitDefaultItem(material);
        LeatherArmorMeta meta = (LeatherArmorMeta) item.getItemMeta();
        meta.setColor(color);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isKitDefaultItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }

        Byte value = item.getItemMeta().getPersistentDataContainer().get(kitDefaultItemKey, PersistentDataType.BYTE);
        return value != null && value == (byte) 1;
    }

    private boolean isKitAbilityItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }

        Byte value = item.getItemMeta().getPersistentDataContainer().get(kitAbilityItemKey, PersistentDataType.BYTE);
        return value != null && value == (byte) 1;
    }

    private boolean destroysWhenDropped(ItemStack item) {
        return classFramework != null && classFramework.itemTagger().identify(item)
                .map(id -> DropDestroyableClassItems.contains(id, item.getType()))
                .orElse(false);
    }

    private boolean hasAutoSmelt(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }

        Byte value = item.getItemMeta().getPersistentDataContainer().get(autoSmeltKey, PersistentDataType.BYTE);
        return value != null && value == (byte) 1;
    }

    private int getThorLevel(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return 0;
        }

        Integer value = item.getItemMeta().getPersistentDataContainer().get(thorLevelKey, PersistentDataType.INTEGER);
        return value == null ? 0 : Math.max(0, Math.min(3, value));
    }

    private int getReplenishLevel(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return 0;
        }

        Integer value = item.getItemMeta().getPersistentDataContainer().get(replenishLevelKey,
                PersistentDataType.INTEGER);
        return value == null ? 0 : Math.max(0, Math.min(3, value));
    }

    private void chargeSupplementalEnchantLevels(
            Player player,
            int startingLevel,
            int fullLevelCost,
            int enchantButton
    ) {
        player.setLevel(EnchantingLevelCharge.remainingBeforeVanillaCharge(
                startingLevel, fullLevelCost, enchantButton));
        player.setExp(0.0F);
    }

    private void maybeApplyCustomEnchant(Player player, ItemStack item, int fullLevelCost) {
        if (item == null || fullLevelCost < 30) {
            return;
        }

        Material type = item.getType();
        if (isPickaxe(type) && !hasAutoSmelt(item) && ThreadLocalRandom.current().nextDouble() < 0.12D) {
            applyAutoSmelt(item);
            player.sendMessage(Component.text("Custom enchant gained: Auto Smelt", NamedTextColor.GOLD));
            return;
        }

        if (isThorWeapon(type) && ThreadLocalRandom.current().nextDouble() < 0.14D) {
            int rolledLevel = rollThorLevel();
            int currentLevel = getThorLevel(item);
            if (rolledLevel > currentLevel) {
                applyThor(item, rolledLevel);
                player.sendMessage(
                        Component.text("Custom enchant gained: Thor " + toRoman(rolledLevel), NamedTextColor.YELLOW));
            }
            return;
        }

        if (isArmor(type) && ThreadLocalRandom.current().nextDouble() < 0.12D) {
            int rolledLevel = rollThorLevel();
            int currentLevel = getReplenishLevel(item);
            if (rolledLevel > currentLevel) {
                applyReplenish(item, rolledLevel);
                player.sendMessage(Component.text("Custom enchant gained: Replenish " + toRoman(rolledLevel),
                        NamedTextColor.GREEN));
            }
        }
    }

    private void applyAutoSmelt(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(autoSmeltKey, PersistentDataType.BYTE, (byte) 1);
        addCustomEnchantLore(meta,
                Component.text("Auto Smelt", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        item.setItemMeta(meta);
    }

    private void applyThor(ItemStack item, int level) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(thorLevelKey, PersistentDataType.INTEGER, level);
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.removeIf(component -> component.toString().contains("Thor "));
        lore.add(Component.text("Thor " + toRoman(level), NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC,
                false));
        meta.lore(lore);
        item.setItemMeta(meta);
    }

    private void applyReplenish(ItemStack item, int level) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(replenishLevelKey, PersistentDataType.INTEGER, level);
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.removeIf(component -> component.toString().contains("Replenish "));
        lore.add(Component.text("Replenish " + toRoman(level), NamedTextColor.GREEN).decoration(TextDecoration.ITALIC,
                false));
        meta.lore(lore);
        item.setItemMeta(meta);
    }

    private void addCustomEnchantLore(ItemMeta meta, Component line) {
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.add(line);
        meta.lore(lore);
    }

    private int rollThorLevel() {
        double roll = ThreadLocalRandom.current().nextDouble();
        if (roll < 0.15D) {
            return 3;
        }
        if (roll < 0.45D) {
            return 2;
        }
        return 1;
    }

    private int mergeThorLevels(int firstLevel, int secondLevel) {
        if (firstLevel <= 0) {
            return secondLevel;
        }
        if (secondLevel <= 0) {
            return firstLevel;
        }
        if (firstLevel == secondLevel) {
            return Math.min(3, firstLevel + 1);
        }
        return Math.max(firstLevel, secondLevel);
    }

    private void tryTriggerThor(Player attacker, Player victim) {
        int level = getThorLevel(attacker.getInventory().getItemInMainHand());
        if (level <= 0 || !areEnemyPluginTeams(attacker, victim)) {
            return;
        }

        long now = System.currentTimeMillis();
        if (thorImmunityUntil.getOrDefault(victim.getUniqueId(), 0L) > now) {
            return;
        }

        double chance = switch (level) {
            case 1 -> 0.04D;
            case 2 -> 0.07D;
            default -> 0.10D;
        };
        if (ThreadLocalRandom.current().nextDouble() >= chance) {
            return;
        }

        thorImmunityUntil.put(victim.getUniqueId(), now + 3_000L);
        World world = victim.getWorld();
        world.strikeLightningEffect(victim.getLocation());
        double newHealth = victim.getHealth() - 2.0D;
        if (newHealth <= 0.0D) {
            victim.damage(1000.0D, attacker);
        } else {
            victim.setHealth(newHealth);
        }
    }

    private void tryTriggerReplenish(Player victim) {
        int level = getHighestReplenishLevel(victim);
        if (level <= 0) {
            return;
        }

        long now = System.currentTimeMillis();
        if (replenishCooldownUntil.getOrDefault(victim.getUniqueId(), 0L) > now) {
            return;
        }

        double chance = switch (level) {
            case 1 -> 0.04D;
            case 2 -> 0.07D;
            default -> 0.10D;
        };
        if (ThreadLocalRandom.current().nextDouble() >= chance) {
            return;
        }

        replenishCooldownUntil.put(victim.getUniqueId(), now + 3_000L);
        AttributeInstance maxHealth = victim.getAttribute(Attribute.MAX_HEALTH);
        double maximum = maxHealth == null ? 20.0D : maxHealth.getValue();
        double healedHealth = Math.min(maximum, victim.getHealth() + 2.0D);
        victim.setHealth(healedHealth);
        victim.getWorld().spawnParticle(Particle.HEART, victim.getLocation().add(0.0D, 1.2D, 0.0D), 5, 0.35D, 0.35D,
                0.35D, 0.01D);
        victim.sendActionBar(Component.text("Replenish healed you.", NamedTextColor.GREEN));
    }

    private int getHighestReplenishLevel(Player player) {
        int highest = 0;
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            highest = Math.max(highest, getReplenishLevel(armor));
        }
        return highest;
    }

    private boolean isPickaxe(Material material) {
        return material == Material.WOODEN_PICKAXE
                || material == Material.STONE_PICKAXE
                || material == Material.IRON_PICKAXE
                || material == Material.GOLDEN_PICKAXE
                || material == Material.DIAMOND_PICKAXE
                || material == Material.NETHERITE_PICKAXE;
    }

    private boolean isSword(Material material) {
        return material == Material.WOODEN_SWORD
                || material == Material.STONE_SWORD
                || material == Material.IRON_SWORD
                || material == Material.GOLDEN_SWORD
                || material == Material.DIAMOND_SWORD
                || material == Material.NETHERITE_SWORD;
    }

    private boolean isAxe(Material material) {
        return material == Material.WOODEN_AXE
                || material == Material.STONE_AXE
                || material == Material.IRON_AXE
                || material == Material.GOLDEN_AXE
                || material == Material.DIAMOND_AXE
                || material == Material.NETHERITE_AXE;
    }

    private boolean isThorWeapon(Material material) {
        return isSword(material) || isAxe(material);
    }

    private boolean isArmor(Material material) {
        return material.name().endsWith("_HELMET")
                || material.name().endsWith("_CHESTPLATE")
                || material.name().endsWith("_LEGGINGS")
                || material.name().endsWith("_BOOTS");
    }

    private String toRoman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            default -> "III";
        };
    }

    private boolean isPlayerInventorySlot(int rawSlot, int topInventorySize) {
        return rawSlot >= topInventorySize;
    }

    private Color getTeamArmorColor(Player player) {
        return getFrameworkTeam(player.getUniqueId())
                .map(team -> switch (team) {
                    case RED -> Color.fromRGB(170, 40, 40);
                    case BLUE -> Color.fromRGB(45, 85, 180);
                    case YELLOW -> Color.fromRGB(220, 190, 40);
                    case GREEN -> Color.fromRGB(45, 150, 65);
                })
                .orElse(Color.fromRGB(160, 120, 80));
    }

    private void playKillCosmetics(Player killer, Player victim) {
        Location location = victim.getLocation();
        if (selectedKillEffects.getOrDefault(killer.getUniqueId(), KillEffect.DEFAULT) == KillEffect.LIGHTNING
                && location.getWorld() != null) {
            location.getWorld().strikeLightningEffect(location);
        }

        if (selectedKillSounds.getOrDefault(killer.getUniqueId(), KillSound.DEFAULT) == KillSound.THUNDER
                && location.getWorld() != null) {
            location.getWorld().playSound(location, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 1.0f);
        }
    }

    private Component getKillMessage(Player killer, Player victim) {
        if (selectedKillMessages.getOrDefault(killer.getUniqueId(), KillMessage.DEFAULT) == KillMessage.POOPED_ON) {
            return Component.text(killer.getName(), getPlayerTeamColor(killer))
                    .append(Component.text(" pooped on ", NamedTextColor.GRAY))
                    .append(Component.text(victim.getName(), getPlayerTeamColor(victim)));
        }

        return Component.text(killer.getName(), getPlayerTeamColor(killer))
                .append(Component.text(" killed ", NamedTextColor.GRAY))
                .append(Component.text(victim.getName(), getPlayerTeamColor(victim)));
    }

    private void activateFairyBlessing(Player player, Player target) {
        long now = System.currentTimeMillis();
        long cooldownUntil = fairyBlessingCooldownUntil.getOrDefault(player.getUniqueId(), 0L);
        if (cooldownUntil > now) {
            sendCooldown(player, "Fairy Blessing", cooldownUntil - now);
            return;
        }

        fairyBlessingCooldownUntil.put(player.getUniqueId(),
                now + gameplaySettings.fairyBlessingCooldown().toMillis());
        target.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 15 * 20, 0, true, true));
        target.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 15 * 20, 0, true, true));
        player.sendActionBar(Component.text("Fairy Blessing -> " + target.getName(), NamedTextColor.LIGHT_PURPLE));
        target.sendActionBar(Component.text("Fairy Blessing from " + player.getName(), NamedTextColor.LIGHT_PURPLE));
    }

    private void activateFairyReprieve(Player player, Player target) {
        long now = System.currentTimeMillis();
        long cooldownUntil = fairyReprieveCooldownUntil.getOrDefault(player.getUniqueId(), 0L);
        if (cooldownUntil > now) {
            sendCooldown(player, "Fairy Reprieve", cooldownUntil - now);
            return;
        }

        fairyReprieveCooldownUntil.put(player.getUniqueId(),
                now + gameplaySettings.fairyReprieveCooldown().toMillis());
        removeNegativeEffects(target);
        target.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 10 * 20, 0, true, true));
        player.sendActionBar(Component.text("Fairy Reprieve -> " + target.getName(), NamedTextColor.LIGHT_PURPLE));
        target.sendActionBar(Component.text("Fairy Reprieve from " + player.getName(), NamedTextColor.LIGHT_PURPLE));
    }

    private void activateFairyHaste(Player player) {
        long now = System.currentTimeMillis();
        long cooldownUntil = fairyHasteCooldownUntil.getOrDefault(player.getUniqueId(), 0L);
        if (cooldownUntil > now) {
            sendCooldown(player, "Fairy Excavation", cooldownUntil - now);
            return;
        }

        fairyHasteCooldownUntil.put(player.getUniqueId(),
                now + gameplaySettings.fairyHasteCooldown().toMillis());
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 10 * 20, 0, true, true));
        player.sendActionBar(Component.text("Fairy Excavation active!", NamedTextColor.LIGHT_PURPLE));
    }

    private void sendCooldown(Player player, String name, long remainingMillis) {
        long remainingSeconds = (long) Math.ceil(remainingMillis / 1000.0D);
        player.sendActionBar(Component.text(name + " cooldown: " + remainingSeconds + "s", NamedTextColor.YELLOW));
    }

    private void removeNegativeEffects(Player target) {
        PotionEffectType[] negativeEffects = {
                PotionEffectType.SLOWNESS,
                PotionEffectType.MINING_FATIGUE,
                PotionEffectType.NAUSEA,
                PotionEffectType.BLINDNESS,
                PotionEffectType.HUNGER,
                PotionEffectType.WEAKNESS,
                PotionEffectType.POISON,
                PotionEffectType.WITHER,
                PotionEffectType.LEVITATION,
                PotionEffectType.DARKNESS
        };

        for (PotionEffectType effectType : negativeEffects) {
            target.removePotionEffect(effectType);
        }
    }

    private void tryTriggerFairyBowLift(EntityDamageByEntityEvent event, Player attacker, Player victim) {
        if (!(event.getDamager() instanceof Projectile projectile)
                || !projectile.getPersistentDataContainer().has(fairyBowProjectileKey, PersistentDataType.BYTE)
                || !areEnemyPluginTeams(attacker, victim)) {
            return;
        }

        long now = System.currentTimeMillis();
        long immuneUntil = fairyBowTargetImmuneUntil.getOrDefault(victim.getUniqueId(), 0L);
        if (immuneUntil > now) {
            return;
        }

        fairyBowTargetImmuneUntil.put(victim.getUniqueId(),
                now + gameplaySettings.fairyBowTargetImmunity().toMillis());
        victim.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 3 * 20, 0, true, true));
        attacker.sendActionBar(Component.text("Fairy Lift hit " + victim.getName(), NamedTextColor.LIGHT_PURPLE));
    }

    private void clearInventory(Player player) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.getInventory().setItemInOffHand(null);
    }

    private void damageNexus(NexusTeam nexus, Player player) {
        TeamId nexusTeam = nexus == NexusTeam.RED ? TeamId.RED : TeamId.BLUE;
        int hp = currentNexusHealth(nexusTeam);
        if (hp <= 0) {
            return;
        }

        GamePhase phase = classFramework.phases().current()
                .orElseThrow(() -> new IllegalStateException(
                        "A running round must have an active game phase"));
        int damage = publicGame.nexuses().damage(nexusTeam, phase.nexusDamage());
        hp = currentNexusHealth(nexusTeam);

        tryFairyPickaxeNexusHeal(player);
        classFramework.nexusDamage().afterDamage(
                player,
                nexus == NexusTeam.RED ? TeamId.RED : TeamId.BLUE,
                damage,
                phase);
        if (rankMatches != null && awardsRankXp(player.getUniqueId())) {
            rankMatches.recordActivity(player.getUniqueId(), Instant.now());
            rankMatches.recordNexusDamage(
                    UUID.randomUUID(), player.getUniqueId(), damage);
        }

        String name = nexus == NexusTeam.RED ? "Red" : "Blue";
        NamedTextColor color = nexus == NexusTeam.RED ? NamedTextColor.RED : NamedTextColor.BLUE;
        Component damageMessage = getNexusDamageMessage(player, name, color);
        statistics.recordNexusDamage(
                publicGame, player.getUniqueId(), damage, hp == 0);
        giveExperience(player, gameplaySettings.nexusDamageXp(), "Nexus damage");
        player.sendActionBar(damageMessage);
        sendPublicMessage(damageMessage);
        updatePublicGameSidebar();

        if (hp == 0) {
            giveExperience(player, gameplaySettings.nexusDestroyXp(), "Nexus destroyed");
            if (rankMatches != null && awardsRankXp(player.getUniqueId())) {
                getFrameworkTeam(player.getUniqueId()).ifPresent(attackingTeam ->
                        rankMatches.recordNexusDestroyed(
                                attackingTeam,
                                player.getUniqueId(),
                                Instant.now(),
                                playerId -> Optional.ofNullable(Bukkit.getPlayer(playerId))
                                        .filter(this::isActiveRankParticipant)
                                        .isPresent()));
            }
            setNexusBlock(nexus, gameplaySettings.destroyedNexusMaterial());
            sendPublicMessage(Component.text(
                    name + " Nexus has been destroyed!", color));
            endGame(nexus == NexusTeam.RED ? NexusTeam.BLUE : NexusTeam.RED);
        }
    }

    private NexusRepairResult repairFrameworkNexus(Player source, TeamId team, int amount) {
        Player checkedSource = Objects.requireNonNull(source, "source");
        TeamId checkedTeam = Objects.requireNonNull(team, "team");
        if (amount <= 0) {
            throw new IllegalArgumentException("Nexus repair amount must be positive");
        }

        GameInstance game = gameInstances.findByPlayer(
                        checkedSource.getUniqueId())
                .filter(candidate -> candidate.lifecycle()
                        == GameLifecycleState.RUNNING)
                .orElse(null);
        int previous = game == null
                || !game.nexuses().snapshot().containsKey(checkedTeam)
                ? 0
                : game.nexuses().require(checkedTeam)
                .currentHealth();
        if (game == null
                || previous <= 0
                || getFrameworkTeam(checkedSource.getUniqueId())
                .filter(checkedTeam::equals)
                .isEmpty()) {
            return new NexusRepairResult(previous, previous);
        }

        int repaired = game.nexuses().repair(checkedTeam, amount);
        int current = game.nexuses().require(
                checkedTeam).currentHealth();
        statistics.recordNexusHeal(
                game, checkedSource.getUniqueId(), repaired);
        updateSidebar();
        return new NexusRepairResult(previous, current);
    }

    private Optional<NexusSnapshot> frameworkNexusSnapshot(
            UUID playerId,
            TeamId team
    ) {
        GameInstance game = gameInstances.findByPlayer(playerId)
                .filter(candidate -> candidate.nexuses()
                        .snapshot().containsKey(team))
                .orElse(null);
        if (game == null) {
            return Optional.empty();
        }
        GameMapDefinition map = mapForGame(game);
        var definition = map.requireTeam(team);
        MapBlockPosition nexus = definition.nexus();
        MapPoint defender = definition.defenderSpawn();
        MapPoint rift = definition.riftEnemyLanding();
        return Optional.of(new NexusSnapshot(
                team,
                worldLocation(
                        game.worldId(),
                        nexus.x(), nexus.y(), nexus.z()),
                worldLocation(
                        game.worldId(),
                        defender.x(), defender.y(), defender.z()),
                worldLocation(
                        game.worldId(),
                        rift.x(), rift.y(), rift.z()),
                game.nexuses().require(team).currentHealth(),
                game.nexuses().require(team).startingHealth()));
    }

    private List<NexusTarget> nexusTargetsFor(UUID playerId) {
        GameInstance game = gameInstances.findByPlayer(playerId)
                .orElse(null);
        if (game == null) {
            return List.of(
                    new NexusTarget(TeamId.RED, redNexusBlock()),
                    new NexusTarget(TeamId.BLUE, blueNexusBlock()));
        }
        GameMapDefinition map = mapForGame(game);
        return game.teams().configuredTeams().stream()
                .sorted()
                .map(team -> {
                    MapBlockPosition point =
                            map.requireTeam(team).nexus();
                    return new NexusTarget(
                            team,
                            worldLocation(
                                    game.worldId(),
                                    point.x(),
                                    point.y(),
                                    point.z()));
                })
                .toList();
    }

    private Component getNexusDamageMessage(Player player, String nexusName, NamedTextColor nexusColor) {
        if (selectedNexusMessages.getOrDefault(player.getUniqueId(), NexusMessage.DEFAULT) == NexusMessage.EXPLODED) {
            return Component.text(player.getName(), getPlayerTeamColor(player))
                    .append(Component.text(" exploded ", NamedTextColor.GRAY))
                    .append(Component.text(nexusName + " Nexus", nexusColor));
        }

        return Component.text(nexusName + " Nexus", nexusColor)
                .append(Component.text(" was damaged by ", NamedTextColor.GRAY))
                .append(Component.text(player.getName(), getPlayerTeamColor(player)));
    }

    private void tryFairyPickaxeNexusHeal(Player player) {
        if (!getBossLootId(player.getInventory().getItemInMainHand()).equals(BossLootItem.FAIRY_PICKAXE.modelId)
                || ThreadLocalRandom.current().nextInt(5) != 0) {
            return;
        }

        int redHealth = currentNexusHealth(TeamId.RED);
        int blueHealth = currentNexusHealth(TeamId.BLUE);
        if (isOnTeam(player, RED_TEAM) && redHealth > 0
                && redHealth < publicGame.nexuses().require(TeamId.RED).startingHealth()) {
            publicGame.nexuses().repair(TeamId.RED, 1);
            player.sendActionBar(Component.text("Fairy's Touch restored Red Nexus +1 HP", NamedTextColor.LIGHT_PURPLE));
        } else if (isOnTeam(player, BLUE_TEAM) && blueHealth > 0
                && blueHealth < publicGame.nexuses().require(TeamId.BLUE).startingHealth()) {
            publicGame.nexuses().repair(TeamId.BLUE, 1);
            player.sendActionBar(
                    Component.text("Fairy's Touch restored Blue Nexus +1 HP", NamedTextColor.LIGHT_PURPLE));
        }
    }

    private void syncFairyArmorHealth(Player player) {
        int pieces = countEquippedFairyArmor(player);
        double targetMaxHealth = 20.0D + pieces * gameplaySettings.fairyArmorHealthBonusPerPiece();
        setPlayerMaxHealth(player, targetMaxHealth);
    }

    private void setPlayerMaxHealth(Player player, double maxHealthValue) {
        AttributeInstance maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth == null) {
            return;
        }

        if (Math.abs(maxHealth.getBaseValue() - maxHealthValue) > 0.01D) {
            double oldMax = maxHealth.getBaseValue();
            maxHealth.setBaseValue(maxHealthValue);
            if (maxHealthValue > oldMax) {
                player.setHealth(Math.min(maxHealthValue, player.getHealth() + (maxHealthValue - oldMax)));
            } else if (player.getHealth() > maxHealthValue) {
                player.setHealth(maxHealthValue);
            }
        }
    }

    private int countEquippedFairyArmor(Player player) {
        int pieces = 0;
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            if (getBossLootItem(armor) != null && getBossLootItem(armor).isArmor()) {
                pieces++;
            }
        }
        return pieces;
    }

    private String getBossLootId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return "";
        }
        String id = item.getItemMeta().getPersistentDataContainer().get(bossLootKey, PersistentDataType.STRING);
        return id == null ? "" : id;
    }

    private BossLootItem getBossLootItem(ItemStack item) {
        String id = getBossLootId(item);
        for (BossLootItem loot : BossLootItem.values()) {
            if (loot.modelId.equals(id)) {
                return loot;
            }
        }
        return null;
    }

    private void resetNexuses() {
        publicGame.nexuses().reset();
        setNexusBlock(NexusTeam.RED, gameplaySettings.activeNexusMaterial());
        setNexusBlock(NexusTeam.BLUE, gameplaySettings.activeNexusMaterial());
        updateSidebar();
    }

    private void createPublicGameInstance() {
        if (publicGame != null) {
            throw new IllegalStateException("The Public game instance is already registered");
        }
        UUID gameId = UUID.randomUUID();
        String mapTemplateId = mapTemplates.defaultMapId();
        String worldId = GameWorldManager.worldIdFor(mapTemplateId, gameId);
        GameInstance candidate = GameInstance.builder(GameCategory.PUBLIC)
                .id(gameId)
                .displayId("annihilation-" + gameId.toString().substring(0, 12))
                .mapTemplateId(mapTemplateId)
                .worldId(worldId)
                .phases(classFramework.phases())
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .startingNexusHealth(gameplaySettings.maximumNexusHealth())
                .lifecycle(GameLifecycleState.LOBBY)
                .build();
        World arena = gameProvisioner.provision(candidate);
        try {
            publicGame = candidate;
            captureGameWorldBaseline(candidate.id(), arena);
            mapSettings = mapSettings.inActiveWorld(worldId);
            applyMapFeatures(sourceMapFeatures);
            configureWorldRules(arena, gameplaySettings.arenaWeatherCycle());
            getLogger().info(mapSettings.activeMap().displayName()
                    + " Public instance ready in disposable world '"
                    + worldId + "'.");
        } catch (RuntimeException failure) {
            publicGame = null;
            try {
                restoreGameWorldBaselines(candidate.id());
                gameProvisioner.destroy(candidate.id());
            } catch (RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    private void completePublicGameAndPrepareNext() {
        if (publicGame == null) {
            return;
        }
        UUID completedGameId = publicGame.id();
        if (classPortals != null) {
            classPortals.unregister(completedGameId);
        }
        if (abandonment != null) {
            abandonment.cancel(completedGameId);
        }
        Optional<PublicVotingService.Snapshot> nextVoting =
                publicVoting.takeForPromotion(completedGameId);
        teamQueues.clearScope(completedGameId);
        if (publicJoins != null) {
            publicJoins.clearGame(completedGameId);
        }
        Instant now = Instant.now();
        if (!publicGame.lifecycle().terminal()) {
            if (publicGame.lifecycle() != GameLifecycleState.ENDING) {
                publicGame.transitionTo(GameLifecycleState.ENDING, now);
            }
            publicGame.transitionTo(GameLifecycleState.ENDED, now);
        }
        restoreGameWorldBaselines(completedGameId);
        gameProvisioner.destroy(completedGameId);
        publicGame = null;
        if (runtimeInitialized) {
            createPublicGameInstance();
            nextVoting.ifPresent(this::promotePublicVoting);
        }
    }

    private void updatePublicAbandonment() {
        if (abandonment == null
                || publicGame == null
                || publicGame.lifecycle()
                != GameLifecycleState.RUNNING) {
            return;
        }
        abandonment.update(
                publicGame,
                this::onlinePublicParticipantCount,
                this::abandonPublicGame);
    }

    private int onlinePublicParticipantCount() {
        if (publicGame == null) {
            return 0;
        }
        return (int) publicGame.participants().stream()
                .filter(playerId -> publicGame.rejoins()
                        .find(playerId).isEmpty())
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .filter(Player::isOnline)
                .filter(player -> isInActiveInstanceWorld(
                        player, publicGame))
                .count();
    }

    private boolean isInActiveInstanceWorld(
            Player player,
            GameInstance game
    ) {
        String worldId = player.getWorld().getName();
        return worldId.equals(game.worldId())
                || game.bossWorldId()
                .filter(worldId::equals)
                .isPresent()
                || (game.category() == GameCategory.PUBLIC
                && bossSystemSettings != null
                && worldId.equals(
                bossSystemSettings.worldName()));
    }

    private void abandonPublicGame() {
        if (publicGame == null
                || publicGame.lifecycle()
                != GameLifecycleState.RUNNING
                || onlinePublicParticipantCount() > 0) {
            return;
        }
        String abandonedDisplayId = publicGame.displayId();
        publicGame.transitionTo(
                GameLifecycleState.ABANDONED, Instant.now());
        cancelPhaseProgression();
        cancelCountdown(false);
        cancelEndGameCountdown();
        cleanupGameClassRuntimes(
                publicGame, UnequipReason.ROUND_END);
        if (rankMatches != null) {
            rankMatches.abortMatch();
        }
        mapVotes.clear();
        arenaExpSnapshots.clear();
        stopBossSystem();
        restoreRoundBlocks();
        completePublicGameAndPrepareNext();
        if (runtimeInitialized) {
            resetNexuses();
        }
        anticheatMatchId = "waiting";
        sendPublicMessage(Component.text(
                abandonedDisplayId
                        + " was abandoned after remaining empty.",
                NamedTextColor.YELLOW));
        updateSidebar();
    }

    private void promotePublicVoting(
            PublicVotingService.Snapshot voting
    ) {
        teamQueues.moveScope(voting.id(), publicGame.id());
        mapVotes.clear();
        mapVotes.putAll(voting.votes());
        for (UUID participantId : voting.participants()) {
            Player player = Bukkit.getPlayer(participantId);
            if (player == null || !player.isOnline()) {
                continue;
            }
            playerRoutes.transition(
                    participantId,
                    PlayerRoute.targeted(
                            PlayerContext.PUBLIC_VOTING,
                            publicGame.id()));
            teleport(player, votingSpawn());
            giveLobbyItems(player);
            ClassId selectedClass = voting.classes().getOrDefault(
                    participantId, OfficialClassIds.CIVILIAN);
            if (!publicGame.kitRules().select(
                    participantId,
                    selectedClass,
                    getFrameworkClassAccess(participantId)
                            .canUse(classFramework.registry()
                                    .require(selectedClass).metadata()))) {
                selectedClass = OfficialClassIds.CIVILIAN;
                publicGame.kitRules().select(
                        participantId, selectedClass, true);
            }
            classFramework.players().select(
                    participantId, selectedClass);
            TeamId preferredTeam = voting.teams().get(participantId);
            if (preferredTeam != null) {
                assignPregameTeam(player, preferredTeam);
            }
        }
        processTeamQueues(publicGame.id());
        updateSidebar();
    }

    private void transitionPublicGame(GameLifecycleState lifecycle) {
        if (publicGame == null) {
            throw new IllegalStateException("The Public game instance is unavailable");
        }
        publicGame.transitionTo(lifecycle, Instant.now());
    }

    private RoundState roundState() {
        if (publicGame == null) {
            return RoundState.WAITING;
        }
        return switch (publicGame.lifecycle()) {
            case PREPARING, LOBBY -> RoundState.WAITING;
            case COUNTDOWN -> RoundState.COUNTDOWN;
            case RUNNING -> RoundState.RUNNING;
            case ENDING, ENDED, ABANDONED, FAILED -> RoundState.ENDING;
        };
    }

    private int currentNexusHealth(TeamId team) {
        if (publicGame == null || !publicGame.nexuses().snapshot().containsKey(team)) {
            return 0;
        }
        return publicGame.nexuses().require(team).currentHealth();
    }

    private boolean awardsRankXp(UUID playerId) {
        return gameInstances.rewardPolicyForPlayer(playerId)
                .map(GameRewardPolicy::awardsRankXp)
                .orElse(false);
    }

    private boolean awardsKitXp(UUID playerId) {
        return gameInstances.rewardPolicyForPlayer(playerId)
                .map(GameRewardPolicy::awardsKitXp)
                .orElse(false);
    }

    private BukkitTask trackGameTask(BukkitTask task) {
        publicGame.tasks().track(new BukkitGameTask(task));
        return task;
    }

    private GameTaskScope.CancellableTask scheduleGameAction(
            Duration delay,
            Runnable action
    ) {
        long ticks = Math.max(
                1L,
                (long) Math.ceil(
                        delay.toNanos() / 50_000_000.0D));
        return new BukkitGameTask(Bukkit.getScheduler().runTaskLater(
                this,
                Objects.requireNonNull(action, "action"),
                ticks));
    }

    private GameTaskScope.CancellableTask scheduleRepeatingGameAction(
            Duration interval,
            Runnable action
    ) {
        long ticks = Math.max(
                1L,
                (long) Math.ceil(
                        interval.toNanos() / 50_000_000.0D));
        return new BukkitGameTask(Bukkit.getScheduler().runTaskTimer(
                this,
                Objects.requireNonNull(action, "action"),
                ticks,
                ticks));
    }

    private record BukkitGameTask(BukkitTask task)
            implements GameTaskScope.CancellableTask {
        private BukkitGameTask {
            Objects.requireNonNull(task, "task");
        }

        @Override
        public void cancel() {
            task.cancel();
        }

        @Override
        public boolean isCancelled() {
            return task.isCancelled();
        }
    }

    private int countOnlinePlayersOnTeam(String teamName) {
        int count = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isOnTeam(player, teamName)) {
                count++;
            }
        }
        return count;
    }

    private NamedTextColor getPlayerTeamColor(Player player) {
        if (isOnTeam(player, RED_TEAM)) {
            return NamedTextColor.RED;
        }

        if (isOnTeam(player, BLUE_TEAM)) {
            return NamedTextColor.BLUE;
        }

        return NamedTextColor.WHITE;
    }

    private void endGame(NexusTeam winner) {
        if (roundState() == RoundState.ENDING) {
            return;
        }

        Instant endedAt = Instant.now();
        TeamId winningTeam =
                winner == NexusTeam.RED ? TeamId.RED : TeamId.BLUE;
        transitionPublicGame(GameLifecycleState.ENDING);
        cancelPhaseProgression();
        if (rankMatches != null
                && publicGame.rewardPolicy().awardsRankXp()) {
            rankMatches.completeMatch(
                    winningTeam,
                    endedAt,
                    playerId -> Optional.ofNullable(Bukkit.getPlayer(playerId))
                            .filter(player -> visibleMatchParticipant(
                                    publicGame, playerId))
                            .isPresent());
            for (UUID playerId :
                    publicGame.teams().assignments().keySet()) {
                rankMatches.snapshot(playerId)
                        .map(RankMatchSessionSnapshot::rankXpEarned)
                        .filter(amount -> amount > 0L)
                        .ifPresent(amount -> statistics.recordRankXp(
                                publicGame, playerId, amount));
            }
        }
        statistics.complete(publicGame, winningTeam, endedAt);
        String winnerName = winner == NexusTeam.RED ? "Red" : "Blue";
        NamedTextColor winnerColor = winner == NexusTeam.RED ? NamedTextColor.RED : NamedTextColor.BLUE;
        forEachGamePlayer(publicGame, player -> {
            player.sendMessage(Component.text(
                    winnerName + " Team wins!", winnerColor));
            player.showTitle(Title.title(
                    Component.text(
                            winnerName + " Team Wins",
                            winnerColor),
                    Component.text(
                            "Game closing in 30 seconds...",
                            NamedTextColor.GRAY)));
            if (publicGame.teams().teamOf(
                    player.getUniqueId())
                    .filter(winningTeam::equals).isPresent()) {
                giveExperience(player, gameplaySettings.winXp(), "Win");
            }
        });
        savePlayerData();

        startEndGameCountdown();
    }

    private void startEndGameCountdown() {
        cancelEndGameCountdown();
        endGameBossBar = Bukkit.createBossBar("Game Closing in 30 seconds", BarColor.RED, BarStyle.SOLID);
        endGameBossBar.setProgress(1.0D);
        reconcileGameBar(
                publicGame, END_BAR_ID, endGameBossBar);

        final int[] secondsLeft = { 30 };
        endGameCountdownTask = trackGameTask(Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (endGameBossBar == null) {
                return;
            }

            reconcileGameBar(
                    publicGame, END_BAR_ID, endGameBossBar);

            endGameBossBar.setTitle("Game Closing in " + secondsLeft[0] + " seconds");
            endGameBossBar.setProgress(Math.max(0.0D, Math.min(1.0D, secondsLeft[0] / 30.0D)));

            if (secondsLeft[0] <= 0) {
                finishEndGameCleanup();
                return;
            }

            secondsLeft[0]--;
        }, 0L, 20L));
    }

    private void finishEndGameCleanup() {
        cancelEndGameCountdown();
        cancelPhaseProgression();
        cleanupGameClassRuntimes(
                publicGame, UnequipReason.ROUND_END);
        Set<UUID> publicPlayers = new HashSet<>(
                publicGame.participants());
        publicPlayers.addAll(publicGame.spectators());
        for (UUID playerId : publicPlayers) {
            Player player = Bukkit.getPlayer(playerId);
            if (player == null || !player.isOnline()) {
                continue;
            }
            clearMatchPlayerState(player);
            removePlayerFromBars(player);
            removeFromTeams(player);
            spawnProtection.revoke(player.getUniqueId());
            playerRoutes.transition(
                    player.getUniqueId(), PlayerRoute.mainLobby());
            teleport(player, lobbySpawn());
            giveLobbyItems(player);
        }

        mapVotes.clear();
        arenaExpSnapshots.clear();
        stopBossSystem();
        restoreRoundBlocks();
        if (rankMatches != null
                && publicGame.rewardPolicy().awardsRankXp()) {
            rankMatches.clearCompletedMatch();
        }
        completePublicGameAndPrepareNext();
        resetNexuses();
        anticheatMatchId = "waiting";
        updateSidebar();
    }

    private void cancelEndGameCountdown() {
        if (endGameCountdownTask != null) {
            endGameCountdownTask.cancel();
            endGameCountdownTask = null;
        }

        if (endGameBossBar != null) {
            endGameBossBar.removeAll();
            endGameBossBar = null;
        }
        if (publicGame != null) {
            publicGame.barViewers().clear(END_BAR_ID);
        }
    }

    private void endRoundToLobby(boolean announce) {
        if (roundState() == RoundState.ENDING) {
            return;
        }

        transitionPublicGame(GameLifecycleState.ENDING);
        if (rankMatches != null) {
            rankMatches.abortMatch();
        }
        cancelPhaseProgression();
        cleanupGameClassRuntimes(
                publicGame, UnequipReason.ROUND_END);
        cancelCountdown(false);
        if (announce) {
            forEachGamePlayer(publicGame, player ->
                    player.sendMessage(Component.text(
                            "Game ended. Returning everyone to lobby.",
                            NamedTextColor.YELLOW)));
        }

        Set<UUID> endingPlayers = new HashSet<>(
                publicGame.participants());
        endingPlayers.addAll(publicGame.spectators());
        for (UUID playerId : endingPlayers) {
            Player player = Bukkit.getPlayer(playerId);
            if (player == null || !player.isOnline()) {
                continue;
            }
            clearMatchPlayerState(player);
            removePlayerFromBars(player);
            removeFromTeams(player);
            spawnProtection.revoke(player.getUniqueId());
            playerRoutes.transition(
                    player.getUniqueId(), PlayerRoute.mainLobby());
            teleport(player, lobbySpawn());
            giveLobbyItems(player);
        }

        mapVotes.clear();
        arenaExpSnapshots.clear();
        stopBossSystem();
        restoreRoundBlocks();
        completePublicGameAndPrepareNext();
        if (runtimeInitialized) {
            resetNexuses();
        }
        updateSidebar();
    }

    private void forEachGamePlayer(
            GameInstance game,
            java.util.function.Consumer<Player> action
    ) {
        if (game == null) {
            return;
        }
        Set<UUID> playerIds = new HashSet<>(
                game.participants());
        playerIds.addAll(game.spectators());
        playerIds.stream()
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .filter(Player::isOnline)
                .forEach(action);
    }

    private void checkStartCondition() {
        if (roundState() != RoundState.WAITING) {
            return;
        }

        if (teamsReady()) {
            startCountdown();
        }
    }

    private void startCountdown() {
        transitionPublicGame(GameLifecycleState.COUNTDOWN);
        countdownSeconds = 5;
        sendPublicMessage(Component.text(
                "Both teams ready. Starting in 5 seconds...",
                NamedTextColor.GREEN));
        showTitleToPublic(Component.text("Both Teams Ready", NamedTextColor.GREEN),
                Component.text("Starting soon...", NamedTextColor.YELLOW));
        updateSidebar();
        countdownTask = trackGameTask(Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (!checkCountdownTeams()) {
                return;
            }

            if (countdownSeconds > 0) {
                sendPublicMessage(Component.text(
                        "Starting in " + countdownSeconds + "...",
                        NamedTextColor.YELLOW));
                updateSidebar();
                countdownSeconds--;
                return;
            }

            startGame();
        }, 0L, 20L));
    }

    private boolean checkCountdownTeams() {
        if (roundState() != RoundState.COUNTDOWN) {
            return true;
        }

        if (teamsReady()) {
            return true;
        }

        cancelCountdown(false);
        transitionPublicGame(GameLifecycleState.LOBBY);
        sendPublicMessage(Component.text(
                "Start cancelled. Waiting for both teams.",
                NamedTextColor.YELLOW));
        return false;
    }

    private boolean teamsReady() {
        return publicGame != null
                && PublicGameReadiness.teamsReady(
                publicGame,
                gameplaySettings.minimumPlayersPerTeam(),
                playerId -> {
                    Player player = Bukkit.getPlayer(playerId);
                    return player != null && player.isOnline();
                });
    }

    private void startGame() {
        cancelCountdown(false);
        transitionPublicGame(GameLifecycleState.RUNNING);
        anticheatMatchId = publicGame.displayId();
        if (rankMatches != null
                && publicGame.rewardPolicy().awardsRankXp()) {
            Map<UUID, TeamId> participants = new HashMap<>();
            publicGame.participants().forEach(playerId -> {
                Player player = Bukkit.getPlayer(playerId);
                if (player != null && player.isOnline()) {
                    publicGame.teams().teamOf(playerId).ifPresent(
                            team -> participants.put(playerId, team));
                }
            });
            rankMatches.startMatch(
                    anticheatMatchId, participants, rankSettings, Instant.now());
        }
        classFramework.phases().startRound();
        startPhaseProgression();
        String selectedMap = getWinningMapVote();
        arenaExpSnapshots.clear();
        roundBlockChanges.clear();
        respawningOres.clear();
        stopBossSystem();
        if (bossLifecycle != null) {
            bossLifecycle.startMatch(anticheatMatchId);
            bossLifecycle.onPhase(GamePhase.PHASE_1.number());
        }
        resetNexuses();
        World arena = Bukkit.getWorld(mapSettings.activeMap().worldName());
        if (arena != null) {
            for (Chunk chunk : arena.getLoadedChunks()) {
                suppressDiamonds(chunk);
            }
        }

        publicJoins.markCurrentParticipants(publicGame);
        for (UUID playerId : publicGame.participants()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player == null || !player.isOnline()) {
                continue;
            }
            TeamId team = publicGame.teams().teamOf(playerId)
                    .orElse(null);
            if (team == null) {
                continue;
            }
            teleport(player, teamSpawn(team));
            playerRoutes.transition(
                    playerId,
                    PlayerRoute.targeted(
                            PlayerContext.ACTIVE_GAME,
                            publicGame.id()));
            applyKit(player);
            spawnProtection.grant(
                    playerId,
                    publicRoutingSettings.spawnProtection());
        }
        processTeamQueues(publicGame.id());
        reconcileGameBars(publicGame);

        sendPublicMessage(Component.text(
                "Game started on " + selectedMap + "!",
                NamedTextColor.GREEN));
        showTitleToPublic(Component.text("Game Started", NamedTextColor.GREEN),
                Component.text(selectedMap + " - Destroy the enemy Nexus!", NamedTextColor.YELLOW));
    }

    private void startPhaseProgression() {
        cancelPhaseProgression();
        phaseSecondsRemaining = gameplaySettings.phaseDurationSeconds(GamePhase.PHASE_1);
        phaseBossBar = Bukkit.createBossBar(
                "Phase 1", BarColor.YELLOW, BarStyle.SOLID);
        reconcileGameBar(
                publicGame, PHASE_BAR_ID, phaseBossBar);
        updatePhaseBossBar();
        phaseTask = trackGameTask(Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (roundState() != RoundState.RUNNING) {
                return;
            }
            phaseSecondsRemaining--;
            updatePhaseBossBar();
            if (phaseSecondsRemaining > 0) {
                return;
            }

            GamePhase phase = classFramework.phases().advance()
                    .orElse(GamePhase.PHASE_5);
            sendPublicMessage(Component.text(
                    "Phase " + phase.number() + " has begun!",
                    NamedTextColor.GOLD));
            showTitleToPublic(
                    Component.text("Phase " + phase.number(), NamedTextColor.GOLD),
                    Component.text(phaseAnnouncement(phase), NamedTextColor.YELLOW));
            if (bossLifecycle != null) {
                bossLifecycle.onPhase(phase.number());
            } else if (phase == GamePhase.PHASE_4) {
                startBossSystem();
            }
            if (phase == GamePhase.PHASE_3) {
                restorePhaseLockedDiamonds();
                if (publicVoting.openAtPhaseThree(
                        publicGame, phase)) {
                    sendPublicMessage(Component.text(
                            "Voting for the next Public game is now open. Use /games to join.",
                            NamedTextColor.GREEN));
                }
            }
            if (phase == GamePhase.PHASE_5) {
                if (phaseTask != null) {
                    phaseTask.cancel();
                    phaseTask = null;
                }
                phaseSecondsRemaining = 0;
                updatePhaseBossBar();
            } else {
                phaseSecondsRemaining = gameplaySettings.phaseDurationSeconds(phase);
            }
            updatePublicGameSidebar();
        }, 20L, 20L));
    }

    private String phaseAnnouncement(GamePhase phase) {
        return switch (phase) {
            case PHASE_1 -> "Nexuses are protected.";
            case PHASE_2 -> "Nexuses can now be damaged.";
            case PHASE_3 -> "Diamonds and witches are active.";
            case PHASE_4 -> "The Boss Portal is active.";
            case PHASE_5 -> "Nexus damage is doubled.";
        };
    }

    private void cancelPhaseProgression() {
        if (phaseTask != null) {
            phaseTask.cancel();
            phaseTask = null;
        }
        phaseSecondsRemaining = 0;
        if (phaseBossBar != null) {
            phaseBossBar.removeAll();
            phaseBossBar = null;
        }
        if (publicGame != null) {
            publicGame.barViewers().clear(PHASE_BAR_ID);
        }
    }

    private void updatePhaseBossBar() {
        if (phaseBossBar == null || classFramework == null) {
            return;
        }
        GamePhase phase = classFramework.phases().current().orElse(GamePhase.PHASE_1);
        if (phase == GamePhase.PHASE_5) {
            phaseBossBar.setTitle("Phase 5 • Final Phase");
            phaseBossBar.setProgress(1.0D);
            phaseBossBar.setColor(BarColor.RED);
            reconcileGameBar(
                    publicGame, PHASE_BAR_ID, phaseBossBar);
            return;
        }
        int seconds = Math.max(0, phaseSecondsRemaining);
        phaseBossBar.setTitle(String.format(
                Locale.ROOT, "Phase %d • %d:%02d", phase.number(), seconds / 60, seconds % 60));
        phaseBossBar.setProgress(Math.max(0.0D, Math.min(
                1.0D, seconds / (double) gameplaySettings.phaseDurationSeconds(phase))));
        phaseBossBar.setColor(phase.number() >= 3 ? BarColor.PURPLE : BarColor.YELLOW);
        reconcileGameBar(
                publicGame, PHASE_BAR_ID, phaseBossBar);
    }

    private List<Player> eligibleBarPlayers(GameInstance game) {
        return eligibleBarPlayers(game, false);
    }

    private List<Player> eligibleBarPlayers(
            GameInstance game,
            boolean allowEnding
    ) {
        if (game == null) {
            return List.of();
        }
        Set<UUID> members = new HashSet<>(game.participants());
        members.addAll(game.spectators());
        return members.stream()
                .filter(playerId ->
                        eligibleBarViewer(game, playerId, allowEnding))
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .toList();
    }

    private void reconcileGameBar(
            GameInstance game,
            String barId,
            BossBar bar
    ) {
        if (game == null || bar == null) {
            return;
        }
        List<Player> eligible = eligibleBarPlayers(
                game, END_BAR_ID.equals(barId));
        Set<UUID> eligibleIds = eligible.stream()
                .map(Player::getUniqueId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        List.copyOf(bar.getPlayers()).stream()
                .filter(player -> !eligibleIds.contains(
                        player.getUniqueId()))
                .forEach(bar::removePlayer);
        eligible.forEach(bar::addPlayer);
        game.barViewers().replace(barId, eligibleIds);
    }

    private void reconcileGameBars(GameInstance game) {
        if (game == null) {
            return;
        }
        if (game.category() == GameCategory.PUBLIC) {
            reconcileGameBar(
                    game, PHASE_BAR_ID, phaseBossBar);
            reconcileGameBar(
                    game, END_BAR_ID, endGameBossBar);
            reconcileGameBar(
                    game, BOSS_BAR_ID, nexusBossBar);
            if (bossLifecycle != null) {
                bossLifecycle.reconcileBossBarViewers();
            }
            return;
        }
        reconcileGameBar(
                game,
                PHASE_BAR_ID,
                hostedPhaseBossBars.get(game.id()));
    }

    private List<Player> eligiblePublicBossBarPlayers() {
        List<Player> eligible = eligibleBarPlayers(publicGame);
        if (publicGame != null) {
            publicGame.barViewers().replace(
                    BOSS_BAR_ID,
                    eligible.stream()
                            .map(Player::getUniqueId)
                            .collect(java.util.stream.Collectors
                                    .toUnmodifiableSet()));
        }
        return eligible;
    }

    private void removePlayerFromBars(Player player) {
        UUID playerId = player.getUniqueId();
        if (phaseBossBar != null) {
            phaseBossBar.removePlayer(player);
        }
        if (endGameBossBar != null) {
            endGameBossBar.removePlayer(player);
        }
        if (nexusBossBar != null) {
            nexusBossBar.removePlayer(player);
        }
        hostedPhaseBossBars.values().forEach(
                bar -> bar.removePlayer(player));
        gameInstances.games().forEach(game ->
                game.barViewers().remove(playerId));
        if (bossLifecycle != null) {
            bossLifecycle.removeViewer(player);
        }
    }

    private void suppressDiamonds(Chunk chunk) {
        if (!chunk.getWorld().getName().equals(mapSettings.activeMap().worldName())) {
            return;
        }
        int minimumY = chunk.getWorld().getMinHeight();
        int maximumY = chunk.getWorld().getMaxHeight();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = minimumY; y < maximumY; y++) {
                    Block block = chunk.getBlock(x, y, z);
                    Material material = block.getType();
                    if (material != Material.DIAMOND_ORE
                            && material != Material.DEEPSLATE_DIAMOND_ORE) {
                        continue;
                    }
                    Location key = block.getLocation().toBlockLocation();
                    phaseLockedDiamonds.putIfAbsent(key, block.getBlockData().clone());
                    block.setType(Material.COBBLESTONE, false);
                }
            }
        }
    }

    private void suppressHostedDiamonds(
            GameInstance game,
            Chunk chunk
    ) {
        if (!chunk.getWorld().getName().equals(game.worldId())) {
            return;
        }
        Map<Location, BlockData> locked =
                hostedPhaseLockedDiamonds.computeIfAbsent(
                        game.id(), ignored -> new HashMap<>());
        int minimumY = chunk.getWorld().getMinHeight();
        int maximumY = chunk.getWorld().getMaxHeight();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = minimumY; y < maximumY; y++) {
                    Block block = chunk.getBlock(x, y, z);
                    Material material = block.getType();
                    if (material != Material.DIAMOND_ORE
                            && material
                            != Material.DEEPSLATE_DIAMOND_ORE) {
                        continue;
                    }
                    Location key = block.getLocation()
                            .toBlockLocation();
                    locked.putIfAbsent(
                            key, block.getBlockData().clone());
                    block.setType(Material.COBBLESTONE, false);
                }
            }
        }
    }

    private void restoreHostedDiamonds(GameInstance game) {
        Map<Location, BlockData> locked =
                hostedPhaseLockedDiamonds.remove(game.id());
        if (locked == null) {
            return;
        }
        locked.forEach((location, data) -> {
            World world = location.getWorld();
            if (world != null
                    && world.getBlockAt(location).getType()
                    == Material.COBBLESTONE) {
                world.getBlockAt(location)
                        .setBlockData(data, false);
            }
        });
    }

    private void restorePhaseLockedDiamonds() {
        for (Map.Entry<Location, BlockData> entry : new ArrayList<>(phaseLockedDiamonds.entrySet())) {
            World world = entry.getKey().getWorld();
            if (world != null && world.getBlockAt(entry.getKey()).getType() == Material.COBBLESTONE) {
                world.getBlockAt(entry.getKey()).setBlockData(entry.getValue(), false);
            }
        }
        phaseLockedDiamonds.clear();
    }

    private void startBossSystem() {
        if (bossLifecycle != null) {
            bossLifecycle.onPhase(GamePhase.PHASE_4.number());
            return;
        }
        stopBossSystem();
        bossSpawnSeconds = gameplaySettings.bossSpawnIntervalSeconds();
        bossTimerTask = trackGameTask(Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (roundState() != RoundState.RUNNING) {
                return;
            }

            Entity activeBoss = findActiveNexusBoss();
            if (activeBoss != null) {
                activeBossId = activeBoss.getUniqueId();
                bossPortalActive = true;
                showNexusBossBar(activeBoss);
            } else {
                activeBossId = null;
                hideNexusBossBar();
                deactivateBossPortal();
            }

            if (bossSpawnSeconds <= 0) {
                spawnNexusBoss();
                bossSpawnSeconds = gameplaySettings.bossSpawnIntervalSeconds();
            } else {
                bossSpawnSeconds--;
            }
            updatePublicGameSidebar();
        }, 0L, 20L));
    }

    private void stopBossSystem() {
        if (bossItemRuntime != null) {
            bossItemRuntime.clearMatch();
        }
        if (bossLifecycle != null) {
            bossLifecycle.endMatch();
            activeBossId = null;
            bossPortalActive = false;
            bossSpawnSeconds = gameplaySettings == null
                    ? 0 : gameplaySettings.bossSpawnIntervalSeconds();
            hideNexusBossBar();
            return;
        }
        if (bossTimerTask != null) {
            bossTimerTask.cancel();
            bossTimerTask = null;
        }

        World world = Bukkit.getWorld(mapSettings.activeMap().worldName());
        if (world != null) {
            for (Entity entity : world.getEntities()) {
                if (isNexusBoss(entity)) {
                    entity.remove();
                }
            }
        }
        activeBossId = null;

        hideNexusBossBar();
        deactivateBossPortal();
        bossSpawnSeconds = gameplaySettings.bossSpawnIntervalSeconds();
    }

    private void spawnNexusBoss() {
        World world = Bukkit.getWorld(mapSettings.activeMap().worldName());
        if (world == null) {
            return;
        }

        removeUntaggedBossArenaMobs(world);
        Zombie zombie = (Zombie) world.spawnEntity(bossArenaSpawn(), EntityType.ZOMBIE);
        zombie.customName(Component.text("Fairy Warlord", NamedTextColor.LIGHT_PURPLE).decorate(TextDecoration.BOLD));
        zombie.setCustomNameVisible(true);
        zombie.setShouldBurnInDay(false);
        zombie.setRemoveWhenFarAway(false);
        zombie.setCanPickupItems(false);
        zombie.setAdult();
        AttributeInstance maxHealth = zombie.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(gameplaySettings.bossMaximumHealth());
        }
        zombie.setHealth(
                maxHealth == null ? zombie.getHealth()
                        : Math.min(gameplaySettings.bossMaximumHealth(), maxHealth.getValue()));
        equipNexusBoss(zombie);
        zombie.getPersistentDataContainer().set(bossEntityKey, PersistentDataType.BYTE, (byte) 1);
        activeBossId = zombie.getUniqueId();
        activateBossPortal();
        showNexusBossBar(zombie);
        sendPublicMessage(Component.text(
                "The Fairy Warlord has spawned!",
                NamedTextColor.LIGHT_PURPLE));
    }

    private Entity findActiveNexusBoss() {
        if (activeBossId != null) {
            Entity entity = Bukkit.getEntity(activeBossId);
            if (entity != null && !entity.isDead() && isNexusBoss(entity)) {
                return entity;
            }
        }

        World world = Bukkit.getWorld(mapSettings.activeMap().worldName());
        if (world == null) {
            return null;
        }

        for (Entity entity : world.getEntities()) {
            if (!entity.isDead() && isNexusBoss(entity)) {
                return entity;
            }
        }
        return null;
    }

    private void removeUntaggedBossArenaMobs(World world) {
        Location spawn = bossArenaSpawn();
        for (Entity entity : world.getNearbyEntities(spawn, 48.0D, 32.0D, 48.0D)) {
            if ((entity.getType() == EntityType.WITHER || entity.getType() == EntityType.VILLAGER)
                    && !isNexusBoss(entity)) {
                entity.remove();
            }
        }
    }

    private boolean isNexusBoss(Entity entity) {
        return entity != null
                && entity.getPersistentDataContainer().has(bossEntityKey, PersistentDataType.BYTE);
    }

    private void equipNexusBoss(Zombie zombie) {
        if (zombie.getEquipment() == null) {
            return;
        }

        zombie.getEquipment().setItemInMainHand(createBossLootItem(BossLootItem.FAIRY_SWORD));
        zombie.getEquipment().setHelmet(createBossLootItem(BossLootItem.FAIRY_HELMET));
        zombie.getEquipment().setChestplate(createBossLootItem(BossLootItem.FAIRY_CHESTPLATE));
        zombie.getEquipment().setLeggings(createBossLootItem(BossLootItem.FAIRY_LEGGINGS));
        zombie.getEquipment().setBoots(createBossLootItem(BossLootItem.FAIRY_BOOTS));
        zombie.getEquipment().setItemInMainHandDropChance(0.0F);
        zombie.getEquipment().setHelmetDropChance(0.0F);
        zombie.getEquipment().setChestplateDropChance(0.0F);
        zombie.getEquipment().setLeggingsDropChance(0.0F);
        zombie.getEquipment().setBootsDropChance(0.0F);
    }

    private void showNexusBossBar(Entity boss) {
        if (nexusBossBar == null) {
            nexusBossBar = Bukkit.createBossBar("Fairy Warlord", BarColor.PURPLE, BarStyle.SEGMENTED_20);
        }

        reconcileGameBar(
                publicGame, BOSS_BAR_ID, nexusBossBar);
        updateNexusBossBar(boss);
    }

    private void updateNexusBossBar(Entity boss) {
        if (nexusBossBar == null || boss == null || boss.isDead() || !isNexusBoss(boss)) {
            hideNexusBossBar();
            return;
        }

        if (!(boss instanceof Mob mob)) {
            return;
        }

        AttributeInstance maxHealth = mob.getAttribute(Attribute.MAX_HEALTH);
        double max = maxHealth == null ? gameplaySettings.bossMaximumHealth() : maxHealth.getValue();
        double health = Math.max(0.0D, Math.min(mob.getHealth(), max));
        nexusBossBar.setTitle("Fairy Warlord " + (int) Math.ceil(health) + "/" + (int) Math.ceil(max));
        nexusBossBar.setProgress(max <= 0.0D ? 0.0D : Math.max(0.0D, Math.min(1.0D, health / max)));

        reconcileGameBar(
                publicGame, BOSS_BAR_ID, nexusBossBar);
    }

    private void hideNexusBossBar() {
        if (nexusBossBar != null) {
            nexusBossBar.removeAll();
            nexusBossBar = null;
        }
        if (publicGame != null) {
            publicGame.barViewers().clear(BOSS_BAR_ID);
        }
    }

    private void activateBossPortal() {
        World world = Bukkit.getWorld(mapSettings.activeMap().worldName());
        if (world == null) {
            return;
        }

        var portal = mapSettings.bossPortal();
        for (int x = portal.region().minimumX(); x <= portal.region().maximumX(); x++) {
            for (int y = portal.region().minimumY(); y <= portal.region().maximumY(); y++) {
                for (int z = portal.region().minimumZ(); z <= portal.region().maximumZ(); z++) {
                    Location location = new Location(world, x, y, z).toBlockLocation();
                    trackRoundBlockChange(location, location.getBlock().getBlockData());
                    location.getBlock().setType(bossPortalActiveBlock(), false);
                }
            }
        }
        bossPortalActive = true;
    }

    private void deactivateBossPortal() {
        World world = Bukkit.getWorld(mapSettings.activeMap().worldName());
        if (world == null) {
            bossPortalActive = false;
            return;
        }

        var portal = mapSettings.bossPortal();
        for (int x = portal.region().minimumX(); x <= portal.region().maximumX(); x++) {
            for (int y = portal.region().minimumY(); y <= portal.region().maximumY(); y++) {
                for (int z = portal.region().minimumZ(); z <= portal.region().maximumZ(); z++) {
                    world.getBlockAt(x, y, z).setType(Material.AIR, false);
                }
            }
        }
        bossPortalActive = false;
    }

    private void trackRoundBlockChange(Location location, BlockData originalData) {
        Location key = location.toBlockLocation();
        roundBlockChanges.putIfAbsent(key, originalData.clone());
    }

    private Optional<GameInstance> runningGameFor(Player player) {
        return gameInstances.findByPlayer(player.getUniqueId())
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING)
                .filter(game -> game.worldId().equals(
                        player.getWorld().getName()));
    }

    private void trackPublicBlockChange(
            GameInstance game,
            Location location,
            BlockData originalData
    ) {
        if (game.category() == GameCategory.PUBLIC) {
            trackRoundBlockChange(location, originalData);
        }
    }

    private void scheduleGameLater(
            GameInstance game,
            Duration delay,
            Runnable action
    ) {
        GameTaskScope.CancellableTask[] tracked =
                new GameTaskScope.CancellableTask[1];
        GameTaskScope.CancellableTask task = scheduleGameAction(
                delay,
                () -> {
                    try {
                        action.run();
                    } finally {
                        if (tracked[0] != null) {
                            game.tasks().release(tracked[0]);
                        }
                    }
                });
        tracked[0] = game.tasks().track(task);
    }

    private void restoreRoundBlocks() {
        restorePhaseLockedDiamonds();
        respawningOres.clear();
        for (Map.Entry<Location, BlockData> entry : roundBlockChanges.entrySet()) {
            Location location = entry.getKey();
            World world = location.getWorld();
            if (world != null) {
                world.getBlockAt(location).setBlockData(entry.getValue(), false);
            }
        }
        roundBlockChanges.clear();
    }

    private boolean isBossPortalBlock(Location location) {
        if (!bossPortalActive || !isArenaWorld(location)) {
            return false;
        }

        return mapSettings.bossPortal().region().contains(
                location.getBlockX(),
                location.getBlockY(),
                location.getBlockZ())
                && location.getBlock().getType() == bossPortalActiveBlock();
    }

    private Location bossArenaSpawn() {
        return mapLocation(mapSettings.bossArenaSpawn());
    }

    private Material bossPortalActiveBlock() {
        Material material = Material.matchMaterial(mapSettings.bossPortal().activeBlock());
        if (material == null || !material.isBlock()) {
            throw new IllegalStateException("Configured boss portal material is not a block: "
                    + mapSettings.bossPortal().activeBlock());
        }
        return material;
    }

    private ItemStack randomBossLoot() {
        BossLootItem[] items = BossLootItem.values();
        return createBossLootItem(items[ThreadLocalRandom.current().nextInt(items.length)]);
    }

    private ItemStack createBossLootItem(BossLootItem loot) {
        ItemStack item = new ItemStack(loot.material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(loot.displayName, loot.color).decoration(TextDecoration.ITALIC, false));
        meta.lore(getBossLootLore(loot, false));
        applyBossLootEnchantments(meta, loot);
        meta.setItemModel(new NamespacedKey("minecraft", loot.modelId));
        var customModelData = meta.getCustomModelDataComponent();
        customModelData.setFloats(List.of((float) loot.customModelData));
        meta.setCustomModelDataComponent(customModelData);
        if (loot.isArmor()) {
            var equippable = meta.getEquippable();
            equippable.setModel(new NamespacedKey("minecraft", "fairyset"));
            equippable.setSlot(loot.equipmentSlot());
            meta.setEquippable(equippable);
        }
        meta.getPersistentDataContainer().set(bossLootKey, PersistentDataType.STRING, loot.modelId);
        item.setItemMeta(meta);
        return item;
    }

    private void applyBossLootEnchantments(ItemMeta meta, BossLootItem loot) {
        switch (loot) {
            case FAIRY_HELMET, FAIRY_CHESTPLATE, FAIRY_LEGGINGS, FAIRY_BOOTS -> {
                meta.addEnchant(Enchantment.PROTECTION, 4, true);
                meta.addEnchant(Enchantment.UNBREAKING, 3, true);
            }
            case FAIRY_SWORD -> {
                meta.addEnchant(Enchantment.SHARPNESS, 4, true);
                meta.addEnchant(Enchantment.UNBREAKING, 3, true);
            }
            case FAIRY_AXE -> {
                meta.addEnchant(Enchantment.SHARPNESS, 4, true);
                meta.addEnchant(Enchantment.UNBREAKING, 3, true);
                meta.addEnchant(Enchantment.EFFICIENCY, 3, true);
            }
            case FAIRY_BOW -> {
                meta.addEnchant(Enchantment.POWER, 4, true);
                meta.addEnchant(Enchantment.UNBREAKING, 3, true);
                meta.addEnchant(Enchantment.INFINITY, 1, true);
            }
            case FAIRY_PICKAXE -> {
                meta.addEnchant(Enchantment.EFFICIENCY, 3, true);
                meta.addEnchant(Enchantment.UNBREAKING, 3, true);
            }
        }
    }

    private ItemStack createBossLootPreviewItem(BossLootItem loot) {
        ItemStack item = createBossLootItem(loot);
        ItemMeta meta = item.getItemMeta();
        meta.lore(getBossLootLore(loot, true));
        item.setItemMeta(meta);
        return item;
    }

    private List<Component> getBossLootLore(BossLootItem loot, boolean preview) {
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("Fairy Warlord Loot", NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC,
                false));
        lore.add(Component.text(loot.enchantName(), NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
        for (String line : loot.powerLore()) {
            lore.add(Component.text(line, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        }
        if (preview) {
            lore.add(Component.empty());
            lore.add(Component.text("Preview only", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text("Dropped by the Fairy Warlord", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false));
        }
        return lore;
    }

    private Component getItemDisplayName(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return item.getItemMeta().displayName();
        }
        return Component.text(item.getType().name().toLowerCase(Locale.ROOT).replace('_', ' '), NamedTextColor.WHITE);
    }

    private void cancelCountdown(boolean setWaiting) {
        if (countdownTask != null) {
            countdownTask.cancel();
            countdownTask = null;
        }

        if (setWaiting) {
            transitionPublicGame(GameLifecycleState.LOBBY);
        }
    }

    private void updateSidebar() {
        if (scoreboardService != null) {
            scoreboardService.reconcile(Bukkit.getOnlinePlayers());
        }
    }

    private void hostedUiChanged(GameInstance game) {
        updateGameSidebar(game);
        updateMainLobbySidebar();
        if (hostedGuiUpdates == null || game == null) {
            return;
        }
        hostedGuiUpdates.publish(HostedGameStateChange.game(
                game.id(),
                HostedGameStateChangeType.FULL_REFRESH,
                game.uiRevision()));
    }

    private void updateGameSidebar(GameInstance game) {
        if (scoreboardService != null && game != null) {
            scoreboardService.refreshGame(game.id());
        }
    }

    private void updatePublicGameSidebar() {
        updateGameSidebar(publicGame);
        updateMainLobbySidebar();
    }

    private void updateMainLobbySidebar() {
        if (scoreboardService != null) {
            scoreboardService.refreshContext(ScoreboardContext.MAIN_LOBBY);
        }
    }

    private void playerRouteChanged(UUID playerId) {
        if (playerListVisibility != null
                && Bukkit.isPrimaryThread()
                && isEnabled()) {
            playerListVisibility.requestRefresh();
        }
    }

    private PlayerListScope playerListScope(Player player) {
        Optional<PlayerRoute> route = playerRoutes.route(
                player.getUniqueId());
        if (route.filter(candidate -> candidate.context()
                == PlayerContext.MAIN_LOBBY).isPresent()) {
            return PlayerListScope.mainLobby();
        }
        if (route.isPresent()) {
            PlayerRoute current = route.orElseThrow();
            Optional<GameInstance> targeted = current.targetId()
                    .flatMap(gameInstances::find);
            if (targeted.isPresent()) {
                GameInstance game = targeted.orElseThrow();
                return game.category() == GameCategory.PUBLIC
                        ? PlayerListScope.publicGame()
                        : PlayerListScope.hostedGame(game.id());
            }
            if (current.context() == PlayerContext.PUBLIC_VOTING) {
                return PlayerListScope.publicGame();
            }
        }
        Optional<GameInstance> assigned = gameInstances.findByPlayer(
                player.getUniqueId());
        if (assigned.isPresent()) {
            GameInstance game = assigned.orElseThrow();
            return game.category() == GameCategory.PUBLIC
                    ? PlayerListScope.publicGame()
                    : PlayerListScope.hostedGame(game.id());
        }
        if (isInLobbyWorld(player)) {
            return PlayerListScope.mainLobby();
        }
        if (shouldShowVotingSidebar(player)
                || mapSettings.activeMap().worldName().equals(
                player.getWorld().getName())) {
            return PlayerListScope.publicGame();
        }
        return PlayerListScope.otherWorld(player.getWorld().getUID());
    }

    private SidebarView sidebarView(Player player) {
        Optional<GameInstance> hostedLobby = hostedLobbyFor(player);
        if (hostedLobby.isPresent()) {
            return gameSidebarView(
                    player,
                    hostedLobby.orElseThrow(),
                    ScoreboardContext.TEAM_SELECTION,
                    false);
        }
        Optional<GameInstance> hostedRunning = hostedRunningFor(player);
        if (hostedRunning.isPresent()) {
            GameInstance game = hostedRunning.orElseThrow();
            return gameSidebarView(
                    player,
                    game,
                    game.spectators().contains(player.getUniqueId())
                            ? ScoreboardContext.SPECTATING_GAME
                            : ScoreboardContext.ACTIVE_GAME,
                    false);
        }
        if (isInLobbyWorld(player)) {
            return mainLobbySidebarView(player);
        }
        if (shouldShowVotingSidebar(player)) {
            return gameSidebarView(
                    player,
                    publicGame,
                    ScoreboardContext.VOTING_LOBBY,
                    true);
        }
        if (shouldShowNexusSidebar(player) && publicGame != null) {
            return gameSidebarView(
                    player,
                    publicGame,
                    publicGame.spectators().contains(player.getUniqueId())
                            ? ScoreboardContext.SPECTATING_GAME
                            : ScoreboardContext.ACTIVE_GAME,
                    false);
        }
        return mainLobbySidebarView(player);
    }

    private SidebarView mainLobbySidebarView(Player viewer) {
        List<GameBrowserEntry> entries = gameBrowserDirectory == null
                ? List.of()
                : gameBrowserDirectory.entriesFor(
                viewer.getUniqueId(),
                viewer.hasPermission(
                        "annihilation.hosted.whitelist.bypass"));
        List<SidebarView.GameSummary> games = entries.stream()
                .filter(entry -> entry.type()
                        != GameBrowserEntry.Type.REJOIN)
                .filter(entry -> entry.type()
                        != GameBrowserEntry.Type.VOTING)
                .map(entry -> new SidebarView.GameSummary(
                        entry.mapDisplayName(),
                        entry.status(),
                        entry.gameId()))
                .distinct()
                .toList();
        boolean voting = entries.stream().anyMatch(entry ->
                entry.type() == GameBrowserEntry.Type.VOTING);
        return new SidebarView(
                ScoreboardContext.MAIN_LOBBY,
                null,
                false,
                "",
                0,
                voting,
                games,
                gameBrowserDirectory == null
                        ? 0
                        : gameBrowserDirectory.joinableHostedGameCount(),
                List.of(),
                BossScoreboardView.hidden());
    }

    private SidebarView gameSidebarView(
            Player viewer,
            GameInstance game,
            ScoreboardContext context,
            boolean voting
    ) {
        if (game == null) {
            return new SidebarView(
                    context,
                    null,
                    false,
                    "",
                    0,
                    voting,
                    List.of(),
                    0,
                    List.of(),
                    BossScoreboardView.hidden());
        }
        int phase = context == ScoreboardContext.ACTIVE_GAME
                || context == ScoreboardContext.SPECTATING_GAME
                ? game.phases().current().map(GamePhase::number).orElse(1)
                : 0;
        List<SidebarView.NexusSummary> nexuses =
                game.nexuses().snapshot().entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .map(entry -> new SidebarView.NexusSummary(
                                entry.getKey(),
                                entry.getValue().startingHealth(),
                                entry.getValue().currentHealth()))
                        .toList();
        return new SidebarView(
                context,
                game.id(),
                game.category() == GameCategory.HOSTED,
                mapTemplates.require(game.mapTemplateId()).displayName(),
                phase,
                voting,
                List.of(),
                0,
                nexuses,
                bossScoreboardView(viewer, game, phase));
    }

    private BossScoreboardView bossScoreboardView(
            Player viewer,
            GameInstance game,
            int phase
    ) {
        if (phase < scoreboardSettings.showBossFromPhase()) {
            return BossScoreboardView.hidden();
        }
        boolean administrator = viewer.isOp()
                || viewer.hasPermission("annihilation.admin");
        if (game.category() == GameCategory.HOSTED) {
            // Hosted boss worlds are isolated, but encounter runtime ownership
            // is not connected yet. Never leak the Public encounter here.
            return BossScoreboardView.unavailable(administrator);
        }
        if (bossLifecycle == null) {
            return BossScoreboardView.unavailable(administrator);
        }
        BossLifecycleService.Status status = bossLifecycle.status();
        return switch (status.state()) {
            case ACTIVE -> {
                Entity entity = status.bossId() == null
                        ? null : Bukkit.getEntity(status.bossId());
                if (entity != null && entity.isValid()
                        && !entity.isDead() && status.type() != null) {
                    yield BossScoreboardView.active(
                            status.type().displayName());
                }
                yield BossScoreboardView.preparing();
            }
            case COOLDOWN -> BossScoreboardView.cooldown(
                    status.cooldownEndsAtEpochMillis());
            case SPAWNING -> BossScoreboardView.spawning();
            case CONFIGURATION_BLOCKED, DISABLED ->
                    BossScoreboardView.unavailable(administrator);
            case WAITING_FOR_PHASE_4, DEATH_RESOLUTION, MATCH_ENDED ->
                    BossScoreboardView.preparing();
        };
    }

    private void copyPluginTeams(
            Player viewer,
            Scoreboard scoreboard
    ) {
        scoreboard.getTeams().stream()
                .filter(team -> team.getName().startsWith("anni_t_")
                        || team.getName().equals(RED_TEAM)
                        || team.getName().equals(BLUE_TEAM)
                        || team.getName().equals(
                        scoreboardTeamName(TeamId.GREEN))
                        || team.getName().equals(
                        scoreboardTeamName(TeamId.YELLOW)))
                .forEach(team -> List.copyOf(team.getEntries())
                        .forEach(team::removeEntry));
        Optional<PlayerRoute> route = playerRoutes.route(
                viewer.getUniqueId());
        if (route.isEmpty()
                || route.orElseThrow().context()
                == PlayerContext.MAIN_LOBBY) {
            return;
        }
        GameInstance game = route.orElseThrow().targetId()
                .flatMap(gameInstances::find)
                .orElse(null);
        if (game == null) {
            return;
        }
        Map<TeamId, Team> teams = new EnumMap<>(TeamId.class);
        for (TeamId teamId :
                game.teams().configuredTeams()) {
            String id = instanceScoreboardTeamName(
                    game.id(), teamId);
            Team team = scoreboard.getTeam(id);
            if (team == null) {
                team = scoreboard.registerNewTeam(id);
            }
            team.displayName(Component.text(
                    displayTeamName(teamId),
                    teamColor(teamId)));
            team.color(teamColor(teamId));
            team.setAllowFriendlyFire(false);
            teams.put(teamId, team);
        }
        game.teams().assignments().forEach((playerId, teamId) -> {
            Player member = Bukkit.getPlayer(playerId);
            Team team = teams.get(teamId);
            if (member != null && member.isOnline()
                    && team != null) {
                team.addEntry(member.getName());
            }
        });
    }

    static String instanceScoreboardTeamName(
            UUID gameId,
            TeamId team
    ) {
        String gamePart = Objects.requireNonNull(
                gameId, "gameId").toString()
                .replace("-", "")
                .substring(0, 7);
        String teamPart = switch (Objects.requireNonNull(team, "team")) {
            case RED -> "r";
            case BLUE -> "b";
            case GREEN -> "g";
            case YELLOW -> "y";
        };
        return "anni_t_" + gamePart + "_" + teamPart;
    }

    private boolean shouldShowNexusSidebar(Player player) {
        return roundState() == RoundState.RUNNING
                || roundState() == RoundState.ENDING
                || mapSettings.activeMap().worldName().equals(player.getWorld().getName());
    }

    private boolean shouldShowVotingSidebar(Player player) {
        return mapSettings.votingWorld().equals(player.getWorld().getName());
    }

    private Objective createSidebarObjective(Scoreboard scoreboard) {
        return createSidebarObjective(scoreboard, SIDEBAR_KEYS.length);
    }

    private Objective createSidebarObjective(Scoreboard scoreboard, int rows) {
        Objective obj = scoreboard.registerNewObjective(
                NEXUS_OBJECTIVE,
                Criteria.DUMMY,
                Component.text(
                                serverPresentationSettings.displayName(),
                                NamedTextColor.GOLD)
                        .decorate(TextDecoration.BOLD));
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        for (int i = 0; i < rows; i++) {
            obj.getScore(SIDEBAR_KEYS[i]).setScore(rows - 1 - i);
        }
        return obj;
    }

    private void fillNexusSidebar(Scoreboard scoreboard) {
        Objective obj = createSidebarObjective(scoreboard);
        obj.getScore(SIDEBAR_KEYS[0]).customName(
                Component.text("--------", NamedTextColor.DARK_GRAY));
        obj.getScore(SIDEBAR_KEYS[1]).customName(
                Component.text("Public Game", NamedTextColor.AQUA)
                        .decorate(TextDecoration.BOLD));
        obj.getScore(SIDEBAR_KEYS[2]).customName(
                Component.text(getStatusText(), NamedTextColor.WHITE));
        obj.getScore(SIDEBAR_KEYS[3]).customName(Component.text(" "));
        obj.getScore(SIDEBAR_KEYS[4]).customName(
                Component.text(
                        "Red Nexus: " + currentNexusHealth(TeamId.RED),
                        NamedTextColor.RED));
        obj.getScore(SIDEBAR_KEYS[5]).customName(
                Component.text(
                        "Blue Nexus: " + currentNexusHealth(TeamId.BLUE),
                        NamedTextColor.BLUE));
        obj.getScore(SIDEBAR_KEYS[6]).customName(Component.text("  "));
        obj.getScore(SIDEBAR_KEYS[7]).customName(getBossSidebarLine());
        obj.getScore(SIDEBAR_KEYS[8]).customName(getTeamCountLine());
        obj.getScore(SIDEBAR_KEYS[9]).customName(Component.text("   "));
        obj.getScore(SIDEBAR_KEYS[10]).customName(Component.text(
                serverPresentationSettings.displayAddress(),
                NamedTextColor.GOLD));
    }

    private void fillVotingSidebar(Scoreboard scoreboard) {
        Objective obj = createSidebarObjective(scoreboard, 8);
        obj.getScore(SIDEBAR_KEYS[0]).customName(Component.text("--------", NamedTextColor.DARK_GRAY));
        obj.getScore(SIDEBAR_KEYS[1])
                .customName(Component.text("Map Voting", NamedTextColor.GREEN).decorate(TextDecoration.BOLD));
        obj.getScore(SIDEBAR_KEYS[2]).customName(
                Component.text(mapSettings.activeMap().displayName() + ": ", NamedTextColor.WHITE)
                        .append(Component.text(
                                getMapVoteCount(mapSettings.activeMap().id()), NamedTextColor.GREEN))
                        .append(Component.text(
                                getMapVoteCount(mapSettings.activeMap().id()) == 1 ? " vote" : " votes",
                                NamedTextColor.GRAY)));
        obj.getScore(SIDEBAR_KEYS[3]).customName(Component.text(" "));
        obj.getScore(SIDEBAR_KEYS[4]).customName(
                Component.text(getStatusText(), NamedTextColor.YELLOW));
        obj.getScore(SIDEBAR_KEYS[5]).customName(getTeamCountLine());
        obj.getScore(SIDEBAR_KEYS[6]).customName(Component.text("  "));
        obj.getScore(SIDEBAR_KEYS[7]).customName(Component.text(
                serverPresentationSettings.displayAddress(),
                NamedTextColor.GOLD));
    }

    private Optional<GameInstance> hostedLobbyFor(Player player) {
        return gameInstances.findByPlayer(player.getUniqueId())
                .filter(game -> game.category() == GameCategory.HOSTED)
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.LOBBY)
                .filter(game -> game.stagingWorldId()
                        .filter(player.getWorld().getName()::equals)
                        .isPresent());
    }

    private Optional<GameInstance> hostedRunningFor(Player player) {
        return gameInstances.findByPlayer(player.getUniqueId())
                .filter(game -> game.category() == GameCategory.HOSTED)
                .filter(game -> game.lifecycle()
                        == GameLifecycleState.RUNNING)
                .filter(game -> game.worldId().equals(
                        player.getWorld().getName()));
    }

    private void fillHostedLobbySidebar(
            Scoreboard scoreboard,
            GameInstance game
    ) {
        Objective obj = createSidebarObjective(scoreboard, 10);
        String hostName = game.hostId()
                .map(id -> playerNames.getOrDefault(
                        id, id.toString()))
                .orElse("Unknown");
        obj.getScore(SIDEBAR_KEYS[0]).customName(
                Component.text("--------", NamedTextColor.DARK_GRAY));
        obj.getScore(SIDEBAR_KEYS[1]).customName(
                Component.text("Hosted Game", NamedTextColor.GOLD)
                        .decorate(TextDecoration.BOLD));
        obj.getScore(SIDEBAR_KEYS[2]).customName(
                Component.text("Waiting in lobby", NamedTextColor.YELLOW));
        obj.getScore(SIDEBAR_KEYS[3]).customName(Component.text(" "));
        obj.getScore(SIDEBAR_KEYS[4]).customName(Component.text(
                "Map: " + mapTemplates.require(
                        game.mapTemplateId()).displayName(),
                NamedTextColor.AQUA));
        obj.getScore(SIDEBAR_KEYS[5]).customName(Component.text(
                "Players: " + game.participants().size(),
                NamedTextColor.WHITE));
        obj.getScore(SIDEBAR_KEYS[6]).customName(Component.text(
                "Visibility: " + (game.visibility()
                        == GameVisibility.PUBLIC
                        ? "Public" : "Whitelisted"),
                NamedTextColor.GRAY));
        obj.getScore(SIDEBAR_KEYS[7]).customName(Component.text(
                "Host: " + hostName, NamedTextColor.GREEN));
        obj.getScore(SIDEBAR_KEYS[8]).customName(Component.text("  "));
        obj.getScore(SIDEBAR_KEYS[9]).customName(Component.text(
                serverPresentationSettings.displayAddress(),
                NamedTextColor.GOLD));
    }

    private void fillHostedGameSidebar(
            Scoreboard scoreboard,
            GameInstance game
    ) {
        List<Component> rows = new ArrayList<>();
        String hostName = game.hostId()
                .map(id -> playerNames.getOrDefault(
                        id, id.toString()))
                .orElse("Unknown");
        rows.add(Component.text(
                "--------", NamedTextColor.DARK_GRAY));
        rows.add(Component.text(
                "Hosted Game", NamedTextColor.GOLD)
                .decorate(TextDecoration.BOLD));
        rows.add(Component.text(
                "Host: " + hostName, NamedTextColor.GREEN));
        rows.add(Component.text(
                game.phases().current()
                        .map(phase -> "Phase " + phase.number())
                        .orElse("Running"),
                NamedTextColor.WHITE));
        for (TeamId team : game.teams().configuredTeams().stream()
                .sorted().toList()) {
            rows.add(Component.text(
                    displayTeamName(team) + " Nexus: "
                            + game.nexuses().require(team)
                            .currentHealth(),
                    teamColor(team)));
        }
        rows.add(Component.text(
                "Modifiers: " + game.modifiers().enabled().size(),
                NamedTextColor.LIGHT_PURPLE));
        rows.add(Component.text(" "));
        rows.add(Component.text(
                serverPresentationSettings.displayAddress(),
                NamedTextColor.GOLD));
        if (rows.size() > SIDEBAR_KEYS.length) {
            rows = new ArrayList<>(
                    rows.subList(0, SIDEBAR_KEYS.length));
        }
        Objective objective = createSidebarObjective(
                scoreboard, rows.size());
        for (int index = 0; index < rows.size(); index++) {
            objective.getScore(SIDEBAR_KEYS[index])
                    .customName(rows.get(index));
        }
    }

    private String currentPublicGameSummary() {
        if (publicGame == null) {
            return "No active game";
        }
        if (publicGame.lifecycle() == GameLifecycleState.RUNNING) {
            String status = classFramework.phases().current()
                    .map(phase -> "Phase " + phase.number())
                    .orElse("Running");
            return mapSettings.activeMap().displayName() + ": " + status;
        }
        if (publicGame.lifecycle() == GameLifecycleState.ENDING) {
            return mapSettings.activeMap().displayName() + ": Ending";
        }
        return "No active game";
    }

    private int votingPlayerCount() {
        Optional<PublicVotingService.Snapshot> next =
                publicVoting.current();
        if (next.isPresent()) {
            return next.orElseThrow().participants().size();
        }
        World votingWorld = Bukkit.getWorld(mapSettings.votingWorld());
        return votingWorld == null
                ? 0
                : countPublicVotingPlayers(votingWorld);
    }

    private Component getTeamCountLine() {
        return Component.text("Red: ", NamedTextColor.RED)
                .append(Component.text(String.valueOf(countOnlinePlayersOnTeam(RED_TEAM)), NamedTextColor.WHITE))
                .append(Component.text(" | ", NamedTextColor.DARK_GRAY))
                .append(Component.text("Blue: ", NamedTextColor.BLUE))
                .append(Component.text(String.valueOf(countOnlinePlayersOnTeam(BLUE_TEAM)), NamedTextColor.WHITE));
    }

    private Component getBossSidebarLine() {
        if (roundState() != RoundState.RUNNING) {
            return Component.text("Boss: --", NamedTextColor.LIGHT_PURPLE);
        }
        if (classFramework.phases().current()
                .filter(phase -> phase.isAtLeast(GamePhase.PHASE_4))
                .isEmpty()) {
            return Component.text("Boss: Phase 4", NamedTextColor.LIGHT_PURPLE);
        }
        if (bossLifecycle != null) {
            BossLifecycleService.Status status = bossLifecycle.status();
            return switch (status.state()) {
                case ACTIVE -> Component.text(
                        "Boss: " + (status.type() == null
                                ? "Alive" : status.type().displayName()),
                        NamedTextColor.LIGHT_PURPLE);
                case COOLDOWN -> Component.text("Boss: ", NamedTextColor.LIGHT_PURPLE)
                        .append(Component.text(
                                status.cooldownSeconds() + "s", NamedTextColor.WHITE));
                case CONFIGURATION_BLOCKED -> Component.text(
                        "Boss: Config blocked", NamedTextColor.RED);
                default -> Component.text(
                        "Boss: " + status.state().name().toLowerCase(Locale.ROOT),
                        NamedTextColor.LIGHT_PURPLE);
            };
        }
        return Component.text("Boss: --", NamedTextColor.LIGHT_PURPLE);
    }

    private void updateSidebarLegacy() {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Objective obj = scoreboard.getObjective(NEXUS_OBJECTIVE);

        if (obj == null) {
            // First call (or after a server reload wiped it): register once and set scores
            obj = scoreboard.registerNewObjective(
                    NEXUS_OBJECTIVE,
                    Criteria.DUMMY,
                    Component.text("Annihilation", NamedTextColor.GOLD).decorate(TextDecoration.BOLD));
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            for (int i = 0; i < SIDEBAR_KEYS.length; i++) {
                obj.getScore(SIDEBAR_KEYS[i]).setScore(SIDEBAR_KEYS.length - 1 - i);
            }
        }

        // Update only the display text — no unregister/re-register so the client never
        // sees a blank
        obj.getScore(SIDEBAR_KEYS[0]).customName(Component.text("────────", NamedTextColor.DARK_GRAY));
        Set<String> sidebarKeys = Set.of(SIDEBAR_KEYS);
        for (String entry : new HashSet<>(scoreboard.getEntries())) {
            if (!sidebarKeys.contains(entry) && obj.getScore(entry).isScoreSet()) {
                scoreboard.resetScores(entry);
            }
        }

        obj.getScore(SIDEBAR_KEYS[1])
                .customName(Component.text("Red Nexus", NamedTextColor.RED).decorate(TextDecoration.BOLD));
        obj.getScore(SIDEBAR_KEYS[2]).customName(
                Component.text("HP: ", NamedTextColor.WHITE)
                        .append(Component.text(
                                String.valueOf(currentNexusHealth(TeamId.RED)),
                                NamedTextColor.RED))
                        .append(Component.text("/" + gameplaySettings.maximumNexusHealth(), NamedTextColor.DARK_GRAY)));
        obj.getScore(SIDEBAR_KEYS[3]).customName(Component.text(" "));
        obj.getScore(SIDEBAR_KEYS[4])
                .customName(Component.text("Blue Nexus", NamedTextColor.BLUE).decorate(TextDecoration.BOLD));
        obj.getScore(SIDEBAR_KEYS[5]).customName(
                Component.text("HP: ", NamedTextColor.WHITE)
                        .append(Component.text(
                                String.valueOf(currentNexusHealth(TeamId.BLUE)),
                                NamedTextColor.BLUE))
                        .append(Component.text("/" + gameplaySettings.maximumNexusHealth(), NamedTextColor.DARK_GRAY)));
        obj.getScore(SIDEBAR_KEYS[6]).customName(Component.text("  "));
        obj.getScore(SIDEBAR_KEYS[7]).customName(Component.text("Status", NamedTextColor.YELLOW));
        obj.getScore(SIDEBAR_KEYS[8]).customName(Component.text(getStatusText(), NamedTextColor.WHITE));
        obj.getScore(SIDEBAR_KEYS[9]).customName(getBossSidebarLine());
        obj.getScore(SIDEBAR_KEYS[10]).customName(getTeamCountLine());

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.setScoreboard(scoreboard);
        }
    }

    private String getStatusText() {
        if (roundState() == RoundState.COUNTDOWN) {
            return "Starting in " + Math.max(countdownSeconds, 1) + "s";
        }

        if (roundState() == RoundState.RUNNING) {
            return classFramework.phases().current()
                    .map(phase -> phase == GamePhase.PHASE_5
                            ? "Phase 5"
                            : "Phase " + phase.number() + " - "
                            + formatPhaseTime(phaseSecondsRemaining))
                    .orElse("Running");
        }

        if (roundState() == RoundState.ENDING) {
            return "Ending";
        }

        return "Waiting";
    }

    private String formatPhaseTime(int totalSeconds) {
        int safeSeconds = Math.max(totalSeconds, 0);
        return String.format(
                Locale.ROOT, "%d:%02d", safeSeconds / 60, safeSeconds % 60);
    }

    private void sendPublicMessage(Component message) {
        if (publicGame == null) {
            return;
        }
        publicGame.participants().stream()
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .filter(Player::isOnline)
                .forEach(player -> player.sendMessage(message));
    }

    private void showTitleToPublic(Component title, Component subtitle) {
        if (publicGame == null) {
            return;
        }
        Title message = Title.title(title, subtitle);
        publicGame.participants().stream()
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .filter(Player::isOnline)
                .forEach(player -> player.showTitle(message));
    }

    private void setNexusBlock(NexusTeam nexus, Material material) {
        World world = Bukkit.getWorld(mapSettings.activeMap().worldName());
        if (world == null) {
            getLogger()
                    .warning("Arena world '" + mapSettings.activeMap().worldName()
                            + "' could not be found while setting Nexus blocks.");
            return;
        }

        Location location = nexus == NexusTeam.RED ? redNexusBlock() : blueNexusBlock();
        world.getBlockAt(location).setType(material);
    }

    private NexusTeam getNexusAt(Location location) {
        if (location.getWorld() == null
                || !mapSettings.activeMap().worldName().equals(location.getWorld().getName())) {
            return null;
        }

        if (sameBlock(location, redNexusBlock())) {
            return NexusTeam.RED;
        }

        if (sameBlock(location, blueNexusBlock())) {
            return NexusTeam.BLUE;
        }

        return null;
    }

    private TeamId getNexusAt(
            GameInstance game,
            Location location
    ) {
        if (location.getWorld() == null
                || !game.worldId().equals(
                location.getWorld().getName())) {
            return null;
        }
        GameMapDefinition map = mapForGame(game);
        for (TeamId team : game.teams().configuredTeams()) {
            MapBlockPosition point = map.requireTeam(team).nexus();
            Location nexus = worldLocation(
                    game.worldId(),
                    point.x(), point.y(), point.z());
            if (sameBlock(location, nexus)) {
                return team;
            }
        }
        return null;
    }

    private boolean sameBlock(Location first, Location second) {
        return first.getBlockX() == second.getBlockX()
                && first.getBlockY() == second.getBlockY()
                && first.getBlockZ() == second.getBlockZ();
    }

    private void giveLobbyItems(Player player) {
        resetNonGamePlayerState(player);
        clearInventory(player);
        if (isInLobbyWorld(player)) {
            lobbyNavigationItems.give(player);
            return;
        }

        player.getInventory().setItem(0, lobbyItem(Material.FEATHER, "Choose Class", NamedTextColor.YELLOW));
        player.getInventory().setItem(1, lobbyItem(Material.NETHER_STAR, "Choose Team", NamedTextColor.WHITE));
        if (publicJoins == null
                || !publicJoins.staging(player.getUniqueId())) {
            player.getInventory().setItem(
                    2,
                    lobbyItem(
                            Material.FILLED_MAP,
                            "Vote Map",
                            NamedTextColor.GREEN));
        }
    }

    private void giveHostedPregameItems(
            Player player,
            GameInstance game
    ) {
        resetNonGamePlayerState(player);
        clearInventory(player);
        player.getInventory().setItem(
                0,
                lobbyItem(
                        Material.FEATHER,
                        "Choose Hosted Class",
                        NamedTextColor.YELLOW));
        hostedLobbyItems.give(player, game);
    }

    private ItemStack lobbyItem(Material material, String name, NamedTextColor color) {
        return lobbyItem(material, name, color, null);
    }

    private ItemStack lobbyItem(Material material, String name, NamedTextColor color, String loreText) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false));
        if (loreText != null) {
            meta.lore(List.of(Component.text(loreText, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        }
        meta.getPersistentDataContainer().set(lobbyItemKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isLobbyItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        Byte value = item.getItemMeta().getPersistentDataContainer().get(lobbyItemKey, PersistentDataType.BYTE);
        return value != null && value == (byte) 1;
    }

    private void resetNonGamePlayerState(Player player) {
        clearMatchPlayerState(player);
        arenaExpSnapshots.remove(player.getUniqueId());
        clearExperienceBar(player);
        player.setFoodLevel(20);
        player.setSaturation(20.0f);
    }

    private void clearMatchPlayerState(Player player) {
        if (playerMatchCleanup != null) {
            playerMatchCleanup.clear(player);
            return;
        }
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        player.setFlying(false);
        player.setAllowFlight(false);
        player.setFlySpeed(0.1F);
        player.setWalkSpeed(0.2F);
        player.setVelocity(new Vector());
        player.setFallDistance(0.0F);
        player.setFireTicks(0);
        player.setFreezeTicks(0);
        player.sendActionBar(Component.empty());
    }

    private void clearClassTransitionState(Player player) {
        if (playerMatchCleanup != null) {
            playerMatchCleanup.clear(player, false);
            return;
        }
        player.setFlying(false);
        player.setAllowFlight(false);
        player.setFlySpeed(0.1F);
        player.setWalkSpeed(0.2F);
        player.setVelocity(new Vector());
        player.setFallDistance(0.0F);
        player.setFireTicks(0);
        player.setFreezeTicks(0);
        player.sendActionBar(Component.empty());
    }

    private void cleanupGameClassRuntimes(
            GameInstance game,
            UnequipReason reason
    ) {
        if (game == null || classFramework == null) {
            return;
        }
        Set<UUID> players = new HashSet<>(
                game.participants());
        players.addAll(game.spectators());
        for (UUID playerId : players) {
            try {
                classFramework.players().deactivate(
                        playerId, reason);
            } catch (RuntimeException failure) {
                getLogger().log(
                        Level.SEVERE,
                        "Could not clean class runtime for "
                                + playerId + " in "
                                + game.displayId(),
                        failure);
            }
            Player online = Bukkit.getPlayer(playerId);
            if (online != null && online.isOnline()) {
                clearMatchPlayerState(online);
            }
        }
    }

    private void joinVotingLobby(Player player) {
        if (roundState() == RoundState.RUNNING || roundState() == RoundState.ENDING) {
            player.sendMessage(Component.text("A game is already running.", NamedTextColor.RED));
            return;
        }

        playerRoutes.transition(
                player.getUniqueId(),
                PlayerRoute.targeted(
                        PlayerContext.PUBLIC_VOTING,
                        publicGame.id()));
        teleport(player, votingSpawn());
        giveLobbyItems(player);
        player.sendMessage(Component.text("Joined Annihilation Lobby 1.", NamedTextColor.GREEN));
        updateSidebar();
    }

    private void openTeamGui(Player player) {
        GameInstance hosted = hostedPregameStaging(player)
                .or(() -> hostedLateJoinStaging(player))
                .orElse(null);
        if (hosted != null
                && hosted.lifecycle() == GameLifecycleState.LOBBY) {
            player.sendMessage(Component.text(
                    "Only the Hosted game host can assign pregame teams.",
                    NamedTextColor.YELLOW));
            return;
        }
        TeamGuiHolder holder = hosted == null
                ? new TeamGuiHolder(
                player.getUniqueId(), null, 0L)
                : new TeamGuiHolder(
                player.getUniqueId(),
                hosted.id(),
                hosted.uiRevision());
        Inventory inventory = menuDefinitionService.create(
                holder, "team-selector");
        if (hosted != null) {
            renderHostedTeamSelector(inventory, holder, hosted);
        }
        player.openInventory(inventory);
        if (hosted != null && hostedGuiUpdates != null) {
            GameInstance scopedGame = hosted;
            hostedGuiUpdates.track(new HostedGuiSession(
                    player.getUniqueId(),
                    HostedGuiType.HOST_TEAMS,
                    HostedGuiScope.game(hosted.id()),
                    inventory,
                    0,
                    null,
                    "",
                    hosted.uiRevision(),
                    Clock.systemUTC().instant(),
                    (session, refresh) -> {
                        GameInstance current = gameInstances.find(
                                scopedGame.id()).orElse(null);
                        if (current == null) {
                            renderHostedTeamUnavailable(
                                    session.inventory(), holder);
                        } else {
                            renderHostedTeamSelector(
                                    session.inventory(),
                                    holder,
                                    current);
                        }
                    }));
        }
    }

    private void renderHostedTeamUnavailable(
            Inventory inventory,
            TeamGuiHolder holder
    ) {
        inventory.clear();
        holder.revision(-1L);
        inventory.setItem(inventory.getSize() / 2, shopEntryItem(
                Material.BARRIER,
                "Hosted Game Unavailable",
                NamedTextColor.RED,
                "This Hosted Game no longer exists.",
                NamedTextColor.GRAY));
    }

    private void renderHostedTeamSelector(
            Inventory inventory,
            TeamGuiHolder holder,
            GameInstance game
    ) {
        MenuDefinition menu =
                menuDefinitionService.require("team-selector");
        for (MenuDefinition.Entry entry : menu.entries().values()) {
            String action = entry.item().action();
            if (!action.startsWith("join:")) {
                continue;
            }
            TeamId team;
            try {
                team = TeamId.valueOf(action.substring(
                        "join:".length()).toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            ItemStack item = inventory.getItem(entry.slot());
            if (item == null) {
                continue;
            }
            int players = game.teams().teamSizes()
                    .getOrDefault(team, 0);
            long ready = game.teams().assignments().entrySet()
                    .stream()
                    .filter(assignment ->
                            assignment.getValue() == team)
                    .map(Map.Entry::getKey)
                    .filter(game.kitRules().selections()::containsKey)
                    .count();
            UUID captain = game.kitBans().captains().get(team);
            boolean selected = game.teams().teamOf(
                    holder.viewerId()).filter(team::equals).isPresent();
            ItemMeta meta = item.getItemMeta();
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text(
                    "Players: " + players,
                    NamedTextColor.GRAY));
            lore.add(Component.text(
                    "Ready: " + ready + "/" + players,
                    NamedTextColor.GRAY));
            lore.add(Component.text(
                    "Captain: " + (captain == null
                            ? "not assigned"
                            : playerNames.getOrDefault(
                            captain, captain.toString())),
                    NamedTextColor.GRAY));
            lore.add(Component.text(
                    selected ? "\u2714 Selected" : "Click to join",
                    selected
                            ? NamedTextColor.GREEN
                            : NamedTextColor.YELLOW));
            meta.lore(lore.stream()
                    .map(line -> line.decoration(
                            TextDecoration.ITALIC, false))
                    .toList());
            meta.setEnchantmentGlintOverride(selected);
            item.setItemMeta(meta);
        }
        holder.revision(game.uiRevision());
    }

    private void handleTeamClick(Player player, int slot) {
        menuDefinitionService.require("team-selector").entryAtSlot(slot).ifPresent(entry -> {
            String action = entry.item().action();
            if (action.startsWith("join:")) {
                player.closeInventory();
                handleJoin(player, new String[] { action.substring("join:".length()) });
            }
        });
    }

    private void openMapVoteGui(Player player) {
        if (publicJoins.staging(player.getUniqueId())) {
            player.sendMessage(Component.text(
                    "Late-join staging cannot change the map vote.",
                    NamedTextColor.RED));
            return;
        }
        MenuDefinition menu = menuDefinitionService.require("map-vote");
        Inventory inventory = Bukkit.createInventory(
                new MapVoteGuiHolder(), menu.size(), menu.title());
        inventory.setItem(menu.contentSlots().getFirst(), shopEntryItem(
                Material.FILLED_MAP,
                mapSettings.activeMap().displayName(),
                NamedTextColor.GREEN,
                getMapVoteCount(mapSettings.activeMap().id()) + " votes",
                NamedTextColor.GRAY));
        player.openInventory(inventory);
    }

    private void handleMapVoteClick(Player player, ItemStack clicked) {
        if (clicked == null || clicked.getType() != Material.FILLED_MAP) {
            return;
        }

        if (publicJoins.staging(player.getUniqueId())) {
            player.closeInventory();
            player.sendMessage(Component.text(
                    "Late-join staging cannot change the map vote.",
                    NamedTextColor.RED));
            return;
        }
        if (!publicVoting.vote(
                player.getUniqueId(),
                mapSettings.activeMap().id())) {
            mapVotes.put(
                    player.getUniqueId(),
                    mapSettings.activeMap().id());
        }
        player.closeInventory();
        player.sendMessage(Component.text(
                "Voted for " + mapSettings.activeMap().displayName() + ".", NamedTextColor.GREEN));
        player.sendActionBar(Component.text(
                "Map vote: " + mapSettings.activeMap().displayName(), NamedTextColor.GREEN));
        updateSidebar();
    }

    private String getWinningMapVote() {
        return mapSettings.activeMap().displayName();
    }

    private int getMapVoteCount(String mapId) {
        if (publicVoting.current().isPresent()) {
            return publicVoting.voteCount(mapId);
        }
        int count = 0;
        for (String vote : mapVotes.values()) {
            if (mapId.equals(vote)) {
                count++;
            }
        }
        return count;
    }

    private int getWaitingPlayerCount() {
        int count = 0;
        World votingWorld = Bukkit.getWorld(mapSettings.votingWorld());
        if (votingWorld != null) {
            count += countPublicVotingPlayers(votingWorld);
        }
        count += countOnlinePlayersOnTeam(RED_TEAM);
        count += countOnlinePlayersOnTeam(BLUE_TEAM);
        return Math.min(count, gameplaySettings.lobbyCapacity());
    }

    private int countPublicVotingPlayers(World votingWorld) {
        return (int) votingWorld.getPlayers().stream()
                .filter(player -> playerRoutes.route(
                                player.getUniqueId())
                        .filter(route -> route.context()
                                == PlayerContext.PUBLIC_VOTING)
                        .isPresent())
                .count();
    }

    private boolean isInLobbyWorld(Player player) {
        return player.getWorld() != null && mapSettings.lobbyWorld().equals(player.getWorld().getName());
    }

    private boolean isNoCombatWorld(World world) {
        return world != null
                && (mapSettings.lobbyWorld().equals(world.getName())
                || mapSettings.votingWorld().equals(world.getName())
                || isHostedStagingWorld(world));
    }

    private boolean isLobbyOrVotingWorld(World world) {
        return world != null
                && (mapSettings.lobbyWorld().equals(world.getName())
                || mapSettings.votingWorld().equals(world.getName())
                || isHostedStagingWorld(world));
    }

    private boolean isHostedStagingWorld(World world) {
        if (world == null) {
            return false;
        }
        return gameInstances.findByWorld(world.getName())
                .filter(game ->
                        game.category() == GameCategory.HOSTED)
                .filter(game -> game.stagingWorldId()
                        .filter(world.getName()::equals)
                        .isPresent())
                .isPresent();
    }

    private boolean isInArenaBaseProtection(Location location) {
        return mapActionDecision(location)
                .filter(decision -> !decision.breakAllowed()
                        && decision.playable())
                .isPresent();
    }

    private Optional<MapActionRegionPolicy.Decision> mapActionDecision(
            Location location
    ) {
        return arenaMap(location).map(map -> mapActionRegions.inspect(
                map,
                location.getBlockX(),
                location.getBlockY(),
                location.getBlockZ()));
    }

    private boolean handleRegionDiagnostic(
            CommandSender sender,
            String[] args
    ) {
        if (args.length < 2
                || !"debug".equalsIgnoreCase(args[0])
                || !"region".equalsIgnoreCase(args[1])) {
            return false;
        }
        if (!sender.hasPermission(CombatLogoutService.DEBUG_PERMISSION)) {
            sender.sendMessage(Component.text(
                    "You do not have permission to inspect regions.",
                    NamedTextColor.RED));
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text(
                    "Region 'here' diagnostics require a player.",
                    NamedTextColor.RED));
            return true;
        }
        if (args.length != 3 || !"here".equalsIgnoreCase(args[2])) {
            sender.sendMessage(Component.text(
                    "Usage: /anni debug region here",
                    NamedTextColor.YELLOW));
            return true;
        }

        Location location = player.getLocation();
        GameMapDefinition map = arenaMap(location).orElse(null);
        if (map == null) {
            sender.sendMessage(Component.text(
                    "Region: no game arena owns world "
                            + location.getWorld().getName(),
                    NamedTextColor.YELLOW));
            return true;
        }
        MapActionRegionPolicy.Decision decision =
                mapActionRegions.inspect(
                        map,
                        location.getBlockX(),
                        location.getBlockY(),
                        location.getBlockZ());
        Optional<GameInstance> game = gameInstances.findByWorld(
                location.getWorld().getName());
        String protectedTeam = decision.protectedTeam()
                .map(TeamId::name).orElse("none");
        String nexusTeam = decision.nexusTeam()
                .map(TeamId::name).orElse("none");
        String participantTeam = getFrameworkTeam(player.getUniqueId())
                .map(TeamId::name).orElse("none");
        int relativeX = location.getBlockX()
                - (int) Math.floor(map.center().x());
        int relativeZ = location.getBlockZ()
                - (int) Math.floor(map.center().z());

        sender.sendMessage(Component.text(
                "Region diagnostic", NamedTextColor.GOLD));
        sender.sendMessage(Component.text(
                "game=" + game.map(GameInstance::displayId).orElse("legacy")
                        + " world=" + location.getWorld().getName()
                        + " map=" + map.id()
                        + " team=" + participantTeam,
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text(
                "block=" + location.getBlockX() + ","
                        + location.getBlockY() + ","
                        + location.getBlockZ()
                        + " relative=" + relativeX + ","
                        + location.getBlockY() + "," + relativeZ,
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text(
                "playable=" + decision.playable()
                        + " void-risk=" + decision.voidRisk()
                        + " map-protected=" + decision.globallyProtected(),
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text(
                "team-base=" + protectedTeam
                        + " nexus=" + nexusTeam
                        + " spawn-protected="
                        + spawnProtection.protectedNow(player.getUniqueId()),
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text(
                "place=" + decision.placeAllowed()
                        + " break=" + decision.breakAllowed()
                        + " ability=" + decision.abilityAllowed()
                        + " denial=" + decision.denialRule(),
                decision.denialRule()
                        == MapActionRegionPolicy.DenialRule.NONE
                        ? NamedTextColor.GREEN : NamedTextColor.RED));
        return true;
    }

    private boolean isActiveRankParticipant(Player player) {
        return roundState() == RoundState.RUNNING
                && isOnArenaTeam(player)
                && isArenaWorld(player.getLocation());
    }

    private boolean isInsideOwnNexusDefence(Player player, Location location) {
        Optional<TeamId> team = getFrameworkTeam(player.getUniqueId());
        Optional<GameInstance> game = gameInstances.findByPlayer(
                player.getUniqueId());
        if (team.isEmpty() || game.isEmpty()
                || !game.orElseThrow().worldId().equals(
                location.getWorld() == null
                        ? "" : location.getWorld().getName())) {
            return false;
        }
        GameMapDefinition map = mapForGame(game.orElseThrow());
        MapBlockPosition nexusPoint = map.requireTeam(
                team.orElseThrow()).nexus();
        Location nexus = worldLocation(
                game.orElseThrow().worldId(),
                nexusPoint.x(), nexusPoint.y(), nexusPoint.z());
        return nexus != null
                && nexus.getWorld() == location.getWorld()
                && nexus.distanceSquared(location)
                <= rankSettings.defensiveKillRadius() * rankSettings.defensiveKillRadius();
    }

    private boolean isArenaWorld(Location location) {
        return arenaMap(location).isPresent();
    }

    private boolean isInsideArenaBounds(Location location) {
        GameMapDefinition map = arenaMap(location).orElse(null);
        return map != null && map.containsPlayable(
                location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    private boolean isOutsideArenaBounds(Location location) {
        return isArenaWorld(location) && !isInsideArenaBounds(location);
    }

    private void teleport(Player player, Location destination) {
        World world = destination.getWorld();
        if (world == null) {
            player.sendMessage(Component.text("Destination world could not be found.", NamedTextColor.RED));
            return;
        }

        Optional<GameMapDefinition> map = arenaMap(destination);
        if (map.isPresent()) {
            faceArenaCenter(destination, map.orElseThrow());
        }
        player.teleport(destination);
        applyWorldPlayerRules(player, world);
        applyWorldExperienceRules(player, world);
    }

    private void faceArenaCenter(Location location) {
        faceArenaCenter(location, arenaMap(location)
                .orElse(mapSettings.activeMap()));
    }

    private void faceArenaCenter(
            Location location,
            GameMapDefinition map
    ) {
        Location center = worldLocation(
                map.worldName(),
                map.center().x(), map.center().y(), map.center().z());
        double dx = center.getX() - location.getX();
        double dz = center.getZ() - location.getZ();
        location.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
        location.setPitch(0.0f);
    }

    private Location redSpawn() {
        return mapLocation(mapSettings.activeMap()
                .requireTeam(TeamId.RED)
                .randomSpawn(ThreadLocalRandom.current()));
    }

    private Location blueSpawn() {
        return mapLocation(mapSettings.activeMap()
                .requireTeam(TeamId.BLUE)
                .randomSpawn(ThreadLocalRandom.current()));
    }

    private Location teamSpawn(TeamId team) {
        return mapLocation(mapSettings.activeMap()
                .requireTeam(team)
                .randomSpawn(ThreadLocalRandom.current()));
    }

    private Location teamSpawn(GameInstance game, TeamId team) {
        MapPoint point = mapForGame(game).requireTeam(team)
                .randomSpawn(ThreadLocalRandom.current());
        return worldLocation(
                game.worldId(), point.x(), point.y(), point.z());
    }

    private GameMapDefinition mapForGame(GameInstance game) {
        return mapTemplates.require(game.mapTemplateId())
                .definitionForWorld(game.worldId());
    }

    private Optional<GameMapDefinition> arenaMap(Location location) {
        World world = location == null ? null : location.getWorld();
        if (world == null) {
            return Optional.empty();
        }
        Optional<GameInstance> game =
                gameInstances.findByWorld(world.getName());
        if (game.filter(candidate -> candidate.worldId()
                .equals(world.getName())).isPresent()) {
            return Optional.of(mapForGame(game.orElseThrow()));
        }
        if (mapSettings.activeMap().worldName()
                .equals(world.getName())) {
            return Optional.of(mapSettings.activeMap());
        }
        return Optional.empty();
    }

    private TeamService instanceAwareTeamService() {
        return new InstanceTeamService(
                gameInstances,
                this::getFrameworkTeam,
                this::activeParticipant);
    }

    private boolean activeParticipant(
            GameInstance game,
            UUID playerId
    ) {
        return game.lifecycle() == GameLifecycleState.RUNNING
                && visibleMatchParticipant(game, playerId);
    }

    private boolean eligibleBarViewer(
            GameInstance game,
            UUID playerId,
            boolean allowEnding
    ) {
        boolean lifecycleEligible = game.lifecycle()
                == GameLifecycleState.RUNNING
                || allowEnding && game.lifecycle()
                == GameLifecycleState.ENDING;
        if (!lifecycleEligible
                || game.rejoins().find(playerId).isPresent()) {
            return false;
        }
        boolean participant = game.participants().contains(playerId);
        boolean spectator = game.spectators().contains(playerId);
        if (!participant && !spectator) {
            return false;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline()) {
            return false;
        }
        PlayerContext requiredContext = spectator
                || player.getGameMode() == GameMode.SPECTATOR
                ? PlayerContext.SPECTATING
                : PlayerContext.ACTIVE_GAME;
        return playerRoutes.route(playerId)
                .filter(route -> route.context() == requiredContext)
                .flatMap(PlayerRoute::targetId)
                .filter(game.id()::equals)
                .isPresent()
                && approvedGameWorld(game, player.getWorld());
    }

    private boolean visibleMatchParticipant(
            GameInstance game,
            UUID playerId
    ) {
        if (!game.participants().contains(playerId)
                || game.spectators().contains(playerId)
                || game.rejoins().find(playerId).isPresent()) {
            return false;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline()
                || player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        return playerRoutes.route(playerId)
                .filter(route -> route.context()
                        == PlayerContext.ACTIVE_GAME)
                .flatMap(PlayerRoute::targetId)
                .filter(game.id()::equals)
                .isPresent()
                && approvedGameWorld(game, player.getWorld());
    }

    private boolean approvedGameWorld(
            GameInstance game,
            World world
    ) {
        if (world == null) {
            return false;
        }
        String worldName = world.getName();
        if (game.worldId().equals(worldName)
                || game.bossWorldId()
                .filter(worldName::equals).isPresent()) {
            return true;
        }
        return game.category() == GameCategory.PUBLIC
                && bossSystemSettings != null
                && bossSystemSettings.worldName().equals(worldName);
    }

    private Location lobbySpawn() {
        List<MapPoint> spawns = mapSettings.lobbySpawns();
        MapPoint point = spawns.get(ThreadLocalRandom.current().nextInt(spawns.size()));
        return worldLocation(mapSettings.lobbyWorld(), point.x(), point.y(), point.z());
    }

    private Location votingSpawn() {
        MapPoint point = mapSettings.votingSpawn();
        return worldLocation(mapSettings.votingWorld(), point.x(), point.y(), point.z());
    }

    /**
     * Keeps Paper's own fallback spawn aligned with navigation routing.
     * Plugin teleports preserve the exact configured fractional coordinates;
     * these world spawns cover vanilla joins and emergency fallback paths.
     */
    private void applyConfiguredLobbyWorldSpawns() {
        World lobby = Bukkit.getWorld(mapSettings.lobbyWorld());
        if (lobby != null) {
            MapPoint point = mapSettings.lobbySpawns().getFirst();
            lobby.setSpawnLocation(new Location(lobby, point.x(), point.y(), point.z()));
        }
        World voting = Bukkit.getWorld(mapSettings.votingWorld());
        if (voting != null) {
            MapPoint point = mapSettings.votingSpawn();
            voting.setSpawnLocation(new Location(voting, point.x(), point.y(), point.z()));
        }
    }

    private Location redNexusBlock() {
        return mapLocation(mapSettings.activeMap().requireTeam(TeamId.RED).nexus());
    }

    private Location blueNexusBlock() {
        return mapLocation(mapSettings.activeMap().requireTeam(TeamId.BLUE).nexus());
    }

    private Location arenaCenter() {
        return mapLocation(mapSettings.activeMap().center());
    }

    private Location mapLocation(MapPoint point) {
        return worldLocation(mapSettings.activeMap().worldName(), point.x(), point.y(), point.z());
    }

    private Location mapLocation(MapBlockPosition point) {
        return worldLocation(mapSettings.activeMap().worldName(), point.x(), point.y(), point.z());
    }

    private Location worldLocation(String worldName, double x, double y, double z) {
        return new Location(Bukkit.getWorld(worldName), x, y, z);
    }

    private void ensureWorldLoaded(String worldName) {
        if (Bukkit.getWorld(worldName) != null) {
            return;
        }

        World world = Bukkit.createWorld(new WorldCreator(worldName));
        if (world == null) {
            getLogger().warning("Could not load world '" + worldName + "'.");
        }
    }

    private void cleanupLobbyVotingEntities() {
        cleanupWorldEntities(Bukkit.getWorld(mapSettings.lobbyWorld()));
        cleanupWorldEntities(Bukkit.getWorld(mapSettings.votingWorld()));
    }

    private void cleanupWorldEntities(World world) {
        if (world == null) {
            return;
        }

        for (Entity entity : world.getEntities()) {
            if (entity instanceof Item || entity instanceof Mob) {
                entity.remove();
            }
        }
    }

    private void configureWorldRules() {
        configureWorldRules(Bukkit.getWorld(mapSettings.lobbyWorld()), gameplaySettings.lobbyWeatherCycle());
        configureWorldRules(Bukkit.getWorld(mapSettings.votingWorld()), gameplaySettings.lobbyWeatherCycle());
        configureWorldRules(
                Bukkit.getWorld(mapSettings.activeMap().worldName()), gameplaySettings.arenaWeatherCycle());
    }

    private void captureGameWorldBaseline(
            UUID gameId,
            World world
    ) {
        if (world == null) {
            return;
        }
        gameWorldBaselines.computeIfAbsent(
                        Objects.requireNonNull(gameId, "gameId"),
                        ignored -> new LinkedHashMap<>())
                .putIfAbsent(
                        world.getName(),
                        GameWorldStateSnapshot.capture(world));
    }

    private void restoreGameWorldBaselines(UUID gameId) {
        Map<String, GameWorldStateSnapshot> baselines =
                gameWorldBaselines.remove(Objects.requireNonNull(
                        gameId, "gameId"));
        if (baselines == null) {
            return;
        }
        baselines.forEach((worldName, baseline) -> {
            World world = Bukkit.getWorld(worldName);
            if (world == null) {
                return;
            }
            try {
                baseline.restore(world);
            } catch (RuntimeException failure) {
                getLogger().log(
                        Level.WARNING,
                        "Could not restore environment baseline for "
                                + worldName,
                        failure);
            }
        });
    }

    private void configureWorldRules(World world, boolean allowWeatherCycle) {
        if (world == null) {
            return;
        }

        gameplaySettings.gameRules().forEach((name, value) -> setBooleanGameRule(world, name, value));
        // Paper currently exposes the vanilla locator bar only as a world-wide
        // gamerule. Disable it until per-viewer teammate-only waypoints are
        // available; leaking enemy or cross-instance positions is worse than
        // omitting the optional dots.
        setBooleanGameRule(world, "locatorBar", false);
        world.setTime(gameplaySettings.fixedWorldTime());

        if (allowWeatherCycle) {
            setBooleanGameRule(world, "doWeatherCycle", true);
        } else {
            setBooleanGameRule(world, "doWeatherCycle", false);
            world.setStorm(false);
            world.setThundering(false);
            world.setWeatherDuration(gameplaySettings.clearWeatherDurationSeconds() * 20);
            world.setThunderDuration(0);
        }
    }

    @SuppressWarnings({ "unchecked", "deprecation", "removal" })
    private void setBooleanGameRule(World world, String name, boolean value) {
        GameRule<?> rule = GameRule.getByName(name);
        if (rule != null && rule.getType() == Boolean.class) {
            world.setGameRule((GameRule<Boolean>) rule, value);
        }
    }

    private void applyWorldPlayerRules(Player player, World world) {
        boolean protectedLobby = isLobbyOrVotingWorld(world);
        player.setGameMode(protectedLobby ? GameMode.ADVENTURE : GameMode.SURVIVAL);
        boolean canFly = protectedLobby
                || classFramework != null && classFramework.activeClassGuard().isActive(
                player, OfficialClassIds.ACROBAT);
        player.setAllowFlight(canFly);
        if (!canFly) {
            player.setFlying(false);
        }
    }

    private void applyWorldExperienceRules(Player player, World world) {
        if (mapSettings.lobbyWorld().equals(world.getName())
                || mapSettings.votingWorld().equals(world.getName())) {
            arenaExpSnapshots.remove(player.getUniqueId());
            clearExperienceBar(player);
            return;
        }

        if (mapSettings.activeMap().worldName().equals(world.getName())) {
            restoreArenaExpSnapshot(player);
        }
    }

    private void saveArenaExpSnapshot(Player player) {
        arenaExpSnapshots.put(
                player.getUniqueId(),
                new PlayerExpSnapshot(player.getLevel(), player.getExp(), player.getTotalExperience()));
    }

    private void restoreArenaExpSnapshot(Player player) {
        PlayerExpSnapshot snapshot = arenaExpSnapshots.remove(player.getUniqueId());
        if (snapshot == null) {
            return;
        }

        player.setLevel(snapshot.level);
        player.setExp(snapshot.exp);
        player.setTotalExperience(snapshot.totalExperience);
    }

    private void clearExperienceBar(Player player) {
        player.setLevel(0);
        player.setExp(0.0f);
        player.setTotalExperience(0);
    }

    private void startStatsApi() {
        if (!loadStatsApiConfig()) {
            return;
        }

        if (!statsApiConfig.getBoolean("enabled", true)) {
            getLogger().info("Stats API disabled in stats-api.yml.");
            return;
        }

        String host = statsApiConfig.getString("host", "0.0.0.0");
        int port = statsApiConfig.getInt("port", 8765);
        try {
            statsApiServer = HttpServer.create(new InetSocketAddress(host, port), 0);
            statsApiServer.createContext("/stats", this::handleStatsApiRequest);
            statsApiServer.setExecutor(null);
            statsApiServer.start();
            getLogger().info("Stats API listening on http://" + host + ":" + port + "/stats");
        } catch (IOException exception) {
            getLogger().warning("Could not start Stats API: " + exception.getMessage());
        }
    }

    private boolean loadStatsApiConfig() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().warning("Could not create plugin data folder.");
            return false;
        }

        statsApiFile = new File(getDataFolder(), "stats-api.yml");
        statsApiConfig = YamlConfiguration.loadConfiguration(statsApiFile);
        boolean changed = false;
        if (!statsApiConfig.contains("enabled")) {
            statsApiConfig.set("enabled", true);
            changed = true;
        }
        if (!statsApiConfig.contains("host")) {
            statsApiConfig.set("host", "0.0.0.0");
            changed = true;
        }
        if (!statsApiConfig.contains("port")) {
            statsApiConfig.set("port", 8765);
            changed = true;
        }
        if (!statsApiConfig.contains("api-key")) {
            statsApiConfig.set("api-key", UUID.randomUUID().toString().replace("-", ""));
            changed = true;
        }
        statsApiKey = statsApiConfig.getString("api-key", "");
        if (changed) {
            try {
                statsApiConfig.save(statsApiFile);
            } catch (IOException exception) {
                getLogger().warning("Could not save stats-api.yml: " + exception.getMessage());
                return false;
            }
        }
        return true;
    }

    private void stopStatsApi() {
        if (statsApiServer != null) {
            statsApiServer.stop(0);
            statsApiServer = null;
        }
    }

    private void handleStatsApiRequest(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"method_not_allowed\"}");
            return;
        }

        String key = exchange.getRequestHeaders().getFirst("X-API-Key");
        Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());
        if (key == null || key.isBlank()) {
            key = params.get("key");
        }
        if (statsApiKey == null || !statsApiKey.equals(key)) {
            sendJson(exchange, 401, "{\"error\":\"unauthorized\"}");
            return;
        }

        String playerQuery = params.get("player");
        if (playerQuery == null || playerQuery.isBlank()) {
            sendJson(exchange, 400, "{\"error\":\"missing_player\"}");
            return;
        }

        UUID uuid = findKnownPlayerId(playerQuery);
        if (uuid == null) {
            sendJson(exchange, 404, "{\"error\":\"player_not_found\"}");
            return;
        }

        GameStatisticsCategory category;
        try {
            category = StatsApiPresenter.parseCategory(
                    params.get("category"));
        } catch (IllegalArgumentException exception) {
            sendJson(exchange, 400,
                    "{\"error\":\"invalid_category\"}");
            return;
        }
        exchange.getResponseHeaders().set(
                "X-Stats-Schema-Version",
                Integer.toString(StatsApiPresenter.SCHEMA_VERSION));
        sendJson(exchange, 200, statsApiPresenter.playerJson(
                uuid,
                playerNames.getOrDefault(uuid, ""),
                category,
                statistics.snapshot(uuid, category),
                statistics.recentGames(uuid, category, 5)));
    }

    private Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> params = new HashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return params;
        }

        for (String pair : rawQuery.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = java.net.URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
            String value = parts.length > 1 ? java.net.URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "";
            params.put(key, value);
        }
        return params;
    }

    private void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream body = exchange.getResponseBody()) {
            body.write(bytes);
        }
    }

    private enum NexusTeam {
        RED,
        BLUE
    }

    private final class HostedRuntimeEvents
            implements HostedMatchRuntimeService.Events {
        @Override
        public void onStarted(GameInstance game) {
            World world = Bukkit.getWorld(game.worldId());
            if (world == null) {
                throw new IllegalStateException(
                        "Hosted world is not loaded: " + game.worldId());
            }
            GameMapDefinition map = mapForGame(game);
            for (Chunk chunk : world.getLoadedChunks()) {
                suppressHostedDiamonds(game, chunk);
            }
            game.teams().configuredTeams().forEach(team ->
                    setHostedNexusBlock(
                            game, team,
                            gameplaySettings.activeNexusMaterial()));

            BossBar bar = Bukkit.createBossBar(
                    "Hosted Game \u2022 Phase 1",
                    BarColor.YELLOW,
                    BarStyle.SOLID);
            BossBar previous = hostedPhaseBossBars.put(
                    game.id(), bar);
            if (previous != null) {
                previous.removeAll();
            }

            for (UUID playerId : game.participants()) {
                Player player = Bukkit.getPlayer(playerId);
                if (player == null || !player.isOnline()) {
                    continue;
                }
                TeamId team = game.teams().teamOf(playerId)
                        .orElseGet(() -> assignSmallestHostedTeam(
                                game, playerId));
                chooseHostedKit(game, playerId);
                resetNonGamePlayerState(player);
                clearInventory(player);
                removeBukkitTeamEntries(player);
                ensureTeam(
                        scoreboardTeamName(team),
                        displayTeamName(team),
                        teamColor(team)).addEntry(player.getName());
                playerRoutes.transition(
                        playerId,
                        PlayerRoute.targeted(
                                PlayerContext.ACTIVE_GAME, game.id()));
                teleport(player, teamSpawn(game, team));
                player.setGameMode(GameMode.SURVIVAL);
                applyKit(player);
                spawnProtection.grant(
                        playerId,
                        publicRoutingSettings.spawnProtection());
                player.showTitle(Title.title(
                        Component.text(
                                "Hosted Game", NamedTextColor.GOLD),
                        Component.text(
                                map.displayName() + " \u2022 Phase 1",
                                NamedTextColor.YELLOW)));
            }
            reconcileGameBar(
                    game, PHASE_BAR_ID, bar);
            updateHostedPhaseBossBar(
                    game, GamePhase.PHASE_1,
                    gameplaySettings.phaseDurationSeconds(
                            GamePhase.PHASE_1));
            updateGameSidebar(game);
        }

        @Override
        public void onStartFailed(
                GameInstance game,
                RuntimeException failure
        ) {
            getLogger().log(
                    Level.SEVERE,
                    "Hosted game " + game.displayId()
                            + " failed to start",
                    failure);
            BossBar bar = hostedPhaseBossBars.remove(game.id());
            if (bar != null) {
                bar.removeAll();
            }
            game.barViewers().clear(PHASE_BAR_ID);
            restoreHostedDiamonds(game);
            for (UUID playerId : game.participants()) {
                classFramework.players().deactivate(
                        playerId, UnequipReason.ROUND_END);
                spawnProtection.revoke(playerId);
                Player player = Bukkit.getPlayer(playerId);
                if (player == null || !player.isOnline()) {
                    continue;
                }
                clearMatchPlayerState(player);
                removePlayerFromBars(player);
                if (!enterHostedLobby(player, game)) {
                    resetNonGamePlayerState(player);
                    clearInventory(player);
                    removeBukkitTeamEntries(player);
                    playerRoutes.transition(
                            playerId, PlayerRoute.mainLobby());
                    teleport(player, lobbySpawn());
                    giveLobbyItems(player);
                }
                player.sendMessage(Component.text(
                        "The Hosted match could not start. "
                                + "You were returned safely.",
                        NamedTextColor.RED));
            }
            updateGameSidebar(game);
        }

        @Override
        public void onClock(
                GameInstance game,
                GamePhase phase,
                int remainingSeconds
        ) {
            updateHostedPhaseBossBar(
                    game, phase, remainingSeconds);
        }

        @Override
        public void onPhaseChanged(
                GameInstance game,
                GamePhase phase,
                int remainingSeconds
        ) {
            updateHostedPhaseBossBar(
                    game, phase, remainingSeconds);
            if (phase == GamePhase.PHASE_3) {
                restoreHostedDiamonds(game);
            }
            Component announcement = Component.text(
                    "Phase " + phase.number() + " has begun!",
                    phase.number() >= 3
                            ? NamedTextColor.LIGHT_PURPLE
                            : NamedTextColor.YELLOW);
            forEachHostedPlayer(game, player -> {
                player.showTitle(Title.title(
                        announcement,
                        Component.text(
                                phase == GamePhase.PHASE_5
                                        ? "Final phase"
                                        : "Nexus rules have advanced",
                                NamedTextColor.GRAY)));
                player.playSound(
                        player.getLocation(),
                        Sound.BLOCK_BEACON_ACTIVATE,
                        0.8F,
                        0.8F + (phase.number() * 0.08F));
            });
            updateGameSidebar(game);
        }

        @Override
        public void onNexusDamaged(
                GameInstance game,
                UUID attackerId,
                TeamId nexusTeam,
                int damage,
                int currentHealth,
                boolean destroyed
        ) {
            Player attacker = Bukkit.getPlayer(attackerId);
            if (attacker != null) {
                game.phases().current().ifPresent(phase ->
                        classFramework.nexusDamage().afterDamage(
                                attacker, nexusTeam, damage, phase));
            }
            Component message = Component.text(
                            displayTeamName(nexusTeam) + " Nexus",
                            teamColor(nexusTeam))
                    .append(Component.text(
                            " was damaged"
                                    + (attacker == null
                                    ? ""
                                    : " by " + attacker.getName())
                                    + " (" + currentHealth + " HP)",
                            NamedTextColor.GRAY));
            forEachHostedPlayer(game, player -> {
                player.sendActionBar(message);
                player.playSound(
                        player.getLocation(),
                        destroyed
                                ? Sound.ENTITY_WITHER_DEATH
                                : Sound.BLOCK_ANVIL_LAND,
                        destroyed ? 0.9F : 0.35F,
                        destroyed ? 0.8F : 1.6F);
            });
            if (destroyed) {
                setHostedNexusBlock(
                        game,
                        nexusTeam,
                        gameplaySettings.destroyedNexusMaterial());
            }
            savePlayerData();
            updateGameSidebar(game);
        }

        @Override
        public void onUnattributedNexusDamage(
                GameInstance game,
                TeamId nexusTeam,
                int damage,
                int currentHealth
        ) {
            Component message = Component.text(
                            displayTeamName(nexusTeam) + " Nexus",
                            teamColor(nexusTeam))
                    .append(Component.text(
                            " bled for " + damage + " damage ("
                                    + currentHealth + " HP)",
                            NamedTextColor.GRAY));
            forEachHostedPlayer(
                    game, player -> player.sendActionBar(message));
            if (currentHealth == 0) {
                setHostedNexusBlock(
                        game,
                        nexusTeam,
                        gameplaySettings.destroyedNexusMaterial());
            }
            updateGameSidebar(game);
        }

        @Override
        public void onAbandonmentStarted(
                GameInstance game,
                Duration grace
        ) {
            getLogger().info(
                    "Hosted game " + game.displayId()
                            + " has no online participants; abandonment "
                            + "grace started for " + grace.toSeconds()
                            + " seconds.");
        }

        @Override
        public void onEnded(
                GameInstance game,
                Optional<TeamId> winner,
                GameSessionRecord.EndReason reason
        ) {
            BossBar bar = hostedPhaseBossBars.remove(game.id());
            if (bar != null) {
                bar.removeAll();
            }
            game.barViewers().clear(PHASE_BAR_ID);
            hostedPhaseLockedDiamonds.remove(game.id());
            respawningOres.keySet().removeIf(location ->
                    location.getWorld() != null
                            && game.worldId().equals(
                            location.getWorld().getName()));
            Set<UUID> players = new HashSet<>(game.participants());
            players.addAll(game.spectators());
            for (UUID playerId : players) {
                Player player = Bukkit.getPlayer(playerId);
                if (player == null || !player.isOnline()) {
                    playerRoutes.clear(playerId);
                    continue;
                }
                classFramework.players().deactivate(
                        playerId, UnequipReason.ROUND_END);
                clearMatchPlayerState(player);
                removePlayerFromBars(player);
                resetNonGamePlayerState(player);
                clearInventory(player);
                removeBukkitTeamEntries(player);
                playerRoutes.transition(
                        playerId, PlayerRoute.mainLobby());
                teleport(player, lobbySpawn());
                giveLobbyItems(player);
                Component subtitle = winner
                        .map(team -> Component.text(
                                displayTeamName(team) + " won",
                                teamColor(team)))
                        .orElse(Component.text(
                                reason == GameSessionRecord.EndReason.ABANDONED
                                        ? "Game abandoned"
                                        : "Game closed",
                                NamedTextColor.GRAY));
                player.showTitle(Title.title(
                        Component.text(
                                "Hosted Game Over",
                                NamedTextColor.GOLD),
                        subtitle));
            }
            savePlayerData();
            Bukkit.getScheduler().runTask(
                    AnnihilationPlugin.this,
                    () -> {
                        try {
                            destroyHostedInstance(game.id());
                        } catch (RuntimeException failure) {
                            getLogger().log(
                                    Level.SEVERE,
                                    "Could not clean Hosted game "
                                            + game.displayId(),
                                    failure);
                        }
                        players.forEach(
                                AnnihilationPlugin.this
                                        ::restorePersistentClassSelection);
                        updateSidebar();
                    });
        }
    }

    private void updateHostedPhaseBossBar(
            GameInstance game,
            GamePhase phase,
            int remainingSeconds
    ) {
        BossBar bar = hostedPhaseBossBars.get(game.id());
        if (bar == null) {
            return;
        }
        if (phase == GamePhase.PHASE_5) {
            bar.setTitle("Hosted Game \u2022 Phase 5 \u2022 Final Phase");
            bar.setProgress(1.0D);
            bar.setColor(BarColor.RED);
            reconcileGameBar(
                    game, PHASE_BAR_ID, bar);
            return;
        }
        int total = Math.max(
                1, gameplaySettings.phaseDurationSeconds(phase));
        int remaining = Math.max(0, remainingSeconds);
        bar.setTitle(String.format(
                Locale.ROOT,
                "Hosted Game \u2022 Phase %d \u2022 %d:%02d",
                phase.number(), remaining / 60, remaining % 60));
        bar.setProgress(Math.max(
                0.0D, Math.min(1.0D, remaining / (double) total)));
        bar.setColor(
                phase.number() >= 3
                        ? BarColor.PURPLE : BarColor.YELLOW);
        reconcileGameBar(
                game, PHASE_BAR_ID, bar);
    }

    private TeamId assignSmallestHostedTeam(
            GameInstance game,
            UUID playerId
    ) {
        Map<TeamId, Integer> sizes = game.teams().teamSizes();
        TeamId selected = game.teams().configuredTeams().stream()
                .min(Comparator
                        .comparingInt((TeamId team) ->
                                sizes.getOrDefault(team, 0))
                        .thenComparing(Enum::ordinal))
                .orElseThrow();
        gameInstances.assignParticipant(
                game.id(), playerId, selected);
        return selected;
    }

    private void chooseHostedKit(
            GameInstance game,
            UUID playerId
    ) {
        if (game.kitRules().selections().containsKey(playerId)) {
            return;
        }
        List<ClassId> candidates = new ArrayList<>();
        candidates.add(OfficialClassIds.CIVILIAN);
        classFramework.registry().ids().stream()
                .filter(id -> !candidates.contains(id))
                .forEach(candidates::add);
        for (ClassId candidate : candidates) {
            boolean normalAccess = getFrameworkClassAccess(playerId)
                    .canUse(classFramework.registry()
                            .require(candidate).metadata());
            if (game.kitRules().select(
                    playerId, candidate, normalAccess)) {
                classFramework.players().select(playerId, candidate);
                return;
            }
        }
        throw new IllegalStateException(
                "Hosted player has no selectable kit: " + playerId);
    }

    private void ensureInstanceDefaultKit(
            GameInstance game,
            UUID playerId
    ) {
        if (game.kitRules().selections().containsKey(playerId)) {
            return;
        }
        if (!game.kitRules().select(
                playerId, OfficialClassIds.CIVILIAN, true)) {
            throw new IllegalStateException(
                    "Civilian is unavailable in " + game.displayId());
        }
        classFramework.players().select(
                playerId, OfficialClassIds.CIVILIAN);
    }

    private void setHostedNexusBlock(
            GameInstance game,
            TeamId team,
            Material material
    ) {
        World world = Bukkit.getWorld(game.worldId());
        if (world == null) {
            return;
        }
        MapBlockPosition point = mapForGame(game)
                .requireTeam(team).nexus();
        world.getBlockAt(
                point.x(), point.y(), point.z())
                .setType(material, false);
    }

    private void forEachHostedPlayer(
            GameInstance game,
            java.util.function.Consumer<Player> action
    ) {
        for (UUID playerId : game.participants()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                action.accept(player);
            }
        }
    }

    private record DamageAttribution(UUID attackerId, long expiresAtMillis) {
    }

    private record DamageContribution(
            double damage,
            long expiresAtMillis
    ) {
    }

    private enum RoundState {
        WAITING,
        COUNTDOWN,
        RUNNING,
        ENDING
    }

    private enum CosmeticCategory {
        KILL_EFFECT("Kill Effect"),
        KILL_SOUND("Kill Sound"),
        KILL_MESSAGE("Kill Chat Message"),
        NEXUS_MESSAGE("Nexus Chat Message");

        private final String displayName;

        CosmeticCategory(String displayName) {
            this.displayName = displayName;
        }
    }

    private enum KillEffect {
        DEFAULT,
        LIGHTNING
    }

    private enum KillSound {
        DEFAULT,
        THUNDER
    }

    private enum KillMessage {
        DEFAULT,
        POOPED_ON
    }

    private enum NexusMessage {
        DEFAULT,
        EXPLODED
    }

    private enum BossLootScreen {
        MAIN,
        FAIRY_WARLORD
    }

    private enum BossLootItem {
        FAIRY_SWORD(Material.NETHERITE_SWORD, "fairy_sword", 100001, "Fairy Sword", NamedTextColor.LIGHT_PURPLE),
        FAIRY_AXE(Material.NETHERITE_AXE, "fairy_axe", 100002, "Fairy Axe", NamedTextColor.LIGHT_PURPLE),
        FAIRY_PICKAXE(Material.NETHERITE_PICKAXE, "fairy_pickaxe", 100003, "Fairy Pickaxe",
                NamedTextColor.LIGHT_PURPLE),
        FAIRY_BOW(Material.BOW, "fairy_bow", 100004, "Fairy Bow", NamedTextColor.LIGHT_PURPLE),
        FAIRY_HELMET(Material.NETHERITE_HELMET, "fairy_helmet", 100005, "Fairy Helmet", NamedTextColor.LIGHT_PURPLE),
        FAIRY_CHESTPLATE(Material.NETHERITE_CHESTPLATE, "fairy_chestplate", 100006, "Fairy Chestplate",
                NamedTextColor.LIGHT_PURPLE),
        FAIRY_LEGGINGS(Material.NETHERITE_LEGGINGS, "fairy_leggings", 100007, "Fairy Leggings",
                NamedTextColor.LIGHT_PURPLE),
        FAIRY_BOOTS(Material.NETHERITE_BOOTS, "fairy_boots", 100008, "Fairy Boots", NamedTextColor.LIGHT_PURPLE);

        private final Material material;
        private final String modelId;
        private final int customModelData;
        private final String displayName;
        private final NamedTextColor color;

        BossLootItem(Material material, String modelId, int customModelData, String displayName, NamedTextColor color) {
            this.material = material;
            this.modelId = modelId;
            this.customModelData = customModelData;
            this.displayName = displayName;
            this.color = color;
        }

        private boolean isArmor() {
            return material == Material.NETHERITE_HELMET
                    || material == Material.NETHERITE_CHESTPLATE
                    || material == Material.NETHERITE_LEGGINGS
                    || material == Material.NETHERITE_BOOTS;
        }

        private EquipmentSlot equipmentSlot() {
            return switch (material) {
                case NETHERITE_HELMET -> EquipmentSlot.HEAD;
                case NETHERITE_CHESTPLATE -> EquipmentSlot.CHEST;
                case NETHERITE_LEGGINGS -> EquipmentSlot.LEGS;
                case NETHERITE_BOOTS -> EquipmentSlot.FEET;
                default -> EquipmentSlot.HAND;
            };
        }

        private String enchantName() {
            return switch (this) {
                case FAIRY_SWORD -> "Fairy Blessing";
                case FAIRY_AXE -> "Fairy Reprieve";
                case FAIRY_PICKAXE -> "Fairy's Touch";
                case FAIRY_BOW -> "Fairy Lift";
                case FAIRY_HELMET, FAIRY_CHESTPLATE, FAIRY_LEGGINGS, FAIRY_BOOTS -> "Fairy Bulwark";
            };
        }

        private List<String> powerLore() {
            return switch (this) {
                case FAIRY_SWORD -> List.of(
                        "Right-click a teammate:",
                        "Regen I + Speed I for 15s.",
                        "Cooldown: 30s.");
                case FAIRY_AXE -> List.of(
                        "Right-click a teammate:",
                        "Cleanses negative effects.",
                        "Grants Resistance I for 10s.",
                        "Cooldown: 30s.");
                case FAIRY_PICKAXE -> List.of(
                        "Right-click: Haste I for 10s.",
                        "Cooldown: 20s.",
                        "1/5 chance to restore +1 allied Nexus HP",
                        "when damaging the enemy Nexus.");
                case FAIRY_BOW -> List.of(
                        "Arrows apply Levitation for 3s.",
                        "Each target has 15s immunity",
                        "after being lifted.");
                case FAIRY_HELMET, FAIRY_CHESTPLATE, FAIRY_LEGGINGS, FAIRY_BOOTS -> List.of(
                        "+2.5 hearts per Fairy armor piece.",
                        "-2.5% outgoing damage per piece.");
            };
        }
    }

    private static final class PlayerExpSnapshot {
        private final int level;
        private final float exp;
        private final int totalExperience;

        private PlayerExpSnapshot(int level, float exp, int totalExperience) {
            this.level = level;
            this.exp = exp;
            this.totalExperience = totalExperience;
        }
    }

    private enum Kit {
        CIVILIAN(OfficialClassIds.CIVILIAN, "Civilian", NamedTextColor.WHITE),
        WARRIOR(OfficialClassIds.WARRIOR, "Warrior", NamedTextColor.RED),
        MINER(OfficialClassIds.MINER, "Miner", NamedTextColor.BLUE),
        SCOUT(OfficialClassIds.SCOUT, "Scout", NamedTextColor.GREEN),
        TRANSPORTER(OfficialClassIds.TRANSPORTER, "Transporter", NamedTextColor.AQUA);

        private final ClassId classId;
        private final String displayName;
        private final NamedTextColor color;

        Kit(ClassId classId, String displayName, NamedTextColor color) {
            this.classId = classId;
            this.displayName = displayName;
            this.color = color;
        }

        private static Kit fromClassId(ClassId classId) {
            for (Kit kit : values()) {
                if (kit.classId.equals(classId)) {
                    return kit;
                }
            }
            return null;
        }
    }

    private static final class KitGuiHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private static final class ShopGuiHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private static final class TeamGuiHolder implements InventoryHolder {
        private final UUID viewerId;
        private final UUID gameId;
        private long revision;

        private TeamGuiHolder(
                UUID viewerId,
                UUID gameId,
                long revision
        ) {
            this.viewerId = Objects.requireNonNull(
                    viewerId, "viewerId");
            this.gameId = gameId;
            this.revision = revision;
        }

        private UUID viewerId() {
            return viewerId;
        }

        private UUID gameId() {
            return gameId;
        }

        private long revision() {
            return revision;
        }

        private void revision(long revision) {
            this.revision = revision;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private static final class MapVoteGuiHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private static final class CosmeticsGuiHolder implements InventoryHolder {
        private final CosmeticCategory category;

        private CosmeticsGuiHolder(CosmeticCategory category) {
            this.category = category;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private static final class StatsGuiHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private static final class BossLootGuiHolder implements InventoryHolder {
        private final BossLootScreen screen;

        private BossLootGuiHolder(BossLootScreen screen) {
            this.screen = screen;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private static final class PreferencesKitGuiHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private static final class PreferencesLayoutHolder implements InventoryHolder {
        private final ClassId classId;

        private PreferencesLayoutHolder(ClassId classId) {
            this.classId = classId;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
