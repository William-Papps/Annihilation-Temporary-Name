package me.jadehypixel.annihilation.config;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfigService;
import me.jadehypixel.annihilation.classes.config.SnapshotClassConfigurationSource;
import me.jadehypixel.annihilation.classes.impl.acrobat.AcrobatSettings;
import me.jadehypixel.annihilation.classes.impl.alchemist.AlchemistSettings;
import me.jadehypixel.annihilation.classes.impl.archer.ArcherSettings;
import me.jadehypixel.annihilation.classes.impl.assassin.AssassinSettings;
import me.jadehypixel.annihilation.classes.impl.bard.BardSettings;
import me.jadehypixel.annihilation.classes.impl.berserker.BerserkerSettings;
import me.jadehypixel.annihilation.classes.impl.bloodmage.BloodmageSettings;
import me.jadehypixel.annihilation.classes.impl.builder.BuilderSettings;
import me.jadehypixel.annihilation.classes.impl.dasher.DasherSettings;
import me.jadehypixel.annihilation.classes.impl.defender.DefenderSettings;
import me.jadehypixel.annihilation.classes.impl.enchanter.EnchanterSettings;
import me.jadehypixel.annihilation.classes.impl.engineer.EngineerSettings;
import me.jadehypixel.annihilation.classes.impl.farmer.FarmerSettings;
import me.jadehypixel.annihilation.classes.impl.handyman.HandymanSettings;
import me.jadehypixel.annihilation.classes.impl.healer.HealerSettings;
import me.jadehypixel.annihilation.classes.impl.hunter.HunterSettings;
import me.jadehypixel.annihilation.classes.impl.immobilizer.ImmobilizerSettings;
import me.jadehypixel.annihilation.classes.impl.lumberjack.LumberjackSettings;
import me.jadehypixel.annihilation.classes.impl.mercenary.MercenarySettings;
import me.jadehypixel.annihilation.classes.impl.miner.MinerSettings;
import me.jadehypixel.annihilation.classes.impl.neptune.NeptuneSettings;
import me.jadehypixel.annihilation.classes.impl.ninja.NinjaSettings;
import me.jadehypixel.annihilation.classes.impl.pyro.PyroSettings;
import me.jadehypixel.annihilation.classes.impl.riftwalker.RiftWalkerSettings;
import me.jadehypixel.annihilation.classes.impl.robinhood.RobinHoodSettings;
import me.jadehypixel.annihilation.classes.impl.scorpio.ScorpioSettings;
import me.jadehypixel.annihilation.classes.impl.scout.ScoutSettings;
import me.jadehypixel.annihilation.classes.impl.sniper.SniperSettings;
import me.jadehypixel.annihilation.classes.impl.spider.SpiderSettings;
import me.jadehypixel.annihilation.classes.impl.spy.SpySettings;
import me.jadehypixel.annihilation.classes.impl.succubus.SuccubusSettings;
import me.jadehypixel.annihilation.classes.impl.swapper.SwapperSettings;
import me.jadehypixel.annihilation.classes.impl.tank.TankSettings;
import me.jadehypixel.annihilation.classes.impl.thor.ThorSettings;
import me.jadehypixel.annihilation.classes.impl.tinkerer.TinkererSettings;
import me.jadehypixel.annihilation.classes.impl.transporter.TransporterSettings;
import me.jadehypixel.annihilation.classes.impl.vampire.VampireSettings;
import me.jadehypixel.annihilation.classes.impl.warrior.WarriorSettings;
import me.jadehypixel.annihilation.classes.impl.wizard.WizardSettings;

import java.util.List;
import java.util.function.Consumer;

