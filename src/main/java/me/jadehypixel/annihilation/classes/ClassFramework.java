package me.jadehypixel.annihilation.classes;

import me.jadehypixel.annihilation.classes.config.BukkitConfigurationSource;
import me.jadehypixel.annihilation.classes.config.ClassConfigService;
import me.jadehypixel.annihilation.classes.config.ConfigurationSource;
import me.jadehypixel.annihilation.classes.command.ClassCommandContributor;
import me.jadehypixel.annihilation.classes.cooldown.CooldownService;
import me.jadehypixel.annihilation.classes.cooldown.CooldownDisplay;
import me.jadehypixel.annihilation.classes.event.ActiveClassGuard;
import me.jadehypixel.annihilation.classes.event.ClassItemPolicyListener;
import me.jadehypixel.annihilation.classes.event.HeldClassItemDisplay;
import me.jadehypixel.annihilation.combat.BlockingItemService;
import me.jadehypixel.annihilation.combat.CombatService;
import me.jadehypixel.annihilation.combat.FireEffectService;
import me.jadehypixel.annihilation.combat.PaperCombatService;
import me.jadehypixel.annihilation.classes.item.BukkitLoadoutApplicator;
import me.jadehypixel.annihilation.classes.item.ClassItemFactory;
import me.jadehypixel.annihilation.classes.item.ClassItemTagger;
import me.jadehypixel.annihilation.classes.item.ClassItemReturnService;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.menu.ClassMenuService;
import me.jadehypixel.annihilation.classes.menu.PaperClassMenuService;
import me.jadehypixel.annihilation.classes.random.ChanceRoller;
import me.jadehypixel.annihilation.classes.random.ThreadLocalClassRandom;
import me.jadehypixel.annihilation.classes.scheduler.ClassScheduler;
import me.jadehypixel.annihilation.classes.scheduler.PaperClassScheduler;
import me.jadehypixel.annihilation.classes.unlock.ClassAccessProvider;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;
import me.jadehypixel.annihilation.game.GamePhaseState;
import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.FreshSpawnService;
import me.jadehypixel.annihilation.game.NexusCompassService;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.nexus.NexusDamageContributor;
import me.jadehypixel.annihilation.nexus.NexusDamageService;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.movement.MovementStatusService;
import me.jadehypixel.annihilation.movement.MovementImmunityListener;
import me.jadehypixel.annihilation.movement.MovementImmunityService;
import me.jadehypixel.annihilation.movement.MovementLockService;
import me.jadehypixel.annihilation.movement.MovementLockListener;
import me.jadehypixel.annihilation.movement.FallDamageImmunityListener;
import me.jadehypixel.annihilation.movement.FallDamageImmunityService;
import me.jadehypixel.annihilation.resource.OreRewardContributor;
import me.jadehypixel.annihilation.resource.OreRewardService;
import me.jadehypixel.annihilation.resource.LogRewardContributor;
import me.jadehypixel.annihilation.resource.LogRewardService;
import me.jadehypixel.annihilation.resource.ResourceRegenerationAware;
import me.jadehypixel.annihilation.resource.ResourceExperienceContributor;
import me.jadehypixel.annihilation.resource.ResourceExperienceService;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.region.RegionService;
import me.jadehypixel.annihilation.team.TeamService;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Plugin-owned aggregate for the incremental class framework.
 */
