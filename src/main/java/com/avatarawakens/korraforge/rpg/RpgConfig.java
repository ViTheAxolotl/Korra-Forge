package com.avatarawakens.korraforge.rpg;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The RPG settings, ported from the Avatar Awakens build of ProjectKorraRPG's RPG_config.yml.
 * Saved as config/korraforge-rpg.toml. Defaults match that RPG_config.yml.
 */
public final class RpgConfig {
    public static final ForgeConfigSpec SPEC;

    // Avatar
    public static final ForgeConfigSpec.BooleanValue AVATAR_ENABLED;
    public static final ForgeConfigSpec.BooleanValue AVATAR_STATE_ON_FINAL_BLOW;
    public static final ForgeConfigSpec.BooleanValue AVATAR_AUTO_CYCLE;
    public static final ForgeConfigSpec.LongValue AVATAR_CYCLE_INTERVAL;

    // Element assignment
    public static final ForgeConfigSpec.BooleanValue ASSIGN_ENABLED;
    public static final Map<String, ForgeConfigSpec.DoubleValue> ELEMENT_CHANCES = new LinkedHashMap<>();
    public static final ForgeConfigSpec.BooleanValue SUB_ASSIGN_ENABLED;
    public static final Map<String, ForgeConfigSpec.DoubleValue> SUB_CHANCES = new LinkedHashMap<>();

    // Leveling
    public static final ForgeConfigSpec.BooleanValue LEVELING_ENABLED;
    public static final ForgeConfigSpec.LongValue XP_PER_COMPLETION;
    public static final ForgeConfigSpec.LongValue XP_BASE;
    public static final ForgeConfigSpec.LongValue XP_INCREASE;
    public static final ForgeConfigSpec.IntValue MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue BASE_MOVES;
    public static final ForgeConfigSpec.IntValue MOVES_PER_LEVEL;
    public static final ForgeConfigSpec.LongValue XP_COOLDOWN_MS;
    public static final ForgeConfigSpec.BooleanValue ACTION_BAR;
    public static final ForgeConfigSpec.BooleanValue BROADCAST_LEVEL_UP;
    /** Attribute name -> {per level, limit}. */
    public static final Map<String, ForgeConfigSpec.DoubleValue[]> SCALING = new LinkedHashMap<>();
    public static final Map<String, ForgeConfigSpec.ConfigValue<List<? extends String>>> ORDER = new LinkedHashMap<>();
    /** The built-in unlock order. Moves added in an update that an older config file doesn't list are slotted in from here. */
    public static final Map<String, List<String>> DEFAULT_ORDER = new LinkedHashMap<>();

    // Menu
    public static final ForgeConfigSpec.BooleanValue MENU_ENABLED;
    public static final ForgeConfigSpec.BooleanValue MENU_SWAP_KEY;
    public static final ForgeConfigSpec.BooleanValue MENU_TOGGLE_WITH_SHIFT;
    public static final ForgeConfigSpec.ConfigValue<String> MENU_KEY_NAME;
    public static final ForgeConfigSpec.BooleanValue MENU_BOARD_HINTS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("The Avatar: one player at a time who can bend every element.").push("Avatar");
        AVATAR_ENABLED = b.comment("Turn the avatar system on. While it's on, the current avatar ignores level limits.")
                .define("Enabled", false);
        AVATAR_STATE_ON_FINAL_BLOW = b.comment("When the avatar takes a killing blow, they enter the Avatar State instead (once Avatar State is ported).")
                .define("AvatarStateOnFinalBlow", true);
        b.push("AutoCycle");
        AVATAR_AUTO_CYCLE = b.comment("When the avatar dies, the avatar is reincarnated as another online player.").define("Enabled", true);
        AVATAR_CYCLE_INTERVAL = b.comment("If nobody can become the next avatar right now, try again after this many milliseconds.")
                .defineInRange("Interval", 1_800_000L, 10_000L, Long.MAX_VALUE);
        b.pop(2);