/** Reuses every class's typed settings constructor as the authoritative mechanic validator. */
final class ClassSettingsConfigurationValidator implements ConfigurationValidator {
    @Override
    public void validate(ConfigurationSnapshot candidate, List<ConfigurationProblem> problems) {
        ClassConfigService configs = new ClassConfigService(new SnapshotClassConfigurationSource(candidate));
        validate(OfficialClassIds.ACROBAT, configs, config -> AcrobatSettings.from(config), problems);
        validate(OfficialClassIds.ALCHEMIST, configs, config -> AlchemistSettings.from(config), problems);
        validate(OfficialClassIds.ARCHER, configs, config -> ArcherSettings.from(config), problems);
        validate(OfficialClassIds.ASSASSIN, configs, config -> AssassinSettings.from(config), problems);
        validate(OfficialClassIds.BARD, configs, config -> BardSettings.from(config), problems);
        validate(OfficialClassIds.BERSERKER, configs, config -> BerserkerSettings.from(config), problems);
        validate(OfficialClassIds.BLOODMAGE, configs, config -> BloodmageSettings.from(config), problems);
        validate(OfficialClassIds.BUILDER, configs, config -> BuilderSettings.from(config), problems);
        validate(OfficialClassIds.DASHER, configs, config -> DasherSettings.from(config), problems);
        validate(OfficialClassIds.DEFENDER, configs, config -> DefenderSettings.from(config), problems);
        validate(OfficialClassIds.ENCHANTER, configs, config -> EnchanterSettings.from(config), problems);
        validate(OfficialClassIds.ENGINEER, configs, config -> EngineerSettings.from(config), problems);
        validate(OfficialClassIds.FARMER, configs, config -> FarmerSettings.from(config), problems);
        validate(OfficialClassIds.HANDYMAN, configs, config -> HandymanSettings.from(config), problems);
        validate(OfficialClassIds.HEALER, configs, config -> HealerSettings.from(config), problems);
        validate(OfficialClassIds.HUNTER, configs, config -> HunterSettings.from(config), problems);
        validate(OfficialClassIds.IMMOBILIZER, configs, config -> ImmobilizerSettings.from(config), problems);
        validate(OfficialClassIds.LUMBERJACK, configs, config -> LumberjackSettings.from(config), problems);
        validate(OfficialClassIds.MERCENARY, configs, config -> MercenarySettings.from(config), problems);
        validate(OfficialClassIds.MINER, configs, config -> MinerSettings.from(config), problems);
        validate(OfficialClassIds.NEPTUNE, configs, config -> NeptuneSettings.from(config), problems);
        validate(OfficialClassIds.NINJA, configs, config -> NinjaSettings.from(config), problems);
        validate(OfficialClassIds.PYRO, configs, config -> PyroSettings.from(config), problems);
        validate(OfficialClassIds.RIFT_WALKER, configs, config -> RiftWalkerSettings.from(config), problems);
        validate(OfficialClassIds.ROBIN_HOOD, configs, config -> RobinHoodSettings.from(config), problems);
        validate(OfficialClassIds.SCORPIO, configs, config -> ScorpioSettings.from(config), problems);
        validate(OfficialClassIds.SCOUT, configs, config -> ScoutSettings.from(config), problems);
        validate(OfficialClassIds.SNIPER, configs, config -> SniperSettings.from(config), problems);
        validate(OfficialClassIds.SPIDER, configs, config -> SpiderSettings.from(config), problems);
        validate(OfficialClassIds.SPY, configs, config -> SpySettings.from(config), problems);
        validate(OfficialClassIds.SUCCUBUS, configs, config -> SuccubusSettings.from(config), problems);
        validate(OfficialClassIds.SWAPPER, configs, config -> SwapperSettings.from(config), problems);
        validate(OfficialClassIds.TANK, configs, config -> TankSettings.from(config), problems);
        validate(OfficialClassIds.THOR, configs, config -> ThorSettings.from(config), problems);
        validate(OfficialClassIds.TINKERER, configs, config -> TinkererSettings.from(config), problems);
        validate(OfficialClassIds.TRANSPORTER, configs, config -> TransporterSettings.from(config), problems);
        validate(OfficialClassIds.VAMPIRE, configs, config -> VampireSettings.from(config), problems);
        validate(OfficialClassIds.WARRIOR, configs, config -> WarriorSettings.from(config), problems);
        validate(OfficialClassIds.WIZARD, configs, config -> WizardSettings.from(config), problems);
    }

    private static void validate(
            ClassId classId,
            ClassConfigService configs,
            Consumer<me.jadehypixel.annihilation.classes.config.ClassConfig> loader,
            List<ConfigurationProblem> problems) {
        try {
            loader.accept(configs.forClass(classId));
        } catch (IllegalArgumentException exception) {
            problems.add(ConfigurationProblem.error(
                    "classes/" + classId.value() + ".yml", "mechanics", exception.getMessage()));
        }
    }
}