public final class ClassFramework implements ClassEnvironment {
    private final Plugin plugin;
    private final ClassRegistry registry;
    private final PlayerClassService players;
    private final CooldownService cooldowns;
    private final CooldownDisplay cooldownDisplay;
    private final ClassConfigService configs;
    private final ClassItemTagger itemTagger;
    private final ClassItemFactory itemFactory;
    private final BukkitLoadoutApplicator loadouts;
    private final ClassMenuService menus;
    private final ActiveClassGuard activeClassGuard;
    private final ClassScheduler scheduler;
    private final ChanceRoller random;
    private final GamePhaseState phases;
    private Function<UUID, Optional<GamePhase>> phaseResolver;
    private final NexusCompassService nexusCompass;
    private final OreRewardService oreRewards;
    private final LogRewardService logRewards;
    private final ResourceExperienceService resourceExperience;
    private final NexusDamageService nexusDamage;
    private final NexusHealthService nexuses;
    private final AnnihilationXpService xp;
    private final TeamService teams;
    private final RegionService regions;
    private final MovementStatusService movementStatuses;
    private final MovementImmunityService movementImmunities;
    private final MovementLockService movementLocks;
    private final FallDamageImmunityService fallDamageImmunities;
    private final FreshSpawnService freshSpawns;
    private final CombatService combat;
    private final FireEffectService fires;
    private HeldClassItemDisplay heldClassItems;
    private ClassItemReturnService itemReturns;
    private Function<Location, String> gameInstanceIdResolver;

    private ClassFramework(
            Plugin plugin,
            ClassRegistry registry,
            PlayerClassService players,
            CooldownService cooldowns,
            CooldownDisplay cooldownDisplay,
            ClassConfigService configs,
            ClassItemTagger itemTagger,
            ClassItemFactory itemFactory,
            BukkitLoadoutApplicator loadouts,
            ClassMenuService menus,
            ActiveClassGuard activeClassGuard,
            ClassScheduler scheduler,
            ChanceRoller random,
            GamePhaseState phases,
            NexusCompassService nexusCompass,
            OreRewardService oreRewards,
            LogRewardService logRewards,
            ResourceExperienceService resourceExperience,
            NexusDamageService nexusDamage,
            NexusHealthService nexuses,
            AnnihilationXpService xp,
            TeamService teams,
            RegionService regions,
            MovementStatusService movementStatuses,
            MovementImmunityService movementImmunities,
            MovementLockService movementLocks,
            FallDamageImmunityService fallDamageImmunities,
            FreshSpawnService freshSpawns,
            CombatService combat,
            FireEffectService fires
    ) {
        this.plugin = plugin;
        this.registry = registry;
        this.players = players;
        this.cooldowns = cooldowns;
        this.cooldownDisplay = cooldownDisplay;
        this.configs = configs;
        this.itemTagger = itemTagger;
        this.itemFactory = itemFactory;
        this.loadouts = loadouts;
        this.menus = menus;
        this.activeClassGuard = activeClassGuard;
        this.scheduler = scheduler;
        this.random = random;
        this.phases = phases;
        this.phaseResolver = ignored -> phases.current();
        this.nexusCompass = nexusCompass;
        this.oreRewards = oreRewards;
        this.logRewards = logRewards;
        this.resourceExperience = resourceExperience;
        this.nexusDamage = nexusDamage;
        this.nexuses = nexuses;
        this.xp = xp;
        this.teams = teams;
        this.regions = regions;
        this.movementStatuses = movementStatuses;
        this.movementImmunities = movementImmunities;
        this.movementLocks = movementLocks;
        this.fallDamageImmunities = fallDamageImmunities;
        this.freshSpawns = freshSpawns;
        this.combat = combat;
        this.fires = fires;
        this.itemReturns = (ownerId, item, sourceId, matchId) -> {
            Player owner = plugin.getServer().getPlayer(ownerId);
            if (owner == null) {
                return;
            }
            owner.getInventory().addItem(item).values().forEach(leftover ->
                    owner.getWorld().dropItemNaturally(
                            owner.getLocation(), leftover));
        };
        this.gameInstanceIdResolver = location ->
                Objects.requireNonNull(location.getWorld(), "location.world")
                        .getName();
    }

    public static ClassFramework create(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry
    ) {
        return create(
                plugin,
                configuration,
                registry,
                ClassAccessProvider.unrestricted(),
                NexusTargetProvider.empty());
    }

    public static ClassFramework create(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider
    ) {
        return create(plugin, configuration, registry, accessProvider, NexusTargetProvider.empty());
    }

    public static ClassFramework create(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider
    ) {
        return create(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                new PaperClassMenuService(),
                TeamService.empty(),
                AnnihilationXpService.none(),
                NexusHealthService.empty());
    }