        b.comment("Give new players a random element the first time they join.",
                "Off by default: new players choose their element in the bending menu (press F).").push("ElementAssign");
        ASSIGN_ENABLED = b.define("Enabled", false);
        b.comment("Chance of each element. They should add up to 1.").push("Percentages");
        ELEMENT_CHANCES.put("Air", b.defineInRange("Air", 0.205, 0, 1));
        ELEMENT_CHANCES.put("Water", b.defineInRange("Water", 0.205, 0, 1));
        ELEMENT_CHANCES.put("Earth", b.defineInRange("Earth", 0.205, 0, 1));
        ELEMENT_CHANCES.put("Fire", b.defineInRange("Fire", 0.205, 0, 1));
        ELEMENT_CHANCES.put("Chi", b.defineInRange("Chi", 0.18, 0, 1));
        b.pop(2);

        b.comment("When an element is given at random, also roll each of its sub-elements (affinities).").push("SubElementAssign");
        SUB_ASSIGN_ENABLED = b.define("Enabled", true);
        b.comment("Chance of each sub-element, rolled separately (1 = always).").push("Percentages");
        SUB_CHANCES.put("Blood", b.defineInRange("Blood", 0.01, 0, 1));
        SUB_CHANCES.put("Combustion", b.defineInRange("Combustion", 0.3, 0, 1));
        SUB_CHANCES.put("Flight", b.defineInRange("Flight", 0.01, 0, 1));
        SUB_CHANCES.put("Healing", b.defineInRange("Healing", 0.2, 0, 1));
        SUB_CHANCES.put("Ice", b.defineInRange("Ice", 1.0, 0, 1));
        SUB_CHANCES.put("Lava", b.defineInRange("Lava", 0.3, 0, 1));
        SUB_CHANCES.put("Lightning", b.defineInRange("Lightning", 0.5, 0, 1));
        SUB_CHANCES.put("Metal", b.defineInRange("Metal", 0.7, 0, 1));
        SUB_CHANCES.put("Plant", b.defineInRange("Plant", 0.7, 0, 1));
        SUB_CHANCES.put("Sand", b.defineInRange("Sand", 1.0, 0, 1));
        SUB_CHANCES.put("Spiritual", b.defineInRange("Spiritual", 0.4, 0, 1));
        SUB_CHANCES.put("BlueFire", b.defineInRange("BlueFire", 0.0, 0, 1));
        b.pop(2);

        b.comment("Bending levels: earn XP by using moves, unlock moves in order, and get stronger.").push("Leveling");
        LEVELING_ENABLED = b.define("Enabled", true);
        XP_PER_COMPLETION = b.comment("XP for each finished move.").defineInRange("XpPerCompletion", 1L, 0L, 1_000_000L);
        XP_BASE = b.comment("XP needed to go from level 1 to 2.").defineInRange("XpBase", 20L, 1L, 1_000_000L);
        XP_INCREASE = b.comment("Extra XP needed for each level after that.").defineInRange("XpIncrease", 10L, 0L, 1_000_000L);
        MAX_LEVEL = b.comment("Not used since 0.13.0: bending levels have no cap now (the skill tree gives 2 points per level).").defineInRange("MaxLevel", 50, 1, 10_000);
        BASE_MOVES = b.comment("Moves per element unlocked at level 1.").defineInRange("BaseMoves", 2, 0, 1000);
        MOVES_PER_LEVEL = b.comment("Moves unlocked per level after that.").defineInRange("MovesPerLevel", 1, 0, 1000);
        XP_COOLDOWN_MS = b.comment("The same move only gives XP once per this many milliseconds.").defineInRange("XpCooldownMs", 3000L, 0L, Long.MAX_VALUE);
        ACTION_BAR = b.comment("Show level and XP above the hotbar when you gain XP.").define("ActionBar", true);
        BROADCAST_LEVEL_UP = b.comment("Tell the whole server when someone levels up.").define("BroadcastLevelUp", true);

        b.comment("How much moves improve per level. PerLevel is added to a x1.0 multiplier each level; Limit caps it.",
                "Negative PerLevel (cooldown, charge time) makes the value smaller, down to the limit.").push("Scaling");
        scaling(b, "Damage", 0.04, 3.0);
        scaling(b, "Cooldown", -0.01, 0.5);
        scaling(b, "ChargeTime", -0.01, 0.5);
        scaling(b, "Range", 0.01, 1.5);
        scaling(b, "Radius", 0.01, 1.5);
        scaling(b, "Duration", 0.02, 2.0);
        scaling(b, "Speed", 0.005, 1.25);
        scaling(b, "Knockback", 0.02, 2.0);
        b.pop();

