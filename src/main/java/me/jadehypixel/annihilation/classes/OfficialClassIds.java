package me.jadehypixel.annihilation.classes;

import java.util.List;

/**
 * Canonical IDs for the 40 classes in the official Shotbow class category.
 */
public final class OfficialClassIds {
    public static final ClassId ACROBAT = ClassId.of("acrobat");
    public static final ClassId ALCHEMIST = ClassId.of("alchemist");
    public static final ClassId ARCHER = ClassId.of("archer");
    public static final ClassId ASSASSIN = ClassId.of("assassin");
    public static final ClassId BARD = ClassId.of("bard");
    public static final ClassId BERSERKER = ClassId.of("berserker");
    public static final ClassId BLOODMAGE = ClassId.of("bloodmage");
    public static final ClassId BUILDER = ClassId.of("builder");
    public static final ClassId CIVILIAN = ClassId.of("civilian");
    public static final ClassId DASHER = ClassId.of("dasher");
    public static final ClassId DEFENDER = ClassId.of("defender");
    public static final ClassId ENCHANTER = ClassId.of("enchanter");
    public static final ClassId ENGINEER = ClassId.of("engineer");
    public static final ClassId FARMER = ClassId.of("farmer");
    public static final ClassId HANDYMAN = ClassId.of("handyman");
    public static final ClassId HEALER = ClassId.of("healer");
    public static final ClassId HUNTER = ClassId.of("hunter");
    public static final ClassId IMMOBILIZER = ClassId.of("immobilizer");
    public static final ClassId LUMBERJACK = ClassId.of("lumberjack");
    public static final ClassId MERCENARY = ClassId.of("mercenary");
    public static final ClassId MINER = ClassId.of("miner");
    public static final ClassId NEPTUNE = ClassId.of("neptune");
    public static final ClassId NINJA = ClassId.of("ninja");
    public static final ClassId PYRO = ClassId.of("pyro");
    public static final ClassId RIFT_WALKER = ClassId.of("rift_walker");
    public static final ClassId ROBIN_HOOD = ClassId.of("robin_hood");
    public static final ClassId SCORPIO = ClassId.of("scorpio");
    public static final ClassId SCOUT = ClassId.of("scout");
    public static final ClassId SNIPER = ClassId.of("sniper");
    public static final ClassId SPIDER = ClassId.of("spider");
    public static final ClassId SPY = ClassId.of("spy");
    public static final ClassId SUCCUBUS = ClassId.of("succubus");
    public static final ClassId SWAPPER = ClassId.of("swapper");
    public static final ClassId TANK = ClassId.of("tank");
    public static final ClassId THOR = ClassId.of("thor");
    public static final ClassId TINKERER = ClassId.of("tinkerer");
    public static final ClassId TRANSPORTER = ClassId.of("transporter");
    public static final ClassId VAMPIRE = ClassId.of("vampire");
    public static final ClassId WARRIOR = ClassId.of("warrior");
    public static final ClassId WIZARD = ClassId.of("wizard");

    public static final List<ClassId> ALL = List.of(
            ACROBAT, ALCHEMIST, ARCHER, ASSASSIN, BARD, BERSERKER, BLOODMAGE, BUILDER,
            CIVILIAN, DASHER, DEFENDER, ENCHANTER, ENGINEER, FARMER, HANDYMAN, HEALER,
            HUNTER, IMMOBILIZER, LUMBERJACK, MERCENARY, MINER, NEPTUNE, NINJA, PYRO,
            RIFT_WALKER, ROBIN_HOOD, SCORPIO, SCOUT, SNIPER, SPIDER, SPY, SUCCUBUS,
            SWAPPER, TANK, THOR, TINKERER, TRANSPORTER, VAMPIRE, WARRIOR, WIZARD
    );

    private OfficialClassIds() {
    }
}