    public static ClassFramework createWithTeams(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            TeamService teams
    ) {
        return create(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                new PaperClassMenuService(),
                teams,
                AnnihilationXpService.none(),
                NexusHealthService.empty());
    }

    public static ClassFramework createWithTeamsAndXp(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            TeamService teams,
            AnnihilationXpService xp
    ) {
        return create(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                new PaperClassMenuService(),
                teams,
                xp,
                NexusHealthService.empty());
    }

    public static ClassFramework createWithGameServices(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            TeamService teams,
            AnnihilationXpService xp,
            NexusHealthService nexuses
    ) {
        return create(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                new PaperClassMenuService(),
                teams,
                xp,
                nexuses);
    }

    public static ClassFramework createWithGameServices(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            TeamService teams,
            AnnihilationXpService xp,
            NexusHealthService nexuses,
            MovementStatusService movementStatuses,
            RegionService regions
    ) {
        return bootstrap(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                new PaperClassMenuService(),
                teams,
                xp,
                nexuses,
                movementStatuses,
                new PaperCombatService(),
                regions);
    }

    /** Bootstraps class settings from an immutable modular-configuration source. */
    public static ClassFramework createWithGameServices(
            Plugin plugin,
            ConfigurationSource configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            TeamService teams,
            AnnihilationXpService xp,
            NexusHealthService nexuses,
            MovementStatusService movementStatuses,
            RegionService regions
    ) {
        return bootstrap(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                new PaperClassMenuService(),
                teams,
                xp,
                nexuses,
                movementStatuses,
                new PaperCombatService(),
                regions);
    }

    public static ClassFramework createWithGameServices(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            TeamService teams,
            AnnihilationXpService xp,
            NexusHealthService nexuses,
            MovementStatusService movementStatuses
    ) {
        return create(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                new PaperClassMenuService(),
                teams,
                xp,
                nexuses,
                movementStatuses);
    }

    public static ClassFramework create(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            ClassMenuService menus,
            TeamService teams,
            CombatService combat
    ) {
        return create(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                menus,
                teams,
                AnnihilationXpService.none(),
                NexusHealthService.empty(),
                MovementStatusService.none(),
                combat);
    }

    public static ClassFramework create(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            ClassMenuService menus,
            TeamService teams,
            AnnihilationXpService xp,
            NexusHealthService nexuses,
            MovementStatusService movementStatuses,
            CombatService combat
    ) {
        return bootstrap(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                menus,
                teams,
                xp,
                nexuses,
                movementStatuses,
                combat);
    }

    public static ClassFramework create(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            ClassMenuService menus
    ) {
        return create(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                menus,
                TeamService.empty(),
                AnnihilationXpService.none(),
                NexusHealthService.empty());
    }

    public static ClassFramework create(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            ClassMenuService menus,
            TeamService teams
    ) {
        return create(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                menus,
                teams,
                AnnihilationXpService.none(),
                NexusHealthService.empty());
    }

    public static ClassFramework create(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            ClassMenuService menus,
            TeamService teams,
            AnnihilationXpService xp
    ) {
        return create(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                menus,
                teams,
                xp,
                NexusHealthService.empty());
    }

    public static ClassFramework create(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            ClassMenuService menus,
            TeamService teams,
            AnnihilationXpService xp,
            NexusHealthService nexuses
    ) {
        return create(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                menus,
                teams,
                xp,
                nexuses,
                MovementStatusService.none());
    }

    public static ClassFramework create(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            ClassMenuService menus,
            TeamService teams,
            AnnihilationXpService xp,
            NexusHealthService nexuses,
            MovementStatusService movementStatuses
    ) {
        return bootstrap(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                menus,
                teams,
                xp,
                nexuses,
                movementStatuses,
                new PaperCombatService());
    }

    private static ClassFramework bootstrap(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            ClassMenuService menus,
            TeamService teams,
            AnnihilationXpService xp,
            NexusHealthService nexuses,
            MovementStatusService movementStatuses,
            CombatService combat
    ) {
        return bootstrap(
                plugin,
                configuration,
                registry,
                accessProvider,
                nexusTargetProvider,
                menus,
                teams,
                xp,
                nexuses,
                movementStatuses,
                combat,
                RegionService.unrestricted());
    }