        b.comment("The order moves unlock in, weakest first. Moves not listed unlock last, alphabetically.",
                "Names that aren't ported yet are skipped.").push("Order");
        DEFAULT_ORDER.put("Air", List.of("AirPalm", "AirSpout", "GaleDarts", "AirScooter", "AirBlast", "Downdraft", "AirSuction", "AirSwipe", "AirShield", "AirBurst", "Tornado", "Flight", "Suffocate"));
        ORDER.put("Air", b.defineListAllowEmpty(List.of("Air"), () -> DEFAULT_ORDER.get("Air"), o -> o instanceof String));
        DEFAULT_ORDER.put("Water", List.of("WaterLash", "WaterBubble", "WaterManipulation", "WaterSpout", "Undertow", "Bottlebending", "PlantRegrowth", "PlantTether", "PhaseChange", "FrostDagger", "HealingWaters", "IceBlast", "Surge", "Torrent", "IceSpike", "WaterArms", "OctopusForm", "FrostBreath", "Bloodbending"));
        ORDER.put("Water", b.defineListAllowEmpty(List.of("Water"), () -> DEFAULT_ORDER.get("Water"), o -> o instanceof String));
        DEFAULT_ORDER.put("Earth", List.of("RockShard", "Catapult", "Fissure", "Tremorsense", "RaiseEarth", "StoneFists", "EarthTunnel", "Collapse", "EarthGrab", "EarthBlast", "Extraction", "Shockwave", "MetalClips", "EarthArmor", "LavaFlow", "EarthSmash", "LavaSurge"));
        ORDER.put("Earth", b.defineListAllowEmpty(List.of("Earth"), () -> DEFAULT_ORDER.get("Earth"), o -> o instanceof String));
        DEFAULT_ORDER.put("Fire", List.of("FireJab", "Illumination", "Flamethrower", "HeatControl", "Blaze", "EmberTrap", "FireShield", "FireManipulation", "FireBlast", "WallOfFire", "FireJet", "FireBurst", "Combustion", "Lightning"));
        ORDER.put("Fire", b.defineListAllowEmpty(List.of("Fire"), () -> DEFAULT_ORDER.get("Fire"), o -> o instanceof String));
        DEFAULT_ORDER.put("Chi", List.of("Stiletto", "HighJump", "LegSweep", "Smokescreen", "AcrobatStance", "Counter", "WarriorStance", "QuickStrike", "SwiftKick", "RapidPunch", "Paralyze"));
        ORDER.put("Chi", b.defineListAllowEmpty(List.of("Chi"), () -> DEFAULT_ORDER.get("Chi"), o -> o instanceof String));
        b.pop(2);

        b.comment("The bending menu.").push("Menu");
        MENU_ENABLED = b.define("Enabled", true);
        MENU_SWAP_KEY = b.comment("Open the menu with the swap-hands key (F by default). This replaces swapping items to your offhand.")
                .define("OpenWithSwapKey", true);
        MENU_TOGGLE_WITH_SHIFT = b.comment("Sneak + swap-hands key turns bending on or off.").define("ToggleWithShift", true);
        MENU_KEY_NAME = b.comment("Key name shown in hints.").define("KeyName", "F");
        MENU_BOARD_HINTS = b.comment("Show the menu and toggle hints under your binds on the bending board.").define("BoardHints", true);
        b.pop();

        SPEC = b.build();
    }

    private static void scaling(ForgeConfigSpec.Builder b, String name, double perLevel, double limit) {
        b.push(name);
        SCALING.put(name, new ForgeConfigSpec.DoubleValue[]{
                b.defineInRange("PerLevel", perLevel, -10.0, 10.0),
                b.defineInRange("Limit", limit, 0.0, 1000.0)});
        b.pop();
    }

    private RpgConfig() {}
}
