package com.avatarawakens.korraforge.core;

import com.avatarawakens.korraforge.KorraForge;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * One icon per move (korraforge:move_<name>), drawn as 16x16 pixel art. Used on the move wheel and in the bending
 * menu. They're items only so the menu and wheel can show them; players never hold them.
 */
public final class MoveIcons {
    static final String[] MOVES = {
            "AcrobatStance",
            "AirBlast",
            "AirBurst",
            "AirLantern",
            "AirPalm",
            "AirPocket",
            "AirScooter",
            "AirShield",
            "AirSpout",
            "AirSuction",
            "AirSwipe",
            "AquaWard",
            "AzureWave",
            "BlastJump",
            "Blaze",
            "Bloodbending",
            "BlueComet",
            "BrambleField",
            "Breeze",
            "CalmingAura",
            "Catapult",
            "ChainReaction",
            "CloudStep",
            "Collapse",
            "Combustion",
            "Counter",
            "DiveBomb",
            "Downdraft",
            "EarthArmor",
            "EarthBlast",
            "EarthBridge",
            "EarthGrab",
            "EarthSmash",
            "EarthSurf",
            "EarthTunnel",
            "EmberTrap",
            "Eruption",
            "Evaporate",
            "Extraction",
            "FireBlast",
            "FireBurst",
            "FireJab",
            "FireJet",
            "FireShield",
            "Fissure",
            "FlameHop",
            "Flamethrower",
            "Flare",
            "FrostBreath",
            "FrostDagger",
            "GaleDarts",
            "Geode",
            "GlacierSteps",
            "Glowstick",
            "Glowwater",
            "Grapple",
            "HealingWaters",
            "HeatControl",
            "HighJump",
            "IceBlast",
            "IceSpike",
            "Illumination",
            "Irrigate",
            "Kiln",
            "LavaFlow",
            "LeafStorm",
            "LegSweep",
            "Lightning",
            "Meditate",
            "MendingWave",
            "MetalCable",
            "MetalClips",
            "MoltenShot",
            "OctopusForm",
            "OreSense",
            "Paralyze",
            "PhaseChange",
            "Purify",
            "QuickStrike",
            "Quicksand",
            "RaiseEarth",
            "RapidPunch",
            "RestoringMist",
            "Riptide",
            "RockShard",
            "RootSnare",
            "Sandstorm",
            "Shockwave",
            "Shrapnel",
            "Smokescreen",
            "Soar",
            "SpiritProjection",
            "StaticCharge",
            "Stiletto",
            "StoneFists",
            "StormCall",
            "Suffocate",
            "Surge",
            "SwiftKick",
            "Tornado",
            "Torrent",
            "Tremorsense",
            "Undertow",
            "VineWhip",
            "WallClimb",
            "WallOfFire",
            "WarriorStance",
            "WaterBubble",
            "WaterLash",
            "WaterManipulation",
            "WaterSpout",
            "MudSling",
            "Mire",
            "SteamBurst",
            "ScaldingCloud",
            "FogBank",
            "WeatherControl",
            "ClayTrap",
            "BrickArmor",
            "EarthenScream",
            "TremorTaunt",
            "SmokeBomb",
            "SmokeStep"
    };
    private static final Map<String, RegistryObject<Item>> ICONS = new HashMap<>();

    static {
        for (String m : MOVES) {
            ICONS.put(m.toLowerCase(Locale.ROOT), BendingItem.ITEMS.register("move_" + m.toLowerCase(Locale.ROOT), () -> new Item(new Item.Properties())));
        }
        // The skill tree's boost bubbles (korraforge:boost_damage...).
        for (SkillTree.Boost b : SkillTree.Boost.values()) {
            BendingItem.ITEMS.register("boost_" + b.key, () -> new Item(new Item.Properties()));
        }
    }

    private MoveIcons() {}

    /** Make sure the icons are registered (called from the mod constructor, before registration runs). */
    public static void init() {}

    /** The icon for a move, or null if it has none. */
    public static Item get(String move) {
        if (move == null) return null;
        RegistryObject<Item> ro = ICONS.get(move.toLowerCase(Locale.ROOT));
        return ro == null || !ro.isPresent() ? null : ro.get();
    }

    /** A skill tree boost's icon, through the registry. */
    public static Item boost(SkillTree.Boost b) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(KorraForge.MODID, "boost_" + b.key));
        return item == null || item == net.minecraft.world.item.Items.AIR ? null : item;
    }

    /** Look an icon up through the registry (safe on the client). */
    public static Item lookup(String move) {
        if (move == null) return null;
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(KorraForge.MODID, "move_" + move.toLowerCase(Locale.ROOT)));
        return item == null || item == net.minecraft.world.item.Items.AIR ? null : item;
    }
}