    private static ClassFramework bootstrap(
            Plugin plugin,
            ConfigurationSection configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            ClassMenuService menus,
            TeamService teams,
            AnnihilationXpService xp,
            NexusHealthService nexuses,
            MovementStatusService movementStatuses,
            CombatService combat,
            RegionService regions
    ) {
        return bootstrap(
                plugin,
                new BukkitConfigurationSource(Objects.requireNonNull(configuration, "configuration")),
                registry,
                accessProvider,
                nexusTargetProvider,
                menus,
                teams,
                xp,
                nexuses,
                movementStatuses,
                combat,
                regions);
    }

    private static ClassFramework bootstrap(
            Plugin plugin,
            ConfigurationSource configuration,
            ClassRegistry registry,
            ClassAccessProvider accessProvider,
            NexusTargetProvider nexusTargetProvider,
            ClassMenuService menus,
            TeamService teams,
            AnnihilationXpService xp,
            NexusHealthService nexuses,
            MovementStatusService movementStatuses,
            CombatService combat,
            RegionService regions
    ) {
        Plugin checkedPlugin = Objects.requireNonNull(plugin, "plugin");
        ClassRegistry checkedRegistry = Objects.requireNonNull(registry, "registry");
        if (!checkedRegistry.isFrozen()) {
            throw new IllegalArgumentException("Class registry must be frozen before bootstrap");
        }
        PlayerClassService players = new PlayerClassService(
                checkedRegistry,
                OfficialClassIds.CIVILIAN,
                Objects.requireNonNull(accessProvider, "accessProvider"));
        ClassItemTagger itemTagger = new ClassItemTagger(checkedPlugin);
        BlockingItemService blockingItems = new BlockingItemService(checkedPlugin, itemTagger);
        ClassItemFactory itemFactory = new ClassItemFactory(itemTagger, blockingItems::decorate);
        NexusCompassService nexusCompass = new NexusCompassService(
                itemTagger, Objects.requireNonNull(nexusTargetProvider, "nexusTargetProvider"));
        OreRewardService oreRewards = new OreRewardService(players);
        LogRewardService logRewards = new LogRewardService(players);
        ResourceExperienceService resourceExperience = new ResourceExperienceService();
        FireEffectService fires = new FireEffectService();
        MovementImmunityService movementImmunities = new MovementImmunityService();
        MovementLockService movementLocks = new MovementLockService();
        FallDamageImmunityService fallDamageImmunities = new FallDamageImmunityService();
        FreshSpawnService freshSpawns = new FreshSpawnService();
        MovementStatusService suppliedStatuses = Objects.requireNonNull(
                movementStatuses, "movementStatuses");
        MovementStatusService combinedStatuses = new MovementStatusService() {
            @Override
            public boolean isImmobilized(java.util.UUID playerId) {
                return suppliedStatuses.isImmobilized(playerId)
                        || movementLocks.isLocked(playerId);
            }

            @Override
            public boolean isMovementImmune(java.util.UUID playerId) {
                return suppliedStatuses.isMovementImmune(playerId)
                        || movementImmunities.isImmune(playerId);
            }
        };
        NexusDamageService nexusDamage = new NexusDamageService(players);
        ClassFramework framework = new ClassFramework(
                checkedPlugin,
                checkedRegistry,
                players,
                new CooldownService(),
                new CooldownDisplay(),
                new ClassConfigService(Objects.requireNonNull(configuration, "configuration")),
                itemTagger,
                itemFactory,
                new BukkitLoadoutApplicator(itemFactory),
                Objects.requireNonNull(menus, "menus"),
                new ActiveClassGuard(players),
                new PaperClassScheduler(checkedPlugin),
                new ChanceRoller(new ThreadLocalClassRandom()),
                new GamePhaseState(),
                nexusCompass,
                oreRewards,
                logRewards,
                resourceExperience,
                nexusDamage,
                Objects.requireNonNull(nexuses, "nexuses"),
                Objects.requireNonNull(xp, "xp"),
                Objects.requireNonNull(teams, "teams"),
                Objects.requireNonNull(regions, "regions"),
                combinedStatuses,
                movementImmunities,
                movementLocks,
                fallDamageImmunities,
                freshSpawns,
                Objects.requireNonNull(combat, "combat"),
                fires
        );
        checkedRegistry.all().forEach(annihilationClass -> {
            if (annihilationClass instanceof OreRewardContributor contributor) {
                oreRewards.register(
                        annihilationClass.metadata().id(),
                        contributor.createOreRewardHandler(framework));
            }
            if (annihilationClass instanceof LogRewardContributor contributor) {
                logRewards.register(
                        annihilationClass.metadata().id(),
                        contributor.createLogRewardHandler(framework));
            }
            if (annihilationClass instanceof ResourceExperienceContributor contributor) {
                resourceExperience.register(
                        annihilationClass.metadata().id(),
                        contributor.createResourceExperienceModifier(framework));
            }
            if (annihilationClass instanceof NexusDamageContributor contributor) {
                nexusDamage.register(
                        annihilationClass.metadata().id(),
                        contributor.createNexusDamageHandler(framework));
            }
        });
        checkedPlugin.getServer().getPluginManager().registerEvents(
                new ClassItemPolicyListener(checkedRegistry, itemTagger), checkedPlugin);
        HeldClassItemDisplay heldClassItems = new HeldClassItemDisplay(
                checkedPlugin, checkedRegistry, players, itemTagger,
                framework.cooldowns());
        framework.heldClassItems = heldClassItems;
        checkedPlugin.getServer().getPluginManager().registerEvents(
                heldClassItems, checkedPlugin);
        checkedPlugin.getServer().getPluginManager().registerEvents(blockingItems, checkedPlugin);
        checkedPlugin.getServer().getPluginManager().registerEvents(fires, checkedPlugin);
        checkedPlugin.getServer().getPluginManager().registerEvents(
                new MovementImmunityListener(combinedStatuses), checkedPlugin);
        checkedPlugin.getServer().getPluginManager().registerEvents(
                new MovementLockListener(combinedStatuses), checkedPlugin);
        checkedPlugin.getServer().getPluginManager().registerEvents(
                new FallDamageImmunityListener(fallDamageImmunities), checkedPlugin);
        checkedPlugin.getServer().getPluginManager().registerEvents(nexusCompass, checkedPlugin);
        checkedPlugin.getServer().getPluginManager().registerEvents(
                resourceExperience, checkedPlugin);
        checkedRegistry.all().stream()
                .flatMap(annihilationClass -> annihilationClass.listeners(framework).stream())
                .forEach(listener -> checkedPlugin.getServer().getPluginManager()
                        .registerEvents(listener, checkedPlugin));
        return framework;
    }

