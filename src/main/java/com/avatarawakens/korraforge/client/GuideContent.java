package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.boss.BossRegistry;
import com.avatarawakens.korraforge.core.Abilities;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingItem;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.SkillTree;
import com.avatarawakens.korraforge.mob.MobRegistry;
import com.avatarawakens.korraforge.mount.MountRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * What the Bending Guide says. Lines starting with "#" are headings (bold), "- " bullets, **text** is bold, "@recipe" draws the entry's
 * recipe, "" is a gap. Kept light on numbers on purpose: some things are for players to find out.
 */
public final class GuideContent {
    public record Entry(String title, Supplier<ItemStack> icon, ResourceLocation iconTex, Supplier<EntityType<?>> entity,
                        List<String> body, Supplier<ItemStack[]> recipe) {}

    /** A tab: its bookmark, the home page shown before an entry is picked (same line format as an entry), and its entries. */
    public record Tab(String name, Supplier<ItemStack> icon, List<String> intro, List<Entry> entries) {}

    private GuideContent() {}

    private static ItemStack item(String id) {
        Item i = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id.contains(":") ? id : "korraforge:" + id));
        return i == null ? ItemStack.EMPTY : new ItemStack(i);
    }

    private static Supplier<ItemStack> icon(String id) { return () -> item(id); }

    private static Supplier<ItemStack> icon(Item i) { return () -> new ItemStack(i); }

    private static Entry e(String title, Supplier<ItemStack> icon, Supplier<EntityType<?>> entity, String... body) {
        return new Entry(title, icon, null, entity, Arrays.asList(body), null);
    }

    private static Entry r(String title, Supplier<ItemStack> icon, Supplier<ItemStack[]> recipe, String... body) {
        return new Entry(title, icon, null, null, Arrays.asList(body), recipe);
    }

    /** A 3x3 grid (9 ids, "" for empty) followed by the result. */
    private static Supplier<ItemStack[]> grid(String result, String... ids) {
        return () -> {
            ItemStack[] out = new ItemStack[10];
            for (int i = 0; i < 9; i++) out[i] = ids[i].isEmpty() ? ItemStack.EMPTY : item(ids[i]);
            out[9] = item(result);
            return out;
        };
    }

    private static List<Tab> tabs;

    /** Whether the Mixed Bending chapter was included when the pages were last built. */
    private static boolean builtMixed;

    public static List<Tab> tabs() {
        if (tabs == null || builtMixed != ClientMenu.dualUnlocked()) {
            builtMixed = ClientMenu.dualUnlocked();
            tabs = build();
        }
        return tabs;
    }

    /**
     * How much of the guide this player has opened up (sent by the server). 0: the start. 1: they've held a bending
     * artifact, so Items > Artifacts shows how to fix each one and the Spirit Realm tab shows The Rift. 2: they've
     * entered the Spirit Realm, and its tab shows the rest.
     */
    private static int stage;

    public static void setStage(int now) {
        if (now == stage) return;
        stage = now;
        tabs = null;       // rebuilt with the new pages the next time the book is opened
    }

    /** A move with its icon: "@move:<icon texture>|<Name>|<what it does>". */
    private static String mv(String move, String text) {
        return "@move:korraforge:textures/item/move_" + move.toLowerCase(java.util.Locale.ROOT) + ".png|" + move + "|" + text;
    }

    /** A crafting grid shown inline: "@grid:<result>|<9 ids, comma separated, empty for none>". */
    private static String gridLine(String result, String... ids) {
        return "@grid:" + result + "|" + String.join(",", ids);
    }

    private static Entry page(String title, Supplier<ItemStack> icon, String... body) {
        return new Entry(title, icon, null, null, Arrays.asList(body), null);
    }

    private static List<String> lines(String... l) {
        return Arrays.asList(l);
    }

    private static List<Tab> build() {
        List<Tab> out = new ArrayList<>();

        // ---------------- Bending ----------------
        List<Entry> bending = new ArrayList<>();
        bending.add(page("Choose Your Bending", () -> new ItemStack(BendingItem.forElement(Element.AIR)),
                "Each person is born bending only one element. Learning how to manipulate it, and use it for their benefit.",
                "",
                "#How to Choose",
                "- Press **Shift + F** to open the bending menu.",
                "- Pick Between: Air, Water, Earth, Fire, or Chi.",
                "- Once picked, you will be given your Bending Focus, when held it will use the active bending move.",
                "",
                "#Using Your Moves",
                "- Once unlocked through the skill tree, see Skill Tree section, you are able to bind a move to your wheel.",
                "- To open the wheel, use **F**. If you tap F, the wheel will stay open, till you select the desired move. If you hold F, the one it is over will be selected when you release F.",
                "- You can also cycle through your moves by holding the **Quick Swap** key (Ctrl unless you change it in Controls) and scrolling, while holding your focus. Allowing you to switch without the menu.",
                "- Using **Ctrl + F**, will disable or re-enable your bending.",
                "- To learn how to use a specific move, use your bending tab here in this book, or click on it in your skill tree, using the Bending Menu.",
                "",
                "Changed your mind on your bending element? Use the Start Over button in the Bending Menu. This will reset your progress, and let you choose a new element."));
        bending.add(page("The Skill Tree", icon(BendingItem.MENU_WHEEL.get()),
                "Your bending grows as you use it. Every time you bend, or defeat a bender, you will gain xp. The required amount of xp grows each level up. Every level up will give you two points to spend on your skill tree. Each move can be unlocked and improved on 5 times through your levels. With special items allowing you to go further later on. You can access your tree from your Bending Menu.",
                "",
                "#Your Tree",
                "- In your Bending Menu, click on your chosen element, or the Skill Tree button.",
                "- Here your bending moves are split up into different subsections. Each level up will unlock the next move or stat increase in the line.",
                "- The stat increase bubbles will increase all your moves, at every 5 level ups, you will have a milestone increase to all your stats.",
                "- You can reset your skill tree without losing your levels, by clicking the button on the top left. Your first reset is free, resets after your first will cost vanilla Minecraft levels."));
        // Mixed bending: only shown once the first Avatar spirit has opened dual bending.
        if (ClientMenu.dualUnlocked()) bending.add(page("Mixed Bending", () -> new ItemStack(Items.AMETHYST_SHARD),
                "Once you have bent more than one element, you can mix them into a new form of bending. Mixed bending lives on its own tree, off to the side of your starting element's skill tree. It uses the skill points of your starting element, and each branch stays hidden until you take on that element. The following are the moves you can learn and discover. For usage details, visit the Skill Tree.",
                "",
                "#Mud (Water + Earth)",
                mv("MudSling", "You hurl a glob of mud at a target, leaving a sticky patch where it lands."),
                mv("Mire", "You turn the ground around you into a bog that slows everything stuck in it."),
                "",
                "#Steam (Water + Fire)",
                mv("SteamBurst", "Hold Shift to blast a cone of scalding steam in front of you, burning and blinding those in it. It keeps pouring while you hold."),
                mv("ScaldingCloud", "You leave a cloud of hot steam that hurts anyone staying inside it."),
                "",
                "#Weather (Water + Air)",
                mv("FogBank", "You roll in a thick fog. Anyone inside slowly freezes, like standing in powdered snow."),
                mv("WeatherControl", "Left click to cause rain, or stop the current rain. Only rain, there is no fire to make a lightning storm. Overworld only, with a long cooldown. Hold Shift to summon a tornado that you control while holding it. It picks up mobs and flings them in the direction you face when you let go."),
                "",
                "#Clay (Earth + Fire)",
                mv("ClayTrap", "Clay is malleable till heated with flame. You trap the target in a cube of bricks, suffocating them. The bricks stay for 5 minutes."),
                mv("BrickArmor", "You wear bricky armor that absorbs so many hits before breaking, with a long cooldown."),
                "",
                "#Sound (Earth + Air)",
                mv("EarthenScream", "Sound is just compressed air, and the earth carries it faster. You infuse the earth below with the warden's scream. It travels to the target and shoots up from the ground, launching them and dealing damage. You must stand on earthbendable ground."),
                mv("TremorTaunt", "You send sound through the earth all around you. Any hostiles within 30 feet will target you and leave anyone else alone. Works on bosses and other enemies."),
                "",
                "#Smoke (Fire + Air)",
                mv("SmokeBomb", "You drop a smoke bomb that makes you invisible while inside its radius."),
                mv("SmokeStep", "You teleport to where you are looking, up to 30 blocks away, landing next to a wall. Then you get 5 seconds of invisibility. Smoke is the only mixed bending with invisibility.")));
        bending.add(page("Airbending", () -> new ItemStack(BendingItem.forElement(Element.AIR)),
                "Air benders are swift and light on their feet. The ground can’t hurt you, and you feel less hungry. The following are the moves you can learn and discover. For usage details, visit the Skill Tree.",
                "",
                "#Moves",
                mv("AirPalm", "A short, sharp burst of compressed air. This comes from your palm and knocks back the first enemy in your range, dealing some damage."),
                mv("GaleDarts", "You spin up three blades of air around you, and can fire them each at a different target."),
                mv("AirSwipe", "Slashes a wide arc of air at a target."),
                mv("AirBurst", "You gather air, then rush it around you doing AOE damage around you."),
                mv("Suffocate", "You force the air out of a target, slowing, blinding, and choking them while being held."),
                mv("AirBlast", "You blast a gust of wind that pushes creatures and players away. Also can be used to put out lit fires."),
                mv("AirSuction", "You suck the air to you, pulling creatures and items towards you."),
                mv("Downdraft", "You slam down from mid-air, pushing back everything where you land."),
                mv("Tornado", "You summon a towering tornado that lifts and flings anything in its path."),
                mv("AirSpout", "You force air under you, lifting you on a spout of air."),
                mv("AirScooter", "You create a ball of air that you ride on to travel quickly."),
                mv("CloudStep", "You condense the air under you into a cloud you can stand on."),
                mv("AirLantern", "You condense the air into a temporary lightbulb. Providing light for 5 minutes, before dissipating."),
                mv("Breeze", "You create a gentle breeze, sweeping up only items and xp to you."),
                mv("AirPocket", "You force air from the surface down below the water, creating a pocket of air for you and friends."),
                mv("AirShield", "You create currents of air that deflect arrows and push enemies away from you."),
                mv("Soar", "You gain true flight, using the air to propel you."),
                mv("CalmingAura", "You spread your Calming Aura on to beings nearby, causing them to stop attacking people for some time."),
                mv("DiveBomb", "You dive from the sky and slam into the ground, dealing AOE damage to nearby creatures."),
                mv("SpiritProjection", "You leave your body and drift through walls for some time, before returning to your body.")));
        bending.add(page("Waterbending", () -> new ItemStack(BendingItem.forElement(Element.WATER)),
                "Using the water, you propel yourself like a dolphin (Using Sneak). The water also protects your falls when you land on ice & snow. Though water isn’t everywhere, a bucket or water bottle is needed to bend away from bodies of water.",
                "",
                "#Moves",
                mv("WaterLash", "You crack a whip of water out in front of you."),
                mv("WaterManipulation", "You shoot a quick shot of water from a range at a target."),
                mv("Undertow", "You create a water whirlpool that drags enemies in, then you can fire a geyser launching them upwards."),
                mv("Torrent", "You summon a whip of water that can hit up to 3 beings in one lash. Or cause an outward wave AOE hitting those nearby you."),
                mv("Surge", "You send a wave of water towards your target. Or hold the wave to make a wall to protect you."),
                mv("OctopusForm", "You surround yourself with tentacles of water. You can manipulate the tentacles, to punch mobs away doing damage."),
                mv("PhaseChange", "You can manipulate the atoms of water, turning it into ice, or ice/snow into water."),
                mv("FrostDagger", "You use water to freeze daggers into your fist. Making your next three punches stronger."),
                mv("IceBlast", "Targeting ice, you break off a shard, and hurl it at an enemy, slowing them and doing massive damage."),
                mv("IceSpike", "You impale a target with a spike of ice, that shoots them back and hits those around them with shards."),
                mv("FrostBreath", "You use moisture in your breath to let out a freezing mist. This slows enemies, and lays snow to trap them in ice."),
                mv("GlacierSteps", "Using your water, you freeze a path of ice in the direction you are looking."),
                mv("HealingWaters", "You use your water to heal your wounds or others you are looking at."),
                mv("Purify", "Using your water, you wash away any poison, wither, slowness, blindness, and other harmful effects from you or friends you look at."),
                mv("RestoringMist", "You release a healing mist AOE that slowly mends everyone within it."),
                mv("AquaWard", "You wrap yourself or others in a shell of water, this soaks up some damage for 15 seconds."),
                mv("MendingWave", "You shoot a rolling wave that heals those it washes over and pushes hostile creatures away."),
                mv("VineWhip", "You lash a vine at an enemy to hit them and draw them in."),
                mv("Irrigate", "Hold Shift and aim at your field, like a watering can. Water pours where you look, soaking the farmland and making the crops under it grow."),
                mv("RootSnare", "You control the water in the roots to burst out of the ground, and hold the target in place."),
                mv("BrambleField", "You sprout thorny bushes all around you that slow and prick anyone who passes through them."),
                mv("LeafStorm", "You shoot a storm of sharp leaves that cuts those around you in an AOE."),
                mv("WaterBubble", "You push the water away from you, making a pocket of air under the water."),
                mv("WaterSpout", "You raise a spout of water beneath you, riding high and low on it."),
                mv("Glowwater", "Using the bioluminescence of the Glow Squid, you create a temporary light lasting 5 minutes."),
                mv("Riptide", "You gather water from around you to fling yourself in a direction. Landing safely on said water.")));
        bending.add(page("Earthbending", () -> new ItemStack(BendingItem.forElement(Element.EARTH)),
                "The stone and earth are your friend, falling on it causes it to take the impact for you. Be aware, only earth will do this, so be careful where you jump.",
                "",
                "#Moves",
                mv("RockShard", "You kick a stone up from the ground and fling it at your target."),
                mv("StoneFists", "You coat your fist in rock, punching the target harder and knocking them back."),
                mv("EarthBlast", "You rip a block from the earth and hold it in front of you. You can then fire it at the target doing damage from a distance."),
                mv("Fissure", "You send a crack from the ground that bursts up and hits the first being it reaches, launching them in the sky."),
                mv("Shockwave", "You stomp your foot into the ground, releasing a wave of earth from you that hurts and knocks back those around you."),
                mv("EarthSmash", "You lift a boulder up and smash it into your enemies."),
                mv("RaiseEarth", "You pull the ground up to make a pillar or a wall."),
                mv("EarthGrab", "You trap an enemy in earth and drag them to you."),
                mv("Quicksand", "You loosen the ground into quicksand, so enemies get stuck and can’t jump out."),
                mv("Collapse", "You pull earth down from around you. Collapsing mines and holes around you."),
                mv("EarthArmor", "You pull earth onto your body, this armor soaks up some damage, protecting you."),
                mv("Catapult", "You fling yourself into the air from the earth below you."),
                mv("Tremorsense", "You sense caves and hollow spaces below you."),
                mv("EarthTunnel", "You bore a tunnel through the earth around you temporarily."),
                mv("EarthBridge", "You push a bridge of earth out across a gap, making a bridge."),
                mv("EarthSurf", "You ride a rolling wave of earth across the ground."),
                mv("Geode", "You condense the earth to create a sparkling geode, providing light temporarily for 5 minutes."),
                mv("OreSense", "You sense ores nearby, revealing themselves to you."),
                mv("Extraction", "You rip metal straight from the ore, leaving plain stone behind."),
                mv("MetalCable", "You fire a metal cable to yank an enemy to you, or reel yourself up a wall or ledge."),
                mv("Shrapnel", "You shatter iron into a spray of metal shards that hits everyone in front of you."),
                mv("MetalClips", "You shoot iron clips that wrap around enemies, allowing you to drag, throw, and crush them."),
                mv("MoltenShot", "You fling a ball of molten rock, this burns whoever it hits and splashes lava where it lands."),
                mv("Sandstorm", "You whip sand into a storm around you that blinds and grinds everyone caught within it."),
                mv("LavaFlow", "You melt the ground into lava, or can reverse lava into stone."),
                mv("Eruption", "You force magma upwards into a geyser. Burning everyone nearby and throwing them into the air.")));
        bending.add(page("Firebending", () -> new ItemStack(BendingItem.forElement(Element.FIRE)),
                "Flames don’t like burning you, they go out quicker as you bend them away. Your own fire will not burn you.",
                "",
                "#Moves",
                mv("FireJab", "You create a fast punch of flame that burns everything in a short cone from you."),
                mv("FireBlast", "You hurl a ball of fire that sets the target ablaze. Or can charge it up to do a stronger blast."),
                mv("Flamethrower", "You hold a stream of fire that hurts others over time setting them ablaze."),
                mv("Blaze", "You send a wave of fire racing across the ground."),
                mv("WallOfFire", "You create a wall of fire that burns anything passing through it, and stopping arrows."),
                mv("FireBurst", "You gather fire and release it in every direction setting everything around you ablaze."),
                mv("StaticCharge", "Builds up a charge of static electricity, shocking those who hit you, and you shock them when hitting them as well."),
                mv("Lightning", "You charge lightning and release it for a big damage that will stun and arc between enemies nearby."),
                mv("StormCall", "You call a bolt of lightning down from the sky onto your enemies."),
                mv("BlastJump", "You create a controlled explosion to propel yourself in a direction."),
                mv("ChainReaction", "You throw a charge that sets off a chain of five explosions, covering a wide area."),
                mv("Combustion", "You shoot a long range explosive beam that hits a target hard."),
                mv("Illumination", "You create a small flame that lights up dark places around you."),
                mv("HeatControl", "You put out fires, melt ice, cook food, and can cool lava."),
                mv("Flare", "You throw a flare that lights up the room around you and highlights creatures temporarily."),
                mv("Kiln", "You smelt ores, sand, and food in your hands, no furnace needed."),
                mv("EmberTrap", "Plant explosive embers in the ground that explode when people step on them."),
                mv("Evaporate", "Boil away the water around a spot for 5 minutes."),
                mv("FlameHop", "You summon a burst of fire under your feet, using this you can go up a ledge or across a gap."),
                mv("FireJet", "Blast fire behind you to launch where you are looking."),
                mv("FireShield", "Summon a shield of flame that burns anything close and destroys projectiles."),
                mv("BlueComet", "Dash forward as a streak of blue fire, burns everyone you pass through."),
                mv("AzureWave", "A ring of searing blue fire races outward from you, burning everyone it passes.")));
        bending.add(page("Chi Blocking", () -> new ItemStack(BendingItem.forElement(Element.CHI)),
                "Your knowledge and skill make you quick and nimble. Knowing where to strike, you can block another’s chi used for bending.",
                "",
                "#Moves",
                mv("Stiletto", "Throw a knife from a distance."),
                mv("QuickStrike", "Strike a fast hit that can temporarily block another’s bending."),
                mv("RapidPunch", "You release a flurry of 4 blows onto a target."),
                mv("SwiftKick", "You do a flying kick that hits hard, knocks back, and often blocks other’s bendings."),
                mv("LegSweep", "You sweep an enemy’s legs so they can barely move or fight back for a few seconds."),
                mv("Counter", "Brace for impact, taking less damage."),
                mv("Paralyze", "Strike a nerve to freeze your target in place."),
                mv("AcrobatStance", "Run faster, jump higher, and block chi more often."),
                mv("Meditate", "You calm your mind and slowly recover health and hunger. You can help others meditate as well."),
                mv("WarriorStance", "Hit harder, but take more damage."),
                mv("Glowstick", "You throw a glowstick that lights where it lands, even underwater. Glowsticks only stay lit for 5 minutes."),
                mv("Smokescreen", "You throw a smoke bomb that blinds everyone caught in its cloud."),
                mv("Grapple", "You fire a grappling hook at a wall or ledge and reel yourself to it."),
                mv("HighJump", "You leap into the air."),
                mv("WallClimb", "You scale a wall with your bare hands.")));
        out.add(new Tab("Bending", () -> new ItemStack(BendingItem.forElement(Element.FIRE)), lines(
                "The five bending styles. Choose one and grow with it, learning its moves. Harness your element with the skill tree. Your choice can be altered at any time, undoing your progress."),
                bending));

        // ---------------- Mounts ----------------
        List<Entry> mounts = new ArrayList<>();
        mounts.add(mount("Cloud Bison", "cloud_bison", "air", "A gentle giant who flies from the windy peaks.",
                "They can be found in Windswept hills, meadows, and high peaks, in small herds.",
                "The Bison can fly and carry 4 people max on its back. When wanting to park it, you can dismount and stay on its back mid-air.",
                "To tame, feed it **Hay Bales** till hearts appear, then it will trust you.",
                "Bison can harness air to use a Tail Gust attack.", "airblast", "Tail Gust", "A wide gust that throws back everything in front of it.",
                "The Bison’s armor can be crafted or found in chest. While it is worn, it will have more defence, fly faster, and make the players land safely after jumping off. Armor only fits adults.",
                "Cloud Bison babies will follow the player around. To speed up aging, feed them Hay Bales."));
        mounts.add(mount("Tundra Hound", "tundra_hound", "water", "A great snow hound of the frozen north.",
                "They can be found in Snowy plains, ice spikes, snowy taigas, and beaches in packs. They travel the water at great speeds, so they migrate easily, immune to the cold.",
                "The Tundra Hound is the fastest mount, both on land and water. While riding it, they will allow you to breathe under water.",
                "To tame, feed it **Raw Cod or Salmon** till hearts appear, then it will trust you.",
                "Hounds can harness ice to use an Ice Spray attack.", "frostdagger", "Ice Spray", "A spray of ice shards that slow whatever it hits.",
                "The Hound’s armor can be crafted or found in chest. While it is worn, it will have more defence, swim faster, and heal in water. Armor only fits adults.",
                "Tundra Hound babies will follow the player around. To speed up aging, feed them Raw Cod or Salmon."));
        mounts.add(mount("Burrow Badger", "burrow_badger", "earth", "A blind digger that feels the earth instead of seeing it.",
                "They can be found in Lush or Dripstone Caves, Savanna, and badlands usually alone.",
                "The Badger tunnels as you ride, deleting blocks, but dropping ore. While on their back, ores near you will glow.",
                "To tame, feed it **Glow Berries** till hearts appear, then it will trust you.",
                "Badgers can harness earth to use an Earth Ripple attack.", "shockwave", "Earth Ripple", "The badger slams the ground knocking back everything around it.",
                "The Badger’s armor can be crafted or found in chest. While it is worn, it will have more defence, can’t be knocked back, and digs faster. Armor only fits adults.",
                "Burrow Badger babies will follow the player around. To speed up aging, feed them Glow Berries."));
        mounts.add(mount("Cinder Rhino", "cinder_rhino", "fire", "A fireproof beast from the Nether.",
                "They can be found in Basalts, Crimson Forests, and the Nether Wastes, rarely in the badlands.",
                "The Rhino walks on lava like it is solid ground. While on its back, it will protect you from lava and fire.",
                "To tame, feed it **Crimson Fungus** till hearts appear, then it will trust you.",
                "Rhinos can harness fire to use a Fire Snort attack.", "fireblast", "Fire Snort", "Snorts a fireball that sets the target ablaze.",
                "The Rhino’s armor can be crafted or found in chest. While it is worn, it will have more defence, attackers catch fire, and its Fire Snort recharges faster. Armor only fits adults.",
                "Cinder Rhino babies will follow the player around. To speed up aging, feed them Crimson Fungus."));
        out.add(new Tab("Mounts", icon(Items.SADDLE), lines(
                "There are 4 main mounts in this world, the Cloud Bison, Tundra Hound, Burrow Badger, & Cinder Rhino. These creatures have learned the ways of bending and are able to protect their young, and those they are trusting of. Mounts can be found in the wild or with their owner. They will not attack off the bat, but will defend themselves and their herd. After gaining their trust, you can give them orders, gear to wear, heal them and breed them together.",
                "",
                "#Orders",
                "- To have them sit and stay, or have them get up, **Sneak + Right Click** them.",
                "- When standing, it will follow and attack hostile mobs near you.",
                "",
                "#Gear",
                "- The mounts can have 3 gears, a chest, a saddle, and armor.",
                "- While riding, if you open your inventory, you can turn off its passive.",
                "- Use **R** while riding to use its bending move.",
                "",
                "#Healing",
                "- Feeding your mount the same food used to tame it will heal it up. Waterbending & Chibending can heal them as well.",
                "",
                "#Breeding",
                "- When feeding a fully healed mount their food, two of them will come together and have a baby. This baby will be tamed to you, the feeder. The child can’t bend, or be ridden till they grow up.",
                "@page",
                "#Mount Whistle",
                "Blow the whistle and the closest of your tamed mounts will come to you, no matter how far away it is. It will walk, or the Cloud Bison will fly, all the way to you. Mounts in another dimension can’t hear it.",
                "",
                gridLine("mount_whistle", "", "", "minecraft:string", "", "minecraft:bone", "", "minecraft:copper_ingot", "", ""),
                "",
                "#Mount Satchel",
                "Right Click one of your tamed mounts or spirit companions with the satchel to pick it up into your inventory. Its chest, saddle, armor, and health come with it. Right Click the ground to let it back out, as long as there is room. Each satchel holds one mount.",
                "",
                gridLine("mount_satchel", "", "minecraft:string", "", "minecraft:leather", "minecraft:ender_pearl", "minecraft:leather",
                        "minecraft:leather", "minecraft:leather", "minecraft:leather")),
                mounts));

        // ---------------- Other Benders ----------------
        List<Entry> others = List.of(
                page("Riptide Raiders", icon("water_bending_essence"), "@model:korraforge:riptide_raider",
                        "A waterbender raider from the shallow shores.", "", "#Where to Find", "Can be found on Beaches and Rivers, near the water."),
                page("Ember Zealot", icon("fire_bending_essence"), "@model:korraforge:ember_zealot",
                        "A firebender who worships the hot flames.", "", "#Where to Find", "Can be found in the Nether and deep caves near lava."),
                page("Quarry Brute", icon("earth_bending_essence"), "@model:korraforge:quarry_brute",
                        "A hulking earthbender who stands on the hard earth.", "", "#Where to Find", "Can be found on open plains, savanna, and badlands."),
                page("Gale Drifter", icon("air_bending_essence"), "@model:korraforge:gale_drifter",
                        "A peaceful wanderer of the windy peaks. Passive till attacked.", "", "#Where to Find", "Can be found on Windswept hills, and high peaks."));
        out.add(new Tab("Other Benders", icon("riptide_raider_spawn_egg"), lines(
                "There are 4 main bending grunts, the Riptide Raiders, Ember Zealots, Quarry Brutes, and Gale Drifters. These benders will attack on sight, only the Gale Drifters are pacifist. Don’t let that fool you, if you attack them, they will attack back. These benders have ranks, I, II, and III. The higher the rank, the stronger they are. These benders may travel with a mount as well. These tend to be passive, unless you hit them. Chi Blockers can stop their bending for a while. Killing a bender will drop their essence, and grants xp to the killer. These are used to create stuff with this mod, can only be obtained by killing benders, and stealing their souls."),
                others));

        // ---------------- Dungeons ----------------
        List<Entry> dungeons = List.of(
                page("Air Temples", icon("wind_charm_1"),
                        "A citadel adrift high above the mountain peaks, reached by a tower stair from the ground. Mind the clouds that do not last, the vanes that must be turned, and the Warden of the storm.", "",
                        "#Guardian: The Storm", "@model:korraforge:storm_abbot"),
                page("Icy Ruins", icon("tide_pearl_1"),
                        "A palace swallowed by the frozen sea. Only its broken tower rises above the ice. Mind the tides and the currents, and the Matron who keeps the lower halls.", "",
                        "#Guardian: The Tide", "@model:korraforge:tide_matron"),
                page("Nether Magmas", icon("ember_heart_1"),
                        "A fortress on a plinth in the lava sea, reached by a covered causeway to an obsidian gate. Mind the slag, the vents, and the Marshal who keeps the lower halls.", "",
                        "#Guardian: The Cinder", "@model:korraforge:cinder_tyrant"),
                page("Underground Groves", icon("root_stone_1"),
                        "A temple swallowed by a living forest, deep underground. A hollow tree marks the way. Mind the boulders, the scales of stone, and the Elder who tends the roots.", "",
                        "#Guardian: The Root", "@model:korraforge:root_king"));
        out.add(new Tab("Dungeons", icon("summoning_altar"), lines(
                "The world is filled with temples of old. The 4 main ones are Air Temples, Icy Ruins, Nether Magmas, and Underground Groves, each guarded by a powerful spirit. The spirit gets stronger the more beings who challenge it. They fight in 3 phases, getting stronger, and more desperate, as it goes on. The spirits can be reawakened with their associated essence, 10 of them to be exact. Each is found on the bender’s homeland. The Explorer’s Compass can show the way.",
                "",
                "#Inside",
                "There are about ten rooms, randomized around every time. Beware sealed doors, guarded halls, and old puzzles."),
                dungeons));

        // ---------------- Items ----------------
        List<Entry> items = List.of(
                page("Bending Scrolls", icon("novice_scroll"),
                        "Old teachings found in dungeons and temples. Each holds one move, being consumed on reading. Novice scrolls unlock the move, if already unlocked, it will increase up to level 5. Master will promote a move from level 5 to level 6, with Grandmaster bringing level 6 to level 7. You can only consume scrolls for elements you are."),
                page("Relic Necklaces", icon("ember_heart_1"),
                        "A necklace that strengthens an aspect of the wearer’s bending. Can be crafted or found, and any bender can wear one: its aspects strengthen all of their bending. Can be upgraded and strengthened through crafting and the Spirit Anvil.",
                        "",
                        "#Tier I",
                        gridLine("ember_heart_1", "minecraft:string", "minecraft:copper_ingot", "minecraft:string",
                                "minecraft:copper_ingot", "fire_bending_essence", "minecraft:copper_ingot", "", "minecraft:copper_ingot", ""),
                        "#Tier II",
                        gridLine("ember_heart_2", "minecraft:string", "minecraft:gold_ingot", "minecraft:string",
                                "minecraft:gold_ingot", "ember_heart_1", "minecraft:gold_ingot", "", "minecraft:gold_ingot", ""),
                        "#Tier III",
                        gridLine("ember_heart_3", "minecraft:string", "minecraft:diamond", "minecraft:string",
                                "minecraft:diamond", "ember_heart_2", "minecraft:diamond", "", "minecraft:diamond", "")),
                page("Spirit Anvil", icon("spirit_anvil"),
                        "The spirit anvil uses the spirits of past benders to strengthen items. You can combine any two Relic Necklaces of the same tier into one with every aspect of both, even from different elements. There is no limit to how many aspects one can hold, and every aspect strengthens all of your bending, whatever element it came from. Relics of the same kind can be combined too, rings with rings, bracelets with bracelets, belts with belts, and charms with charms, even from different elements, into one relic that keeps every power. Combine two of the same power at the same tier and it grows one tier stronger, up to Tier III. Like an enchanting table, you need 30 levels to combine, but it only takes 3.",
                        "",
                        gridLine("spirit_anvil", "", "water_bending_essence", "", "fire_bending_essence", "minecraft:anvil",
                                "earth_bending_essence", "", "air_bending_essence", "")),
                page("Bender’s Pouch", icon("benders_pouch"),
                        "A leather pouch for the things bending uses up: water bottles, empty bottles, iron ingots, and iron nuggets. It holds 18 stacks, and bottles stack to 16 inside it. Your bending takes from the pouch before the rest of your inventory, and used bottles go back in. Right Click a water source with it to fill every empty bottle inside.",
                        "",
                        gridLine("benders_pouch", "", "minecraft:string", "", "minecraft:leather", "minecraft:glass_bottle", "minecraft:leather",
                                "", "minecraft:leather", "")),
                page("Special Relics", icon("feather_ring"),
                        "Rings, Bracelets, Belts, and Charms all with different powers and enhancements. Anyone can wear them, despite the user’s bending. These can only be found in the dungeons."),
                artifactsPage("Items of old, these items were used by the 4 great guardians. Some say if you find their spirits, you can gain their powerful items. Each has different abilities the user can use. To put it in the Curios slot, use **Ctrl & Right Click.** These are specific to the bending type, so the user can only use their certain one. That said, these can replace your normal focus allowing you to bend, with great power. It is said if you gather all 4 artifacts, the immense power can tear a rift to the after life."),
                page("This Guide", icon("bending_guide"),
                        "Lost it? Combine a book with any Bending Essence to make a new one.",
                        "",
                        gridLine("bending_guide", "minecraft:book", "fire_bending_essence", "", "", "", "", "", "", "")));
        out.add(new Tab("Items", icon("ember_heart_2"), lines(
                "The essence of an element is the soul of its bender.",
                "",
                "#Essence Is Used For",
                "- Crafting relic necklaces, mount armor, new copy of this guide, and the spirit anvil.",
                "- It is also fused & consumed to reawaken guardian spirits in their dungeon."),
                items));

        // ---------------- Spirit Realm ----------------
        if (stage >= 1) {
            out.add(spiritRealm());
            return out;
        }
        out.add(new Tab("Spirit Realm", icon(Items.ENDER_EYE), lines("Coming Soon…"), List.of(
                page("???", icon(Items.ENDER_EYE), "Coming Soon…", "",
                        "Some say the boundary between worlds is thinner than it looks. Someone with immense power could break through."))));
        return out;
    }

    /** Items > Artifacts: the owner's words, and (once a player has their first artifact) how to fix each one. */
    private static Entry artifactsPage(String words) {
        List<String> body = new ArrayList<>(List.of(words));
        if (stage >= 1) {
            body.addAll(List.of("",
                    "#Fixing an Artifact",
                    "A guardian’s artifact is broken when it falls. Mend it at a crafting table with the piece in the middle. Once whole, it never breaks.",
                    "",
                    "#Air Glider",
                    gridLine("air_glider", "minecraft:string", "", "minecraft:string", "minecraft:phantom_membrane", "incomplete_air_glider",
                            "minecraft:phantom_membrane", "minecraft:leather", "minecraft:leather", "minecraft:leather"),
                    "#Tide Gourd",
                    gridLine("tide_gourd", "minecraft:string", "", "minecraft:string", "minecraft:nautilus_shell", "cracked_tide_gourd",
                            "minecraft:nautilus_shell", "minecraft:prismarine_crystals", "minecraft:prismarine_crystals", "minecraft:prismarine_crystals"),
                    "#Sun Gauntlets",
                    gridLine("sun_gauntlets", "minecraft:blaze_rod", "", "minecraft:blaze_rod", "minecraft:magma_cream", "smoldering_sun_gauntlets",
                            "minecraft:magma_cream", "minecraft:gold_ingot", "minecraft:gold_ingot", "minecraft:gold_ingot"),
                    "#Earthshaker Totem",
                    gridLine("earthshaker_totem", "minecraft:amethyst_shard", "", "minecraft:amethyst_shard", "minecraft:iron_block", "sleeping_earth_totem",
                            "minecraft:iron_block", "minecraft:polished_deepslate", "minecraft:polished_deepslate", "minecraft:polished_deepslate"),
                    "",
                    "#Soulbinding",
                    "A Soul Thread keeps an item with you when you die. It works on artifacts, relics, necklaces, any other Korra Forge item that doesn’t stack, any tool, weapon, or armor, and anything that goes in a Curios slot, like a tool belt. Put the item and the thread together in a crafting grid, or hold the item in one hand and the thread in the other and use the thread. Craft the thread with string, soul sand, and an ender pearl.",
                    "",
                    "#With All Four",
                    "See the Spirit Realm section of this guide."));
        }
        return new Entry("Artifacts", icon("incomplete_air_glider"), null, null, body, null);
    }

    /**
     * The Spirit Realm tab. With a first artifact: The Rift (how to open the way). After crossing over: the rest
     * (more pages come with the realm's spirits and dungeons).
     */
    private static Tab spiritRealm() {
        List<Entry> pages = new ArrayList<>();
        pages.add(page("The Rift", icon("spirit_pedestal"),
                "The four artifacts together are strong enough to tear a way through.",
                "",
                "#Opening It",
                "- Place four Spirit Pedestals around one spot: north, east, south and west of it, each 2 or 3 blocks out.",
                "- Set one artifact of each element on them with **Right Click**. The rift opens in the middle.",
                "- Keep the middle clear, two blocks high.",
                "",
                "#Keeping It Open",
                "- The rift closes the moment an artifact leaves its pedestal.",
                "- Anyone can lend their own artifact. Only the one who placed it can take it back.",
                "- Your artifacts stay behind while you are inside.",
                "",
                "#Spirit Pedestal",
                gridLine("spirit_pedestal", "", "minecraft:amethyst_shard", "", "minecraft:polished_deepslate", "minecraft:gold_block",
                        "minecraft:polished_deepslate", "minecraft:polished_deepslate", "minecraft:polished_deepslate", "minecraft:polished_deepslate")));
        if (stage < 2) {
            pages.add(page("???", icon(Items.ENDER_EYE), "What lies on the other side? Step through and see."));
            return new Tab("Spirit Realm", icon(Items.ENDER_EYE), lines(
                    "Some say the boundary between worlds is thinner than it looks. Someone with immense power could break through."), pages);
        }
        pages.add(page("The Realm", icon(Items.ENDER_EYE),
                "A world of endless twilight, where the spirits of old still walk.",
                "",
                "#Arriving",
                "Every rift leads to the same place, the Arrival Stone at the heart of the realm.",
                "",
                "#The Way Back",
                "- The rift on the Arrival Stone returns you to the rift you came through.",
                "- If your rift closes behind you, you are stranded. Someone must open it again, or you must find another way.",
                "",
                "Much of this place is still unknown…"));
        pages.add(page("Spirits", icon("lantern_wisp_spawn_egg"),
                "Not everything here wishes you harm.",
                "",
                "#Lantern Wisp",
                "@model:korraforge:lantern_wisp",
                "A small, friendly light. **Right Click** one and it will lead you somewhere worth finding. Keep up, it waits if you fall behind.",
                "",
                "#Mud Elder",
                "@model:korraforge:moss_elder",
                "Old and slow, and fond of a trade. It takes Bending Essence for scrolls and relics. Elders keep to their hollows.",
                "",
                "#Hollow Shade",
                "@model:korraforge:hollow_shade",
                "A spirit gone dark. Its touch dims your sight. It can be beaten, but a calm or cleansing bender may find a kinder way.",
                "",
                "#Mirror Bender",
                "@model:korraforge:mirror_bender",
                "Faceless, until it is struck. Then it bends your own element back at you.",
                "",
                "#Cinder Wraith",
                "@model:korraforge:cinder_wraith",
                "A flame with no one left inside it. It throws fire from afar.",
                "",
                "#Magma Brute",
                "@model:korraforge:magma_brute",
                "Slow, and hot to the touch. Do not stand where it strikes.",
                "",
                "#Brine Phantom",
                "@model:korraforge:brine_phantom",
                "It rises from the still water and drags the careless under.",
                "",
                "#Rime Sentinel",
                "@model:korraforge:rime_sentinel",
                "Armor of old ice. What it touches stops moving.",
                "",
                "#Rubble Golem",
                "@model:korraforge:rubble_golem",
                "Patient, and very hard. It would rather wait you out.",
                "",
                "#Root Stalker",
                "@model:korraforge:root_stalker",
                "Quick, and always close. Its thorns are not kind.",
                "",
                "#Gale Banshee",
                "@model:korraforge:gale_banshee",
                "Its scream is only wind. The fall is the danger.",
                "",
                "#Zephyr Duelist",
                "@model:korraforge:zephyr_duelist",
                "It is behind you before you finish turning.",
                "",
                "Out in the wild these spirits leave you alone until you strike one. Where they guard a hall, they never do.",
                "",
                "#Cinder Fox",
                "@model:korraforge:cinder_fox",
                "Small, warm and curious. Offer it something cooked and it may follow you home. It will keep the fire off you.",
                "",
                "#Mist Otter",
                "@model:korraforge:mist_otter",
                "Slides over still water. Fish will win it over, and it never lets you drown.",
                "",
                "#Mud Beaver",
                "@model:korraforge:moss_badger",
                "Busy and stubborn. Sweet berries will do. It stands in front of you when it counts.",
                "",
                "#Gale Hare",
                "@model:korraforge:gale_hare",
                "You will not catch it. A golden carrot may be a better idea. It makes you light on your feet.",
                "",
                "#Lantern Stag",
                "@model:korraforge:lantern_stag",
                "Rare, tall and bright. Glow berries, patience, and then it will carry you over water.",
                "",
                "Companions follow you and sit when told (right-click with an empty hand). Their gift to you grows with your level in their element."));
        pages.add(page("Places", icon("spirit_stone"),
                "Old places lie scattered across the realm. A Lantern Wisp knows the way to the nearest.",
                "",
                "#Spirit Shrine",
                "A ring of stone around a sleeping gate. The chimes know the song that wakes it.",
                "",
                "#Echo Library",
                "A hall of old teachings. Its keepers do not like visitors.",
                "",
                "#Shade Nest",
                "Black thorns around a hoard, where the Hollow Shades gather.",
                "",
                "#Mud Hollow",
                "Three mud huts around a blue fire. The Mud Elders live here, and are glad of company."));
        pages.add(page("Spirit Gates", icon("spirit_stone"),
                "Every Spirit Shrine is built around a gate, sealed until its puzzle is answered.",
                "",
                "- Step through a shrine’s gate and you come out at the same place in your own world.",
                "- The first one through wakes it. A gate rises on the other side, and the two stay linked for good.",
                "- From then on anyone can walk between them, either way. No artifacts are needed."));
        pages.add(page("The Four Avatars", icon("avatar_seal"),
                "Four who once held every element still walk here. Each keeps a great hall, far from the Arrival Stone.",
                "",
                "- **North**, a monastery hangs in the sky.",
                "- **West**, a court lies drowned beneath a mirror lake.",
                "- **South**, a stone giant sleeps where it fell.",
                "- **East**, a citadel is built around a caged sun.",
                "",
                "Walk about 800 blocks from the Arrival Stone and look for a spire of light.",
                "",
                "#The Trial",
                "Each is a great dungeon on two levels: guarded halls that fight in waves, vaults behind levers and falling ceilings, a crossing only that element's people would build, a maze, and the **Echo** of an old temple's master.",
                "",
                "The last door opens only to the song of its chimes. Beyond it, an **Avatar Seal**, and the one who waits there.",
                "",
                "An Avatar bends all four elements, and ends with the one they were born to.",
                "",
                "#The Gift",
                "Those who stand against an Avatar and win are given something no bender is born with…",
                "",
                "#Calling Them Back",
                "Carry 10 of each of the four Bending Essences and **Right Click** the seal. An Avatar gives their gift only once."));
        return new Tab("Spirit Realm", icon(Items.ENDER_EYE), lines(
                "The boundary between worlds was thinner than it looked. You have crossed it."), pages);
    }

    /** A mount's pages: the mount and where it lives, its passive and taming, fighting, armor (recipe), babies. */
    private static Entry mount(String name, String id, String el, String intro, String where, String passive, String taming,
                               String fighting, String moveIcon, String move, String moveText, String armor, String babies) {
        String ess = el + "_bending_essence";
        List<String> body = new ArrayList<>(List.of(
                "@model:korraforge:" + id, intro, "", "#Where to Find Wild", where,
                "", "#Passive", passive, "", "#Taming", taming,
                "", "#Fighting", fighting,
                "@move:korraforge:textures/item/move_" + moveIcon + ".png|" + move + "|" + moveText,
                "", "#Armor", armor, "", gridLine(id + "_armor", "", "", "minecraft:diamond", ess, ess, "minecraft:diamond", ess, ess, ess),
                "", "#Babies", babies, "", "@model:korraforge:" + id + ":baby"));
        return new Entry(name, () -> ItemStack.EMPTY, new ResourceLocation("korraforge", "textures/gui/guide/head_" + id + ".png"),
                null, body, null);
    }
}