    public ClassRegistry registry() {
        return registry;
    }

    public void configureHeldItemEligibility(
            Predicate<Player> eligibility
    ) {
        heldClassItems.configureEligibility(eligibility);
    }

    public void configureItemReturns(
            ClassItemReturnService itemReturns
    ) {
        this.itemReturns = Objects.requireNonNull(
                itemReturns, "itemReturns");
    }

    public void configureGameInstanceIds(
            Function<Location, String> resolver
    ) {
        gameInstanceIdResolver = Objects.requireNonNull(
                resolver, "resolver");
    }

    @Override
    public String gameInstanceId(Location location) {
        return gameInstanceIdResolver.apply(
                Objects.requireNonNull(location, "location"));
    }

    @Override
    public Plugin plugin() {
        return plugin;
    }

    public PlayerClassService players() {
        return players;
    }

    public CooldownService cooldowns() {
        return cooldowns;
    }

    public CooldownDisplay cooldownDisplay() {
        return cooldownDisplay;
    }

    public ClassConfigService configs() {
        return configs;
    }

    public ClassItemTagger itemTagger() {
        return itemTagger;
    }

    public ClassItemFactory itemFactory() {
        return itemFactory;
    }

    @Override
    public ClassItemReturnService itemReturns() {
        return itemReturns;
    }

    public BukkitLoadoutApplicator loadouts() {
        return loadouts;
    }

    @Override
    public ClassMenuService menus() {
        return menus;
    }

    public ActiveClassGuard activeClassGuard() {
        return activeClassGuard;
    }

    public ClassScheduler scheduler() {
        return scheduler;
    }

    public ChanceRoller random() {
        return random;
    }

    public GamePhaseState phases() {
        return phases;
    }

    @Override
    public Optional<GamePhase> phase(UUID playerId) {
        return phaseResolver.apply(Objects.requireNonNull(
                playerId, "playerId"));
    }

    public void configurePhaseResolver(
            Function<UUID, Optional<GamePhase>> resolver
    ) {
        phaseResolver = Objects.requireNonNull(resolver, "resolver");
    }

    public NexusCompassService nexusCompass() {
        return nexusCompass;
    }

    @Override
    public OreRewardService oreRewards() {
        return oreRewards;
    }

    @Override
    public LogRewardService logRewards() {
        return logRewards;
    }

    @Override
    public ResourceExperienceService resourceExperience() {
        return resourceExperience;
    }

    @Override
    public NexusDamageService nexusDamage() {
        return nexusDamage;
    }

    @Override
    public NexusHealthService nexuses() {
        return nexuses;
    }

    @Override
    public AnnihilationXpService xp() {
        return xp;
    }

    @Override
    public TeamService teams() {
        return teams;
    }

    @Override
    public RegionService regions() {
        return regions;
    }

    @Override
    public MovementStatusService movementStatuses() {
        return movementStatuses;
    }

    @Override
    public MovementImmunityService movementImmunities() {
        return movementImmunities;
    }

    @Override
    public MovementLockService movementLocks() {
        return movementLocks;
    }

    @Override
    public FallDamageImmunityService fallDamageImmunities() {
        return fallDamageImmunities;
    }

    @Override
    public FreshSpawnService freshSpawns() {
        return freshSpawns;
    }

    @Override
    public CombatService combat() {
        return combat;
    }

    @Override
    public FireEffectService fires() {
        return fires;
    }

    /** Delegates a command to the class that explicitly owns it. */
    public boolean dispatchClassCommand(Player player, String commandName, String[] arguments) {
        Objects.requireNonNull(player, "player");
        String checkedName = Objects.requireNonNull(commandName, "commandName")
                .trim().toLowerCase(java.util.Locale.ROOT);
        String[] checkedArguments = Objects.requireNonNull(arguments, "arguments").clone();
        for (AnnihilationClass annihilationClass : registry.all()) {
            if (annihilationClass instanceof ClassCommandContributor contributor
                    && contributor.classCommands().contains(checkedName)
                    && contributor.handleClassCommand(
                            player, checkedName, checkedArguments)) {
                return true;
            }
        }
        return false;
    }

    /** Lets persistent class objects reconcile themselves before a map resource reappears. */
    public void onResourceRegeneration(Location location) {
        Location checkedLocation = Objects.requireNonNull(location, "location")
                .toBlockLocation();
        registry.all().forEach(annihilationClass -> {
            if (annihilationClass instanceof ResourceRegenerationAware aware) {
                aware.onResourceRegeneration(checkedLocation);
            }
        });
    }

    public void shutdown() {
        players.deactivateAll(UnequipReason.PLUGIN_DISABLE);
        registry.all().forEach(AnnihilationClass::onRoundEnd);
        fires.clear();
        movementImmunities.clear();
        movementLocks.clear();
        fallDamageImmunities.clear();
        freshSpawns.clear();
        resourceExperience.clear();
        phases.endRound();
    }

    public void endRound() {
        players.deactivateAll(UnequipReason.ROUND_END);
        registry.all().forEach(AnnihilationClass::onRoundEnd);
        fires.clear();
        movementImmunities.clear();
        movementLocks.clear();
        fallDamageImmunities.clear();
        freshSpawns.clear();
        resourceExperience.clear();
        phases.endRound();
    }
}
