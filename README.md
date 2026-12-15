# Korra Forge

A Forge 1.20.1 port of ProjectKorra for the Avatar Awakens pack.
It runs on a normal Forge server, so you no longer need Arclight. Since 0.10.0 it also goes in the client pack:
the move wheel, its keys and the bending items live on the client.

Based on ProjectKorra (https://github.com/ProjectKorra/ProjectKorra), Apache License 2.0.
The license is included as `LICENSE-ProjectKorra.txt` and is packed into the mod jar.

## Building the jar (one time setup, about 10 minutes)

1. **Install a Java 17 JDK** if you don't have one: https://adoptium.net (Temurin 17, "JDK", Windows x64 .msi).
   During install, turn on "Set JAVA_HOME".
2. **Download the Forge MDK** from https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html
   Click "Mdk" under any 47.4.x version, and unzip it to a new folder, for example `Desktop\korraforge`.
3. **Copy this project over it.** From this zip, copy into that folder and replace when asked:
   `build.gradle`, `settings.gradle`, `gradle.properties`, `LICENSE-ProjectKorra.txt`, and the whole `src` folder.
   Delete the MDK's own `src\main\java\com\example` folder if it's still there.
4. **Build.** Open the folder, click the address bar, type `cmd` and press Enter. Then run:

   ```
   gradlew build
   ```

   The first build downloads Minecraft and Forge, so it takes a few minutes.
5. **Get the jar** from `build\libs\korraforge-2.18.9.jar`.

If the build fails, copy everything from the first line that says `error:` down and send it to me.

## Installing on the server

1. Switch the server from Arclight back to a normal Forge 1.20.1 server (47.4.x), using the same mods folder.
2. Put `korraforge-2.18.9.jar` in the server's `mods` folder **and** in the Technic client pack's `mods` folder.
   The versions must match: players with a different version (or none) can't join.
3. ProjectKorra's Spigot plugins (`plugins` folder) are no longer used.

## Commands (/b works as a short form)

| Command | What it does |
| --- | --- |
| `/bending choose <element>` | Pick air, water, earth, fire or chi (once; admins can change it) |
| `/bending bind <ability>` | Add a move to your move wheel |
| `/bending display [element]` | Show your move wheel, or the abilities of an element |
| `/bending help <ability>` | How to use an ability |
| `/bending unbind <ability>`, `/bending clear` | Take a move (or every move) off your wheel |
| `/bending toggle` | Turn your bending off or on (Ctrl+F does the same) |
| `/bending rpg ...` | Levels, menu, world events, avatar (see RPG features below) |
| `/bending who <player>` | See someone's elements and sub-elements |
| `/bending choose <element> <player>` | Admin: set a player's element |
| `/bending add <element or sub-element> [player]` | Admin: give an extra element, or a sub-element like `blood` |
| `/bending remove <player> [element or sub-element]` | Admin: take bending (or one sub-element) away |
| `/bending display <sub-element>` | Show a sub-element's abilities, e.g. `/b display ice` |

## The move wheel and the bending item (0.10.0)

Moves are no longer bound to hotbar slots. Instead:

| Key | What it does |
| --- | --- |
| **F** (hold) | Opens your move wheel (or, if you haven't chosen an element yet, the bending menu to choose one). Move the mouse toward a move and let go of F to pick it (or click it). A quick tap leaves the wheel open until you click. Right click or Esc closes it. |
| **Shift+F** | Opens the bending menu: your skill tree, your move wheel, bending on/off and Start Over. |
| **Ctrl+F** | Turns your bending off or on. |
| **Ctrl + mouse wheel** | With your bending item in hand: cycle through the moves on your wheel (up goes back, down goes forward), instead of scrolling the hotbar. |

- **Up to 15 moves** fit on the wheel. You choose what goes on it: when you unlock a move on your skill tree, add it from its bubble (or from the Wheel page of the bending menu).
- **No element yet?** F opens the bending menu so you can choose one.
- **The bending item:** each element has its own item (Airbending, Waterbending, Earthbending, Firebending, Chi Blocking). Hold it in your main hand, then left click and sneak to use the move picked on your wheel. Without it in hand you don't bend, so the rest of your hotbar is free for tools and weapons.
- Opening the wheel gives you the item if you don't have it. It can't be dropped, left in a chest or lost on death (you get it back when you respawn), and extra copies disappear.
- F replaces vanilla's "swap item with offhand". To keep swapping, give "Swap Item With Offhand" a different key in Options > Controls; the move wheel key can be changed there too (Korra Forge section).
- Old hotbar binds were moved onto the wheel automatically, in slot order.
- **Arranging the wheel (0.13.0):** click **Wheel** on the bending menu's main page (or the wheel icon on the skill tree). Your wheel is shown exactly as it looks when you hold F (middle of the screen, same colours; place 1 is the top, then clockwise). Click a move to pick it up, then click another move to swap the two. Right-click a move to take it off. Your other unlocked moves are listed on the left: click one to add it. Ctrl + scroll goes through the moves in this order too.
- **Move icons (0.11.0):** every move has its own 16x16 icon. The wheel shows each move's icon in its slice (the name of the one under your mouse shows in the center), and the bending menu uses the icons for your unlocked moves.

The bending board at the right of the screen lists the moves on your wheel: the selected one is marked with ">" and bold, and moves on cooldown are crossed out. Underneath, it tells you if bending is off or you're not holding your bending item, and shows the F keys (with a full wheel those hints make room for the moves). Use `/bending board` to hide or show it (when hidden, the selected move shows above the hotbar instead).

## Abilities

Use `/bending help <ability>` in game for full instructions. Numbers (damage, range, cooldowns, speeds) come from ProjectKorra 1.12's default config.

### Air
| Ability | How to use |
| --- | --- |
| AirBlast | Left click to push with a gust of wind |
| AirBurst | Hold sneak to charge, release to burst all around, or left click to burst in a cone |
| AirScooter | Left click to ride a ball of air; click again or sneak to stop |
| AirShield | Hold sneak for a dome that pushes creatures and deflects arrows |
| AirSpout | Left click to hover on a spout of air (up to 16 blocks); click again to stop |
| AirSuction | Left click on a spot to pull everything there toward you |
| AirSwipe | Left click for a cutting arc; hold sneak and release for a charged swipe |
| Suffocate | Hold sneak while aiming at a target to choke, slow and blind it |
| Tornado | Hold sneak to raise a tornado that follows your aim |
| AirPalm | *New in 0.8.0.* Left click to strike the first creature within 5 blocks with a palm of air |
| GaleDarts | *New in 0.8.0.* Hold sneak to spin up to 3 darts, left click to fire one at a time |
| Downdraft | *New in 0.8.0.* Sneak in the air to dive straight down and slam the ground around where you land |

### Water
| Ability | How to use |
| --- | --- |
| OctopusForm | Left click water, hold sneak to form tentacles, left click to strike |
| PhaseChange | Left click water to freeze it, tap sneak on ice or snow to melt it |
| Surge | Tap sneak on water, then left click for a wave or hold sneak for a wall (click to freeze the wall) |
| Torrent | Left click water, hold sneak to swirl it, left click to lash it out, or release sneak for a wave |
| WaterBubble | Hold sneak (or left click for 2 s) to push water away from you |
| WaterManipulation | Tap sneak on water to select it, then left click to throw it |
| WaterSpout | Over water, left click to ride a spout (up to 16 blocks); click again to stop |
| WaterLash | *New in 0.8.0.* Left click to whip a short lash of water. Needs water nearby, rain or a water bottle |
| Undertow | *New in 0.8.0.* Tap sneak at water (or the ground, using a water bottle) for a whirlpool that pulls enemies in; left click to make it erupt |

### Earth
| Ability | How to use |
| --- | --- |
| Catapult | Hold sneak on earth to charge, release to launch |
| Collapse | Left click earth to sink a column, tap sneak to sink everything around a spot |
| EarthArmor | Tap sneak on earth to pull it onto you as 4 gold hearts of armor |
| EarthBlast | Tap sneak on earth to select it, then left click to throw it |
| EarthGrab | Left click to trap the first creature a ground ripple reaches; hold sneak on a creature to drag it to you |
| EarthSmash | Hold sneak on earth and release to lift a boulder; tap sneak on it to grab and carry it; left click to launch it |
| EarthTunnel | Hold sneak to dig a tunnel where you look |
| RaiseEarth | Left click earth for a pillar, tap sneak for a wall |
| Shockwave | Hold sneak 2.5 s, release for a ring or left click for a cone |
| Tremorsense | Left click on earth to see caves below you (only you see the glow) |
| RockShard | *New in 0.8.0.* Stand on earth and left click to flick a stone from under your feet |
| Fissure | *New in 0.8.0.* Stand on earth and tap sneak to send a crack along the ground that bursts under the first enemy |
| StoneFists | *New in 0.8.0.* Stand on earth and tap sneak to coat your fists in rock for 15 s; punch with it selected |

### Fire
| Ability | How to use |
| --- | --- |
| Blaze | Left click to spread fire in an arc, tap sneak for a ring of fire |
| FireBlast | Left click for a fireball, or hold sneak 3 s and release for an explosive blast |
| FireBurst | Hold sneak to charge, release to burst all around, or left click to burst in a cone |
| FireJet | Left click to jet forward, click again to stop |
| FireShield | Hold sneak for a dome of fire, left click for a quick shield in front of you |
| HeatControl | Left click to put out fires and melt ice; hold sneak to cook held food or cool lava |
| Illumination | Left click to carry a light with you; click again to put it out |
| WallOfFire | Left click to raise a burning wall in front of you |
| FireJab | *New in 0.8.0.* Left click for a quick punch of flame in a short cone |
| Flamethrower | *New in 0.8.0.* Hold sneak to pour a stream of fire for up to 3 s |
| EmberTrap | *New in 0.8.0.* Left click a block to plant an ember that explodes when an enemy steps near (up to 3) |

### Chi (punch abilities trigger when you hit something)
| Ability | How to use |
| --- | --- |
| AcrobatStance | Left click to toggle: Speed III, Jump III, better chiblock chance |
| HighJump | Left click to leap up |
| Paralyze | Punch to freeze a target for 1.5 s |
| QuickStrike | Punch for extra damage and a chance to block chi |
| RapidPunch | Punch to start a flurry of 3 hits |
| Smokescreen | Left click to throw a smoke bomb that blinds everyone in the cloud |
| SwiftKick | Hit a target while in the air for extra damage, knockback and a chance to block chi |
| WarriorStance | Left click to toggle: Strength I, but you take 40% more damage |
| Stiletto | *New in 0.8.0.* Left click to throw a knife (10% chiblock) |
| LegSweep | *New in 0.8.0.* Punch to sweep a target's legs: heavy slowness and weakness for 3 s |
| Counter | *New in 0.8.0.* Tap sneak to brace for 1 s; the next hit is cancelled and the attacker is struck back and chiblocked |

A blocked chi stops a player from bending for 1 second (3% easier with AcrobatStance).

### Sub-elements

Every bender gets the standard sub-elements of their element automatically. Bloodbending, Blue Fire, Flight and Spiritual are special, like in ProjectKorra: an admin grants them with `/bending add blood <player>` (or `bluefire`, `flight`, `spiritual`). `/bending remove <player> ice` takes a standard one away.

| Sub-element | Who gets it | Abilities / effect |
| --- | --- | --- |
| Ice (water) | All waterbenders | PhaseChange, IceBlast, IceSpike, FrostBreath, FrostDagger |
| Healing (water) | All waterbenders | HealingWaters, RestoringMist, Purify, AquaWard, MendingWave |
| Plant (water) | All waterbenders | VineWhip, BrambleField, RootSnare, LeafStorm |
| Blood (water) | Admin grant | Bloodbending (night of a full moon only; server operators any time) |
| Lava (earth) | All earthbenders | LavaFlow |
| Metal (earth) | All earthbenders | Extraction, MetalClips; FerroControl passive: left click an iron door or trapdoor to open or close it |
| Sand (earth) | All earthbenders | Sandstorm, Quicksand |
| Lightning (fire) | All firebenders | Lightning |
| Combustion (fire) | All firebenders | Combustion |
| Blue Fire (fire) | Admin grant | Fire abilities deal 10% more damage, recharge 10% faster, and their flames burn blue |
| Flight, Spiritual (air) | Admin grant | Soar, DiveBomb; CalmingAura, SpiritProjection |

| Ability | How to use it |
| --- | --- |
| IceBlast | Tap sneak on ice to select it, left click to shoot. The ice pops up out of the surface and flies at whoever is under your crosshair. Damage 3.5, slows. |
| IceSpike | Left click ice (or someone on ice) to raise a spike under it. Tap sneak at ice/snow/water then left click to shoot a shard. Tap sneak elsewhere for spikes under everyone near you standing on ice. |
| FrostBreath | Hold sneak to breathe frost (4 s). Slows, lays snow, freezes water and traps targets in ice. Not in hot, dry biomes. |
| FrostDagger | *New in 0.8.0.* Tap sneak near water, ice or snow to form an ice blade with 3 hits. Punch with it selected to slow the target. |
| HealingWaters | Hold sneak to heal yourself, or look at someone to heal them. Needs water around you or them, or a water bottle. |
| Bloodbending | Hold sneak on a creature to control it, left click to throw. Not on bloodless mobs or other bloodbenders. |
| LavaFlow | Hold sneak to melt the ground around you into lava. Left click earth to make a lava pool, left click lava to cool it to stone. |
| Extraction | Tap sneak at an ore to pull out the metal (chance of double or triple). |
| MetalClips | Carry iron ingots. Left click to shoot clips, hold sneak at a clipped enemy to move them, left click while holding to throw. Hold sneak with nobody clipped to pull iron items to you. |
| Combustion | Tap sneak to fire, left click to detonate early. Damage 4 in a 4-block radius. |
| Lightning | Hold sneak 2.5 s until sparks gather, release to fire. Damage 4, may stun, arcs through water. |

### Passives (always on)
| Element | Passive |
| --- | --- |
| Air | Speed II and Jump Boost III; no fall damage; hunger drains at 30% speed |
| Water | Sneak in water to swim fast (unless your selected ability uses sneak); no fall damage landing on water, ice or snow |
| Earth | No fall damage from any height landing on earth, stone, ores or any other rock block (modded too, and pointed dripstone); no suffocating inside your own bent earth |
| Fire | You burn for at most 4 seconds; no fire damage while holding HeatControl or using FireJet |
| Chi | Speed I and Jump Boost I; half fall damage; hunger drains at 30% speed; bare-handed punches have a 25% chance to block a player's chi |

A chiblocked player loses their passives too until it wears off.

## Move roles (Avatar Awakens balance, 0.7.0; new moves 0.8.0)

Every move has a job, so there's a reason to use each one. Damage is in hearts at level 1 (levels and world events raise it). Each element has its own feel:
- **Air**: the most mobility and control, the lowest damage.
- **Water**: steady and versatile, with hard ice hits.
- **Earth**: slow, tough and hard-hitting.
- **Fire**: the most damage, sets things alight, and the big moves have long cooldowns.
- **Chi**: fast melee with debuffs.

**Air**

| Move | Role | Damage | Cooldown |
| --- | --- | --- | --- |
| Stiletto | Starter: thrown knife, 10% chiblock | 1.5 | 1 s |
| LegSweep | Setup: heavy slow and weakness | 1 | 8 s |
| Counter | Defence: cancel a hit, strike back, chiblock | 2 | 10 s |
| FireJab | Starter: short cone, sets on fire | 1 + burn | 0.5 s |
| Flamethrower | Sustained stream | 0.5 four times a second + burn | 6 s |
| EmberTrap | Traps: up to 3 hidden embers | 2 + burn | 4 s |
| RockShard | Starter: quick stone flick | 1.5 | 0.7 s |
| Fissure | Line attack: launch and slow | 2 | 5 s |
| StoneFists | Melee buff: hard punches, big knockback | 1.5 + punch | 20 s |
| WaterLash | Starter: short whip | 1.5 | 0.8 s |
| Undertow | Control: whirlpool pull, then erupt | 2 | 8 s |
| FrostDagger | Melee: 3 icy hits that slow | 1.5 + punch | 10 s |
| AirPalm | Starter: quick close-range hit | 1 | 0.8 s |
| GaleDarts | Ranged: 3 fast darts | 1 each | 4 s |
| Downdraft | Area slam from the air | 1.5 | 6 s |
| AirSwipe | Main damage (charge for up to 3x) | 1.5 (up to 4.5) | 1.5 s |
| AirBurst | Area burst | 1 each | 5 s |
| Suffocate | Control: slows, blinds, chokes | 1 per second | 10 s |
| AirBlast | Utility: push, put out fire | none | 0.5 s |
| AirSuction | Utility: pull | none | 0.5 s |
| Tornado | Control: lift and fling | none | none |
| AirShield | Defense | none | none |
| AirScooter, AirSpout | Mobility | none | 7 s / none |

**Water**

| Move | Role | Damage | Cooldown |
| --- | --- | --- | --- |
| WaterManipulation | Quick, reliable shot | 1.5 | 1 s |
| IceBlast | Hardest single hit, slows (needs ice) | 3.5 | 3 s |
| IceSpike (spike) | Burst: launches and slows | 3 | 3 s |
| IceSpike (field) | Hits everyone around you on ice | 1.5 each | 4 s |
| IceSpike (shard) | Quick poke | 0.5 | 0.5 s |
| Torrent | Steerable whip, up to 3 targets; its wave hurts everyone around you | 2 per target (wave 1) | 2 s |
| OctopusForm | Close-range brawler | 1.5 per lash | 0.6 s |
| Surge | Crowd control: big knockback, wall blocks arrows | 1 (wave) | 0.5 s |
| FrostBreath | Control: slows, freezes in ice | 0.25 per hit | 14 s |
| Bloodbending | Control | none | 3 s |
| HealingWaters | Healing | none | none |

**Earth**

| Move | Role | Damage | Cooldown |
| --- | --- | --- | --- |
| EarthBlast | Main shot: rip a block out, hold it floating in front of you, throw it (aims at whoever is under your crosshair) | 3 | 1.5 s |
| Shockwave | Area burst (charge) | 2.5 each | 6 s |
| EarthSmash | Hardest hit | 2.5 to 5 | 6 s |
| MetalClips | Control: drag, throw, crush | 1.5 per clip, crush 1 | 0.6 s per clip, 6 s after |
| EarthGrab | Control: trap or drag | none | 5 s |
| LavaFlow | Zone control | lava | 10 to 20 s |
| RaiseEarth, EarthArmor | Defense | none | 0.5 s / 7.5 s |
| Catapult | Mobility | none | 7 s |
| Collapse, EarthTunnel, Tremorsense, Extraction | Utility | none | short |

**Fire**

| Move | Role | Damage | Cooldown |
| --- | --- | --- | --- |
| FireBlast | Main shot, sets on fire | 2 + burn | 1.5 s |
| FireBlast (charged) | Explosion | 2 to 4 each | 4 s |
| FireBurst | Area burst, sets on fire | 1.5 each + burn | 6 s |
| Lightning | Heavy hit, may stun, arcs | 4 | 4 s |
| Combustion | Sniper: long-range explosion | 5 each | 12 s |
| WallOfFire | Zone control | 1 every 0.5 s | 11 s |
| Blaze | Zone control | fire | 0.5 s |
| FireShield | Defense | burns | 0.5 s |
| FireJet | Mobility | none | 7 s |
| HeatControl, Illumination | Utility | none | none |

**Chi**

| Move | Role | Damage | Cooldown |
| --- | --- | --- | --- |
| QuickStrike | Quick jab, 10% chiblock | 1.5 + punch | 1 s |
| SwiftKick | Heavy flying kick, 25% chiblock | 2.5 + punch | 3 s |
| RapidPunch | Burst: 4 punches | 1 each (4 total) | 5 s |
| Paralyze | Control: freeze 2.5 s | none | 12 s |
| Smokescreen | Utility: blind | none | 15 s |
| HighJump | Mobility | none | 3 s |
| WarriorStance, AcrobatStance | Stances | none | none |

**Combos**

| Combo | Damage | Cooldown |
| --- | --- | --- |
| FireKick | 2.5 | 6 s |
| FireSpin | 2 each + big knockback | 5 s |
| FireWheel | 3 + burn | 6 s |
| JetBlaze | 2 + burn | 6 s |
| EarthPillars | 2 each + launch | 8 s |
| AirSweep | 1.5 each + big knockback | 6 s |
| IceBullet | 1 per shard, up to 30 | 10 s |
| Twister, AirStream, EarthDome, JetBlast, Immobilize | Control or mobility | 6 to 15 s |

## New moves (0.8.0)

Fifteen Avatar Awakens originals, three per element. Each element's first move is now a **starter attack** that unlocks at level 1, so new benders have a real attack from the start:

| Element | Starter (level 1) | Other new moves |
| --- | --- | --- |
| Air | AirPalm | GaleDarts, Downdraft |
| Water | WaterLash | Undertow, FrostDagger (ice) |
| Earth | RockShard | Fissure, StoneFists |
| Fire | FireJab | Flamethrower, EmberTrap |
| Chi | Stiletto | LegSweep, Counter |

The new moves are spread through each element's unlock order (see `[Leveling.Order]`). A server with an older `korraforge-rpg.toml` gets them slotted in automatically, right after the move they follow in the built-in order, so you don't need to edit the config.

## Utility moves (0.9.0)

Twenty utility moves, four per element, so every element can light the way, get around and survive on its own. They unlock at **fixed levels: the first of each element at level 8, then 9, 10 and 11**. They don't take a place in the normal unlock order, so every other move still unlocks at exactly the same level as before (levels 8 to 11 can unlock two moves at once).

**Placed blocks** (lights, amethyst, ice paths, bridges, clouds) are temporary: they vanish on their own (5 minutes, clouds 10 seconds), and mining one just removes it, with no drops. Each player has a cap (8 lights, 4 flares, 6 glowsticks, two ice paths and two bridges at a time); placing one more puts out the oldest.

| Level | Air | Water | Earth | Fire | Chi |
| --- | --- | --- | --- | --- | --- |
| 8 | AirLantern | Glowwater | Geode | Flare | Glowstick |
| 9 | CloudStep | Riptide | EarthSurf | FlameHop | Grapple |
| 10 | Breeze | GlacierSteps | EarthBridge | Kiln | WallClimb |
| 11 | AirPocket | Irrigate | OreSense | Evaporate | Meditate |

| Move | How to use |
| --- | --- |
| AirLantern | Left click to hang an invisible light in the air (faint sparkle). Up to 8, 5 minutes each |
| CloudStep | Tap sneak in midair for a 3x3 cloud to stand on (10 s). 3 steps, then touch real ground to recharge |
| Breeze | Tap sneak to sweep every dropped item and XP orb within 12 blocks to you |
| AirPocket | Hold sneak underwater (up to 30 s): your air stays full, and so does everyone's within 3 blocks |
| Glowwater | Left click to set a glowing orb of water as a light, in the air or underwater. Needs water access* |
| Riptide | Hold sneak to gather water (up to 1.5 s), release to fling yourself where you look. Lands safely. Needs water access* |
| GlacierSteps | Left click for a 10-block path of packed ice: look level for a bridge, up for stairs, down to go down. Works over lava. Needs water access* |
| Irrigate | Tap sneak to water the farmland around you (radius 4) and grow every crop up to 2 stages. Needs water access*. Cooldown 20 s |
| Geode | Left click stone or earth to turn it into glowing amethyst (not ores). Up to 8, 5 minutes each |
| EarthSurf | Stand on earth and tap sneak to surf the ground fast where you look; tap sneak again to stop (up to 10 s). Climbs one-block steps and rides down drops |
| EarthBridge | Stand on earth at an edge and tap sneak: a bridge grows straight ahead, up to 12 blocks or until it reaches land |
| OreSense | Stand on earth and tap sneak: ores within 8 blocks glow through the walls for 6 s, only for you |
| Flare | Left click to throw a flare that sticks and lights the area; creatures within 12 blocks of it glow. Up to 4 |
| FlameHop | Tap sneak on the ground to pop ~5 blocks up, or sprint first to hop forward. Lands safely |
| Kiln | Hold something smeltable in your main hand and hold sneak: smelts one every 1.5 s for half a drumstick of hunger |
| Evaporate | Tap sneak at water (or while in it) to boil it away in a 3-block radius for 5 minutes |
| Glowstick | Left click to throw a glowstick that lights where it lands, underwater too. Up to 6 |
| Grapple | Left click a block up to 20 blocks away to reel yourself to it. Tap sneak to let go. Lands safely |
| WallClimb | Face a wall and hold sneak to climb it (up to 4 s); you pull yourself over the top |
| Meditate | Stand still and hold sneak: half a heart and a point of hunger every 2 s, for you and players within 3 blocks. Moving or getting hit breaks it |

\*Water access: water within 8 blocks, rain, or a water bottle (not used up).

## Sub-element moves (0.12.0)

Twenty-four moves for the sub-elements. They unlock at **fixed levels from 14 up**, never more than 2 new moves per level for an element, so every other move still unlocks exactly where it did. You only see the ones for sub-elements you have.

| Sub-element | Move | Level | How to use |
| --- | --- | --- | --- |
| Healing | RestoringMist | 14 | Tap sneak: a mist (radius 5) heals every player in it 2 hearts over 5 s. Water access |
| Healing | Purify | 15 | Tap sneak: cleanse poison, wither, slowness, blindness, hunger etc. and fire from the player you look at, or yourself. Water access |
| Healing | AquaWard | 16 | Tap sneak: a water shell absorbs 3 hearts for 15 s on the player you look at, or yourself. Water access |
| Healing | MendingWave | 17 | Left click: a rolling wave heals players 1.5 hearts and pushes creatures back (1 heart). Water access |
| Plant | VineWhip | 14 | Left click near plants: vine lash, 1.5 hearts, yanks the target to you (8 blocks) |
| Plant | BrambleField | 15 | Tap sneak on grass/dirt: thorny bushes around you (radius 4, 10 s) slow and prick others, not you |
| Plant | RootSnare | 16 | Left click a creature on soil: roots hold it in place 2 s (1 heart) |
| Plant | LeafStorm | 17 | Hold sneak near plants: razor leaves around you (radius 4), half a heart every half second, up to 4 s |
| Lava | Eruption | 14 | Tap sneak at the ground: magma geyser (radius 3), 3 hearts, burning, launches; ground turns to magma 10 s |
| Lava | MoltenShot | 16 | Stand on earth, left click: lava ball, 2.5 hearts + burning, small lava splash for 3 s |
| Metal | Shrapnel | 15 | Uses an iron nugget. Left click: cone of shards (6 blocks), 1.5 hearts each |
| Metal | MetalCable | 17 | Needs an iron ingot (kept). Left click a creature to yank it in, or a block to reel yourself there |
| Sand | Sandstorm | 16 | Hold sneak on sand: storm around you (radius 4), blinds, half a heart per second, up to 5 s |
| Sand | Quicksand | 17 | Left click sand/dirt/gravel: quicksand (radius 2, 5 s) bogs others down, no jumping |
| Lightning | StormCall | 14 | Hold sneak 4 s (2 s in rain), release: lightning where you look, 5 hearts + stun in radius 3 |
| Lightning | StaticCharge | 15 | Tap sneak: 8 s of static; melee attackers get shocked (2 hearts), your punches add 1 heart |
| Combustion | ChainReaction | 14 | Left click: a charge that sets off five blasts in a cross, 2 hearts each |
| Combustion | BlastJump | 15 | Tap sneak: explosion under you launches you where you look; safe landing |
| Blue Fire* | AzureWave | 16 | Tap sneak: ring of blue fire out to radius 5, 2.5 hearts + burning |
| Blue Fire* | BlueComet | 16 | Left click: dash forward in blue flame, 2 hearts + burning to everyone you pass |
| Flight* | Soar | 14 | Tap sneak: fly freely for 10 s (left click to land early) |
| Flight* | DiveBomb | 15 | Tap sneak 3+ blocks up: dive and slam (radius 4), harder from higher |
| Spiritual* | CalmingAura | 14 | Tap sneak: hostile and angry mobs within 8 blocks stop attacking for 6 s |
| Spiritual* | SpiritProjection | 15 | Tap sneak: leave your body as a spirit (spectator) for 10 s, up to 40 blocks; a hit on your body snaps you back |

\*Admin-granted sub-elements. Bent blocks (brambles, magma, quicksand) can't be harvested or used, and vanish on their own.

## Bottlebending

Waterbenders can carry water in water bottles, like in ProjectKorra:
- **WaterManipulation**: left click with no water selected to shoot water from a bottle.
- **Torrent** and **OctopusForm**: hold sneak with no water selected to use a bottle.
- **Surge**: hold sneak with no water in sight to raise a wall from a bottle.
- **HealingWaters**: works anywhere if you carry a water bottle.

When a water move ends, the water flies back to you and refills an empty glass bottle in your inventory (one at a time, within 30 blocks).

## Combos

Combos trigger on their own when you do their steps in order (within 10 seconds) with the right moves selected. They aren't bound to a slot, but you need every move in the sequence bound, so they open up as you level. See them in game with `/bending display <element>`, `/bending help <combo>`, or the Combos book at the top of your skill tree.

| Combo | Element | Steps | Effect |
| --- | --- | --- | --- |
| Twister | Air | AirShield (tap sneak) > Tornado (press sneak) > AirBlast (left click) | A cyclone travels 16 blocks along the ground and sucks up whatever it passes. Cooldown 10 s |
| AirStream | Air | AirShield (hold sneak) > AirSuction (left click) > AirBlast (left click) | Keep holding sneak and aim: a stream of air carries whatever it catches for 4 s. Cooldown 7 s |
| AirSweep | Air | AirSwipe (left click) > AirSwipe (left click) > AirBurst (press sneak) > AirBurst (left click) | Then sweep your aim: 30 gusts follow it. Damage 3, big knockback. Cooldown 6 s |
| IceBullet | Water (Ice) | WaterBubble (tap sneak) > IceBlast (hold sneak, looking at water) | Water wraps around you as a shell of ice; left click (or right click a block) with IceBlast to shoot shards. Damage 2, up to 30 shards in 10 s. Cooldown 10 s |
| EarthDomeSelf | Earth | RaiseEarth (right click a block) > Shockwave (right click a block) | A ring of earth rises around you |
| EarthDomeOthers | Earth | RaiseEarth (right click a block) > Shockwave (left click) | A ripple runs along the ground and traps the first creature it reaches in a ring of earth. Cooldown 10 s (shared) |
| EarthPillars | Earth | Shockwave (tap sneak) > Shockwave (press sneak) > Catapult (release sneak) | Pillars throw up everyone within 9 blocks standing on earth. Damage 2. Also triggers when you land from 12+ blocks with Catapult selected. Cooldown 8 s |
| FireKick | Fire | FireBlast: left click, left click, press sneak, left click | An arc of fire from your feet. Damage 3. Cooldown 6 s |
| FireSpin | Fire | FireBlast (left click) x2 > FireShield (left click) > FireShield (tap sneak) | A ring of fire with big knockback. Damage 3. Cooldown 5 s |
| FireWheel | Fire | FireShield (hold sneak) > right click a block twice > switch to Blaze > release sneak | A wheel of fire rolls 20 blocks along the ground. Damage 4 and burns. Cooldown 6 s |
| JetBlast | Fire | FireJet (tap sneak) x2 > FireShield (tap sneak) > FireJet (left click) | Your FireJet goes faster (1.2) and lasts 5 s. Cooldown 6 s |
| JetBlaze | Fire | FireJet (tap sneak) x2 > Blaze (tap sneak) > FireJet (left click) | A longer FireJet that leaves a scorching trail. Damage 4 and burns. Cooldown 6 s |
| Immobilize | Chi | QuickStrike > SwiftKick > QuickStrike > QuickStrike (punching your target) | Freezes your target for 3.5 s. Cooldown 15 s |

"Tap sneak" means press and release it.

## The Spirit Realm, part 1 (1.5.0 - 2.0.0)

- **Spirit Pedestal**: amethyst shard over polished deepslate / gold block / polished deepslate over three polished
  deepslate. Right-click with a finished artifact to set it on; only the one who placed it can take it back or break
  the pedestal under it. The artifact floats above it.
- **The rift**: four pedestals north, east, south and west of one spot (all 2 or all 3 blocks out), holding one
  artifact of each element, open a rift in the middle (it needs 2 clear blocks). It closes as soon as that stops being
  true. Anyone's artifacts count.
- **The realm** (`korraforge:spirit_realm`): overworld-shaped land in endless twilight, three biomes (Spirit Wilds,
  Mirror Lakes, Fog Barrens). No mobs yet.
- **Arriving and leaving**: every rift leads to the Arrival Stone at 0, 0. Its rift takes you back to the rift you came
  through. If that rift has closed you are stranded (2.0.0) until it's reopened or you find a Spirit Gate.
- **Spirit Shrines and Spirit Gates** (2.0.0): small open shrines scattered through the realm
  (`korraforge:spirit_shrine`, findable with /locate or the Explorer's Compass), each around a teal Spirit Gate. Stepping
  through comes out at the same coordinates in the overworld; the first use raises a matching gate there and everyone
  is told where. After that anyone can walk between the two gates, either way, without artifacts. Gates can't be broken.
- **Advancements** (2.0.0, a Korra Forge tab): A Piece of the Past (first artifact, whole or broken) and Beyond the
  Veil (enter the realm). Each opens more of the Bending Guide and says so in chat.
- **Guide stages**: with a first artifact, Items > Artifacts adds how to fix each one, and the Spirit Realm tab shows The
  Rift. After entering the realm it adds The Realm and Spirit Gates.
- Still to come: spirits, more dungeons, the four mega dungeons and Avatar spirits, and extra elements.

## The Spirit Realm, part 2 (2.1.0)

**Spirits** (spawn in the realm's biomes; eggs in the creative tab)
- **Lantern Wisp** (friendly): right-click and it leads you to the nearest shrine, library or nest, flying ahead while
  you keep within about 9 blocks and waiting when you don't. Right-click again to stop it.
- **Moss Elder** (friendly): trades Bending Essence (plus amethyst for the better things) for Novice and Master
  scrolls, tier I necklaces and special relics. Five trades each, restocked daily. One you've traded with never despawns.
- **Hollow Shade** (hostile): 24 health, hits for 5 and gives Darkness for 4 s. Calming Aura (anywhere in its area) or
  Purify (aimed at it) soothes it for good: it turns pale and gentle, and the bender gets 12 bending XP. Hit a soothed
  shade and it turns dark again.
- **Mirror Bender** (hostile): 34 health, fists only until a bender hits it; then it bends that player's element back
  (a water, fire, earth or air bolt), switching whenever a bender of another element hits it. Drops that element's
  Bending Essence (none if it never mirrored anything).

**Places** (`/locate structure korraforge:...`, the Explorer's Compass, or follow a wisp)
- **Spirit Shrine** (`spirit_shrine`): the Spirit Gate is now sealed. Four wind chimes play a sequence; repeat it to
  open the seal. The puzzle resets after a day unless someone has gone through the gate, which keeps it open for good.
- **Echo Library** (`echo_library`): walking in wakes its keepers (2 Hollow Shades and a Mirror Bender, 3 shades on
  Hard) and seals the door and vault until they're beaten or soothed. Two chests of scrolls: Novice always, Master
  45%, Grandmaster 10%.
- **Shade Nest** (`shade_nest`): the same fight around a caged hoard: tier II/III necklaces and special relics.

**Also**: Guard Spawners in the Spirit Realm call spirits whatever their theme; the guide's Spirit Realm tab gains
Spirits and Places pages (after entering the realm).

## Putting the Focus Away (1.4.32-1.4.35)

With your own element's finished artifact on you (inventory, Artifact slot, offhand or chest), throwing the bending
focus (Q) gets rid of it. It comes back within 10 s if you no longer have the artifact, or when you press F while the
artifact is in the Curios Artifact slot (nowhere else counts). The artifact's +20% counts whenever it's on you.

## Fixes (1.4.30-1.4.31)

- A mount catching up to its owner only appears where it fits (no more bison inside buildings); tamed mounts never
  suffocate in walls.
- Getting off the Cloud Bison in the air puts you on its back at once.

## Mount Satchel (1.4.27)

Crafted from string (top middle), an ender pearl (middle) and five leather (around and below). Right-click one of
your tamed mounts with it to pick it up (riders get off; its chest, saddle, armor, name and health come along).
Right-click the ground to let it out (it needs room). One mount per satchel; a full satchel shimmers and shows the
mount's name. Satchels and whistles don't stack, so they fit in a Tool Belt (1.4.29). Only the owner can pick a mount up.

## Mount Whistle (1.4.25-1.4.26)

Crafted from copper (bottom left), a bone (middle) and string (top right), diagonally. Use it and the closest of your
tamed mounts in this dimension travels to you, however far away: it stands up, drops any riders and walks there (the
Cloud Bison flies, high over the land, then lands beside you). Its area stays loaded around it on the way, even where
no one is. It gives up after 10 minutes, or if you ride, sit or leave the dimension. 3 s cooldown. A mount is found
once it has been loaded since 1.4.25 (it reports where it is every 2 s).

## Mounts Grow With Their Owner (1.4.23)

A tamed mount's bending move uses its owner's overall bonuses (the Total column of Stat Bonuses: skill tree, relics,
held artifact, world events) for damage, cooldown, range, knockback and how long its slow or burn lasts. Wild mounts,
and mounts whose owner is offline, use the base numbers.

## Mount XP (1.4.22)

Killing a mount gives the killer bending XP, like killing a bender: 15 for a grown mount, 5 for a baby.

## Stat Bonuses (1.4.12)

A spyglass button on the skill tree's top bar opens **Stat Bonuses**: every bonus to that element's moves right
now (damage, healing, cooldown, charge time, range, radius, duration, speed, knockback), split by where it comes from
(skill tree boosts and milestones, worn relics, the held artifact, world events) with the total. A move's own rank is
on top of this (its bubble shows its numbers).

## Fixes (1.4.8-1.4.12)

- 1.4.12: dedicated servers start again (the Bending Guide and artifacts no longer load client screen code on the server).

- The new Spirit Anvil model and screen actually ship now (1.4.7 still had the old ones), and the Artifact slot
  shows up in the Curios inventory.
- Special relics are far more common: 1 in 5 normal chests, half of vault chests, and always one in the boss chest.
- Updraft vents lift only over the vent block, so you can step off at the top; crouch to sink back down.
- Air Temple boss room: no pillar in the middle of the doorway.
- The boss chest only appears once the temple's boss is beaten the first time (1.4.12).
- Spirit Anvil screen: the slots and text sit higher, clear of the inventory.
- Icy Ruins: the tower stair has headroom (a stairwell opening in the top landing) and is 2 wide; the Flooded
  Passage's ice is level with the doors.
- All temples are brighter: more ceiling lights and lights set into the walls.
- Tide Gourd: hold V for Water Jet (like Fire Jet), 6 s, refilled in water or rain; free and fast underwater.
- Air Glider: 3 rocket boosts, then 20 s to recharge.

## Fixes (1.4.7)

- Mounts sit and stand properly again (Shift + right-click with the main hand).
- Bosses only heal and go home after 30 s with no player within 48 blocks (creative players count too).
- Underground Grove: buried deep, with a stair and great tree built when a player first comes near; maze walls reach
  the ceiling; a new sealed Brute Den; fewer chests; every room overgrown.
- No essence in any temple chest.
- New Spirit Anvil model and screen; necklaces have their full cord.
- Sky Charm: release jump in mid-air, then press again to double jump. Tremor Charm works on any ground.

## Bending Guide (1.4.1)

Every player gets a Bending Guide the first time they join (craft another: a book + any Bending Essence). Right-click
it for a book with six tabs: Bending (the five arts, passives, the skill tree, every move), Mounts, Other Benders,
Dungeons, Items, and Spirit Realm (coming soon). It shows live models of the creatures and the recipes, and keeps a
few secrets (boss moves, exact numbers) for players to discover.

## Temple bosses and bending artifacts (1.4.0)

Each temple's boss waits in its boss room on the first visit. After that, use 10 of the temple's Bending Essence on
the Summoning Altar to call it again (one at a time). Bosses drop no essence, only their artifact piece, a relic
(a special relic of their element, or a Tier II-III necklace) and lots of XP.

| Boss | Moves (phase 1 / from 2 / 3) | Drops |
|---|---|---|
| The Storm Abbot (floats) | Tornado, Blade Gale / Gale Dive, Suffocate / Eye of the Storm (+2 Gale Drifters) | Incomplete Air Glider |
| The Tide Matron | Torrent, Tidal Surge / Ice Spike Field, Frost Prison / Healing Waters (hit her to stop it) | Cracked Tide Gourd |
| The Cinder Tyrant (fireproof) | Lightning (break line of sight), Fire Wheel / Combustion, Jet Dash / Eruption | Smoldering Sun Gauntlets |
| The Root King | Boulder Toss, Fissure / Seismic Stomp (jump it), Stone Armor (break 3 plates) / Root Grasp (+2 Quarry Brutes) | Sleeping Earth Totem |

Boss bar, three phases (2/3 and 1/3 health), knockback immune, chiblock stuns only 1 s, +50% health per extra
player nearby. If everyone leaves, the boss heals and goes back to its altar. Spawn eggs are in the creative tab.

**Artifacts** (complete the boss drop at a crafting table; only that element's benders can use them):
- In hand: bends like the Bending item. Carried or worn (anywhere on you): +20% to every aspect (damage, range, cooldown, speed...) of your bending, also when you bend with the focus (1.4.33).
- Ctrl + right-click: into the **Artifact** slot (Curios; one shared slot). The Artifact key is **V**.
- Air Glider (String / Phantom Membrane / Leather): an unbreakable elytra (from the Artifact slot this uses Caelus,
  which the pack has; it also works as a chestplate). V while gliding: rocket boost, 3 boosts then 20 s to recharge.
- Tide Gourd (String / Nautilus Shell / Prismarine Crystals): water that never runs dry for bottlebending, Water
  Breathing. Hold V: Water Jet (like Fire Jet) for 6 s, refilled in water or rain; free and fast underwater.
- Sun Gauntlets (Blaze Rod / Magma Cream / Gold Ingot): lava can't hurt you and you see clearly in it; attackers
  catch fire. Hold V: Fire Jet flight, overheats after 6 s, cools on the ground.
- Earthshaker Totem (Amethyst Shard / Iron Block / Polished Deepslate): tremorsense outlines of creatures within 24
  blocks while on the ground, no fall damage onto earth. Hold V on earth: Earth Surf.

## Elemental temples, scrolls and relics (1.3.0)

Four randomized dungeons, one per element. Each is built from room pieces joined at random (9-11 rooms): an
entrance, three main rooms, side rooms, and a boss room at the end. Explorer's Compass lists them under Korra Forge.

| Temple | Where | Getting in |
|---|---|---|
| Floating Air Temple | Jagged/Frozen/Stony Peaks, Windswept Hills, Meadow | (2.8.0: a big sky citadel, see below.) A tower stair climbs from the ground up to it |
| Frozen Icy Ruins | Frozen Ocean, Deep Frozen Ocean, Ice Spikes, Snowy Beach | (2.9.0: a big buried palace, see below.) Climb the ladder up the broken ice tower, then the stair down inside |
| Nether Magma Dungeon | Basalt Deltas, Nether Wastes, Crimson Forest | An obsidian gate on the lava sea (y 32) |
| Underground Grove Dungeon | Forests, Dark Forest, Birch Forest, Jungle, Lush Caves, Dripstone Caves | (2.10.0: a big buried temple, see below.) Buried deep (its upper floor near y 16). A great hollow tree marks it; inside, a root stair spirals down to the Gate Hall |

- **Fight rooms**: a Guard Spawner in the floor calls up the room's guards (that element's bender mob, plus a vanilla
  mob) and the Elemental Seals in the doorways close until all are beaten. In temples, Gale Drifters fight too.
  Guards come back a day later (when nobody is around). Peaceful: no guards.
- **Puzzles** open their seals when solved, using vanilla things anyone can do: Wind Chimes / Braziers (repeat the
  order they show), levers (lit block above a lever = ON), Frozen Fountains (fill the cauldrons; buckets in the
  barrel), and Stone Pillars (levers wake a Sleeping Stone bridge over a pit). Puzzles reset a day later.
- **Hazards**: broken sky bridges with gust vents, a flooded passage with air pockets, a fire vent bridge over lava,
  a collapsing tunnel, magma halls.
- **Loot**: normal chests (barrels in the Icy Ruins) with loot tables, so Lootr gives each player their own. Chests
  never hold Bending Essence (1.4.7): essence only comes from bender mobs.
- **Boss room**: the Summoning Altar and the boss (see 1.4.0). The boss chest appears when the boss is first beaten.

### Bending Scrolls

Each is for one move, picked at random when the chest is opened (60% the temple's element). Only that element's
benders can read one; trade the rest. Right-click to read. Scroll ranks are kept when you reset your tree (lost if
you Start Over).
- Novice Scroll: +1 rank, free (no points, skips the tree path). Up to rank 5.
- Master Scroll: rank 6 (needs rank 5). Grandmaster Scroll: rank 7 (needs rank 6). Each rank past 5 is another
  step of damage and cooldown.

### Relics (Curios slots, or the offhand)

- **Necklaces** (Tide Pearl, Ember Heart, Root Stone, Wind Charm), Tier I-III: +5/10/15% per aspect for that
  element's bending (Water Reach: +2/3/4 blocks). Craft Tier I from String, Copper and the element's essence;
  upgrade with Gold (II) and Diamonds (III), keeping its aspects. Fuse two of the same element and tier in a
  **Spirit Anvil** (anvil + one of each essence around it) for 30 levels: up to 3 aspects, no duplicates.
  Only work for benders of their element. The same aspect doesn't stack: the best counts.
- **Special relics** (anyone can wear): Ring of the Deep (Water Breathing), Current Bracelet (Dolphin's Grace),
  Rain Sash (heals in water/rain), Moon Charm (+15% waterbending damage at night, +25% full moon), Ring of Embers
  (Fire Resistance), Sun Bracelet (+15% firebending by day), Hearth Belt (no freezing, slower hunger), Phoenix
  Charm (cheats death, 10 min recharge), Ring of Stone (Resistance on earth), Miner's Bracelet (Haste),
  Deepsight Belt (Night Vision), Tremor Charm (nearby hostiles glow while you stand on earth), Feather Ring (no fall
  damage), Gale Bracelet (Speed), Cloud Belt (Jump Boost), Sky Charm (double jump).
- Without Curios installed, relics work from the offhand only.

## Bending mounts (1.2.0)

Four peaceful animal companions, one per element. Wild ones never attack first; hurt one and it (and its herd) fights back with its move.

| Mount | Health | Special ability (switch on/off in its menu) | Defense move | Food |
| --- | --- | --- | --- | --- |
| **Cloud Bison** (air) | 30 hearts | **Flying**: look where you want to go and move forward; hold jump to rise, look down to sink. Carries its owner + 3 friends (friends right-click a saddled bison its owner is riding). Like a Happy Ghast, a grown bison is solid: you can stand on its back and it carries you along as it walks or flies. No fall damage. | Tail Gust: wide push, 1 heart (6 s) | Hay Bale |
| **Tundra Hound** (water) | 22 hearts | **Surface swimming**: on, it races along the surface; off, it dives and walks the bottom (hold jump to rise). Fastest mount, jumps high, riders breathe underwater. | Ice Spray: 1.5 hearts + Slowness (6 s) | Raw Cod or Raw Salmon |
| **Burrow Badger** (earth) | 26 hearts | **Mining**: digs a 3x3 tunnel as you ride forward (look down to dig down, up to dig up). Ores drop, everything else it digs is deleted. It only digs natural ground (stone, dirt, sand, gravel, ores...), never builds. Ores within 8 blocks glow through walls for its rider. No fall damage. | Earth Ripple: ring around it, 2 hearts + knockback (8 s) | Glow Berries |
| **Cinder Rhino** (fire) | 28 hearts | **Lava walking**: walks on lava. Fireproof; its riders can't burn; never slowed by soul sand. | Fire Snort: fireball, 2 hearts + burns 3 s (5 s) | Crimson Fungus |

- **Taming:** feed it its food (1 in 3 chance each time; hearts when it works).
- **Sit / stand:** sneak + right-click. Standing, it follows you (teleporting if left far behind), fights hostile mobs near you, and turns on whoever hurts you.
- **Riding & gear:** right-click with a vanilla Saddle, Chest or its armor to put them on. Right-click to ride once saddled (before that, right-click opens its inventory). **E** while riding: its menu (saddle, armor and chest slots, plus its ability ON/OFF button). **R** while riding (change it under Controls): its defense move where you look.
- **Healing:** its food, or waterbending healing moves.
- **Breeding:** feed two tamed adults at full health. The baby is tamed to you straight away; babies grow up in about 20 minutes (feeding speeds it up) and have no defense move and no armor until then.
- **Where:** wild herds (Cloud Bison: Windswept Hills, Meadow, Jagged/Stony Peaks; Tundra Hound: Snowy Plains, Ice Spikes, Snowy Taiga, Snowy Beach; Burrow Badger: Lush and Dripstone Caves, Savanna, Badlands; Cinder Rhino: Basalt Deltas, Crimson Forest, Nether Wastes, Badlands). Each bender mob also has a 20% chance to spawn with a wild mount of its element.
- **Chest:** 15 slots for every mount (the vanilla horse menu can't show more, so the Bison's bigger chest from the design isn't in yet).

### Mount armor

Made at a crafting table from its element's Bending Essence and diamonds (5 essence + 2 diamonds):

```
.  .  D
E  E  D
E  E  E
```

Only adults can wear it, and each mount only takes its own armor. Every piece gives **+11 armor** and a boost:

| Armor | Boost |
| --- | --- |
| Cloud Bison Armor | Tailwind: flies 25% faster; riders who get off in the air take no fall damage |
| Tundra Hound Armor | Riptide: swims 25% faster; heals 1 heart every 4 s in water |
| Burrow Badger Armor | Bedrock Hide: immune to knockback; digs 30% faster |
| Cinder Rhino Armor | Ember Hide: sets attackers on fire for 4 s; Fire Snort recharges 30% faster |

**Korra Forge creative tab:** every Korra Forge item is in one tab now: the Bending Essences, the mount armor, and spawn eggs for the bender mobs and the mounts.

## Bending mobs (1.1.0)

Version 1 is the mob update. Four rogue benders, one per element, fight with their element's moves. They're mid-tier: tougher than a zombie, about a vindicator or witch.

| Mob | Health / Armor | Moves | Spawns |
| --- | --- | --- | --- |
| **Riptide Raider** (water) | 16 hearts / 3. Heals 1 heart every 2 s in water, swims fast, carries a water pouch. | WaterLash, WaterManipulation, Undertow (pulls you toward it), FrostDagger (3 daggers that slow) | Beaches, rivers and Stony Shore, on the surface with water within 4 blocks. Groups of 1-2. |
| **Ember Zealot** (fire) | 15 hearts / 2. Immune to fire and lava; its fire is 30% weaker in rain or water. Its punches set you alight. | FireJab, FireBlast, Blaze (arc of fire, burns 6 s), FireJet (jets away when you get close) | Nether Wastes, Basalt Deltas, Crimson Forest; Overworld caves below y 0 with lava within 6 blocks. Groups of 1-2. |
| **Quarry Brute** (earth) | 22 hearts / 8. Slow, resists 60% of knockback, has to stand on earth to bend. | RockShard, EarthBlast, EarthGrab (holds you up to 5 s; swing 3 times to break out), Shockwave (charged ring) | Plains, Sunflower Plains, Savanna, Savanna Plateau, Meadow, Badlands, on earth under the sky. Alone. |
| **Gale Drifter** (air) | 13 hearts / 1. Fast, no fall damage, dodges 25% of arrows. **Pacifist:** never attacks first; hit it and it (and its group) fights back. | GaleDarts (3 darts that slow), AirSwipe, AirBlast (strong push, no damage), Downdraft (ring of air around it) | Windswept biomes, Jagged/Stony/Frozen Peaks, Snowy Slopes, and anywhere under the sky above y 120. Groups of 1-2. |

They spawn day or night (they're people, not night creatures); the three hostile ones don't spawn on peaceful.

- **Ranks:** each mob spawns at rank I, II or III (1-3 points in its moves, the most a mob gets): Easy I, Normal I-II, Hard II-III. The rank is part of its name ("Ember Zealot II"). Each rank works like a player's: +60% damage, -8% cooldown, +8% range per rank past I.
- **Fair fights:** mob cooldowns are twice a player's, they wait at least 1 s between moves, and every move is telegraphed for half a second (particles at its hands and a sound) before it fires. Casters keep their distance; the Brute fights from mid range.
- **Chi:** any chi move that hits one blocks its bending for 4 s (it can only punch), and chi moves deal +30% to it. Counter blocks it for 6 s; Paralyze freezes it and blocks its bending.
- **Drops:** its **Bending Essence** (Water/Fire/Earth/Air Bending Essence, a new item; its use comes later): 1-2 at rank I, 2-3 at rank II, 4-5 at rank III, only when a player killed it. Also a small vanilla drop (prismarine and cod; blaze powder and magma cream; raw iron or copper and sometimes an emerald; feathers and sometimes a phantom membrane), vanilla XP, and bending XP for the killer (10 / 15 / 25 by rank).
- **Spawn eggs** and the essences are in the Korra Forge creative tab. Spawn rules live in `data/korraforge/forge/biome_modifier` and the biome tags in `data/korraforge/tags/worldgen/biome/spawns`, so a datapack can change them.

## Skill trees and the new bending menu (0.13.0)

The F menu is now its own screen (no more chest menu), and moves are unlocked on a **skill tree** instead of by level.

**Skill points.** You get **2 skill points every bending level** (points left to spend show at the top middle of the tree) (level 10 = 20 points). There's no level cap any more.

**The tree.** Each element has a whirlpool: its starter move in the center (free), and five currents curling outward. Water's is *Five Currents* (Tide, Frost, Mending, Grove, Flow), Air's *Five Winds*, Earth's *Five Strata*, Fire's *Five Flames* and Chi's *Five Paths*. Follow a current outward: to buy a bubble you need at least rank 1 in the bubble before it.

- **Move bubbles** (square): 1 point unlocks the move. Each further point ranks it up, to **rank 5**. Every rank past 1 gives **+60% damage, -8% cooldown, +8% range, radius and duration** (rank 5 = x3.4 damage).
- **Boost bubbles** (gold circles): up to **rank 3**, 1 point each. Each rank boosts **every move of that element**: damage +3%, cooldown -3%, range +3%, radius +3%, duration +4%, healing +4% (healing moves), charge time -4%, speed +4%, knockback +3%, slow & hold time +4%, or water reach +2 blocks (for drawing water without a source).
- **Capstones** (gold frame): the strongest move of a current. They sit behind two boosts in a row.
- Moves of sub-elements an admin grants (Flight, Spiritual, Blue Fire) show as locked until you have that sub-element.

**Milestones.** Every 5 levels, **all your moves** get **+10% damage and -3% cooldown**, like D&D cantrips getting stronger at set levels. After level 50, each milestone adds +5% damage and -1.5% cooldown. The milestone panel (bottom left of the tree) shows what you have and when the next one comes. Cooldowns never drop below 25% of their base, however much is stacked.

**Clicking a bubble** opens a popup with what it does and lets you **confirm or cancel**:
- a move shows its description, how to use it, and a stats table with its numbers now and at the next rank (damage in hearts, times in seconds, distances in blocks), with buttons to unlock or rank it up (1 point) and to add it to (or take it off) your wheel;
- a boost shows what each rank does, and the total of that bubble and of all your boosts of that kind, before and after.
If you can't buy it yet, the popup says why (unlock the bubble before it first, no points left, needs a sub-element...).

**Resetting the tree** (Reset, top right): every spent point comes back to spend again. It costs **15 vanilla XP levels** (free in creative). Everyone gets **one free reset** with this update. Moves you no longer have unlocked are taken off your wheel.

**Moving around the tree:** drag to move, scroll to zoom, the compass button centers it again. Esc closes the whole menu and puts you back in the game; Back and Cancel step back one page.

**Updating from 0.12.x:** existing players keep their level and get all their points (2 per level) to spend, so they choose their own build instead of the game guessing it. Until they buy their moves again, those moves come off their wheel. A reminder in chat tells them how many points they have when they log in. Bloodbending isn't on a tree and still unlocks as before.

**The main page** (Shift+F) shows your level, XP and points, the five elements (click yours to open its skill tree, or choose one if you have none, with a confirm popup), and buttons for **Skill Tree**, **Wheel**, **Bending ON/OFF** and **Start Over** (with a confirm popup).

## RPG features (from your ProjectKorraRPG build)

Settings live in `config/korraforge-rpg.toml` on the server (created on first start, same options and defaults as your `RPG_config.yml`). World events live in `config/korraforge/worldevents/*.json`, one file per event. Restart the server after editing them.

**Bending levels**
- Every finished move gives 1 XP (the same move only counts once every 3 s). Level 2 needs 20 XP, and each level after needs 10 more than the last. No max level (since 0.13.0).
- Moves unlock on your skill tree (see above). Locked moves can't be bound or used. Moves you can't use any more are taken off your wheel when you log in.
- Moves get stronger from their rank, your boosts and the every-5-levels milestones (see above). The old per-level scaling settings in the config are no longer used.
- Level-ups are announced to the server. You're told how many skill points you have, and when you reach a milestone.

**Bending menu**: press **Shift+F** to open it, or `/bending rpg menu`. See *Skill trees and the new bending menu* above.

**Choosing an element**: new players choose their element in the bending menu (press F). They're reminded when they join until they've chosen. Choosing is permanent and locks the other elements; admins can still change it with `/bending choose <element> <player>`.

**Random element (off)**: the RPG's random element on first join is still there if you ever want it: set `ElementAssign.Enabled = true`. Players would be born as an Air, Water, Earth or Firebender (20.5% each) or a Chiblocker (18%) and roll sub-element affinities (Ice and Sand always, Metal 70%, Plant 70%, Lightning 50%, Spiritual 40%, Combustion 30%, Lava 30%, Healing 20%, Blood 1%, Flight 1%).

**World events** (not in the Nether or the End):

| Event | When | Effect |
| --- | --- | --- |
| Full Moon | Every 8th night (the real full moon) | Waterbending x3 (damage, range, speed, knockback, height, width; cooldowns and charge times /3) |
| Lunar Eclipse | Every 22nd night | No waterbending |
| Blood Moon | Every 64th night | No firebending or waterbending |
| Solar Eclipse | Every 14th day | No firebending |
| Sozin's Comet | Every 100th day, for a full day | Firebending x5, darkened sky |
| Harmonic Convergence | Every 10,000th day, for a full day | All bending x3 |

A boss bar shows while an event runs. Events that would clash cancel each other the same way as in ProjectKorraRPG.

**Avatar** (off by default, `Avatar.Enabled`): an admin makes someone the avatar with `/bending rpg avatar <player>`. They get every bending element and sub-element and ignore level limits; their old bending is saved and given back when they stop being the avatar. When the avatar dies, the avatar is reincarnated as a random online player who hasn't been the avatar, following the cycle Fire, Air, Water, Earth. (Entering the Avatar State on the killing blow comes with the Avatar State phase.)

| RPG command | What it does |
| --- | --- |
| `/bending rpg` or `/bending rpg help [topic]` | RPG help, or info on a world event |
| `/bending rpg menu` | Open the bending menu |
| `/bending rpg level [player]` | Level, XP, skill points and milestones |
| `/bending rpg level moves` | Your moves per element, unlocked and locked |
| `/bending rpg level set <player> <level>`, `addxp <player> <amount>`, `reset <player>` | Admin: change levels |
| `/bending rpg worldevent current [event]`, `list` | What's happening / all events |
| `/bending rpg worldevent start <event>`, `end [event]`, `skip [event]`, `noskip [event]` | Admin: control events |
| `/bending rpg avatar <player>`, `--list`, `--clear` | Admin: the avatar |

## How it differs from ProjectKorra (for now)

- Ores can't be earthbent (no tunnelling through them, lifting them in pillars or throwing them), so bending can't delete or duplicate ores. Use Extraction to get metal out.
- Breaking a bent block (raised earth, a boulder, bent ice, lava rock...) makes it crumble back to what was there before, with no drop. Explosions do the same. If you place your own block inside a bent space, such as a tunnel, it stays.
- Earthbenders' fall immunity checks the ground under your whole footprint and a little below, so landing on the edge of a block or on a slab still counts. Ores, calcite, dripstone and modded stone count as earth to land on.

- Moving water (streams, waves, walls, tentacles) and WaterBubble's air pocket are visual only: other players see them, but they're never placed in the world, so they can't flow or leave puddles. Their effects (damage, pushing, blocking arrows, breathing) are handled by the mod.
- Bent earth, ice, water and fire revert on their own: raised/sunk earth after 30 s, tunnels after 5 minutes, frozen or melted blocks after 30-60 s, cooled lava after 2 minutes, bending fire after a few seconds.
- Charged FireBlast and FireBurst explosions don't break blocks.
- AirBurst and FireBurst fire about 150 shots instead of about 600, to keep the server light.
- EarthArmor gives the gold hearts plus Resistance I instead of swapping your armor, so real armor is never touched.
- EarthGrab traps by holding the target in place (3 hits or 5 s breaks it) instead of PK's armor-stand trap.
- EarthSmash can't be ridden yet.
- FireManipulation is skipped because ProjectKorra ships it disabled.
- No config file yet; values are set in code. Config comes in a later phase.
- LavaFlow's pool spreads 5x faster than ProjectKorra's default when you hold sneak (full size in about 7 s), and lava is only placed where ground walls it in, so it never runs off.
- MetalClips gives clipped targets Slowness instead of putting iron armor on them, so nobody's armor is touched. Clips stick to any creature (ProjectKorra: only players, zombies and skeletons), and in creative mode clips cost nothing and leave no ingots behind.
- LavaFlow's "cool lava to stone" click has its own 0.5 s cooldown, so the 20 s cooldown after holding sneak doesn't stop you from cooling your lava.
- Combustion's explosion is visual; its damage is ProjectKorra's 4 in a 4-block radius, and it never breaks blocks.
- Not ported yet: Lightning redirection, PlantTether and LavaSurge (both disabled in ProjectKorra), SandSpout.
- RPG: starting a world event by command moves the clock to that event's time of day, but no longer fast-forwards the world by up to 10,000 days. "Skip" now actually skips the next natural start (in ProjectKorraRPG it was saved but never used). Choosing a new avatar no longer crashes when nobody is eligible; it tries again later.
- RPG: levels, XP and avatar data are saved in the world (player data and `korraforge_avatar.dat`) instead of `levels.yml` and `global_data/`, so old ProjectKorraRPG levels don't carry over.
- Combos: IceWave isn't ported (it needs WaterSpout's wave, which isn't ported). Earth from EarthDome and EarthPillars crumbles back after 15 s. FireKick spreads its arc sideways (ProjectKorra's math sent every stream the same way). Right clicking empty air with an empty hand can't be seen by the server, so IceBullet's right-click shots need a block or an item in hand.
- Avatar State and the multi-abilities (WaterArms, Flight) aren't planned for now.

## Moss Hollow (2.2.0)

- **Moss Hollow**: a small hamlet in the Spirit Wilds and Mirror Lakes. Three mossy huts with azalea roofs around a
  soul campfire, lantern posts at the way in, and a barrel in each hut (food, moss, a little amethyst, sometimes
  Bending Essence).
- **Three Moss Elders live in each hollow** and never despawn. They no longer spawn in the wild, so a hollow is the
  place to find one. (Elders already wandering in an existing realm stay where they are.)
- Lantern Wisps lead to hollows as well as shrines, libraries and nests. `/locate structure korraforge:moss_hollow`
  finds one.
- Hollows only appear in chunks generated after this update, so explore somewhere new in the realm to find one.
- The guide's Places page lists it (after you've entered the realm).

## Extra elements (2.3.0)

The groundwork for what the Avatar spirits will give. Nothing changes for a player with one element, except that
their level is now their element's level.

- **A level for each element.** Every element a player has keeps its own XP, level, skill points, skill tree and
  milestones. A move is as strong as its own element's level makes it. Existing players keep their level: it becomes
  the level of the element they have.
- **Where XP goes.** Using a move gives XP to that move's element. A kill gives XP to the element of the move that
  dealt the damage (or, for a punch or other damage, the element bent last). Soothing a Hollow Shade gives it to Air
  (Calming Aura) or Water (Purify).
- **Choosing more.** A player may choose 1 element, plus 1 for each pick they have been given (up to all 5). With a
  pick to spend, the bending menu (Shift+F) says "Choose a New Element!" and the tiles of the elements they don't have
  light up. The new element starts at level 1 with its root move; nothing else is touched.
- **Seeing the other trees.** Click an element's tile to open its tree, as before. With more than one element each
  tile shows its level, and its tooltip the XP and points. The bar at the top is the first element's.
- **One wheel.** Moves from every element go on the same wheel. Each slice is its element's color (gray Air, aqua
  Water, green Earth, red Fire, gold Chi), and the wheel holds 15 moves plus 5 for each extra element (20, 25, 30, 35).
  The sidebar still lists the first 15.
- **Resetting.** Reset Skill Tree now resets only the tree you are looking at. Start Over removes every element and
  level, but keeps the picks: a player who had 3 elements chooses 3 again.
- **The focus.** Still one focus item, the first element's. It (or their artifact) bends every move on the wheel.
- **Mirror Benders** now copy the element of the move that hit them.
- **For admins (until the Avatar spirits exist):** `/bending rpg picks <player>` shows how many elements a player may
  choose; `add` gives one more; `set <1-5>` sets it. `/bending rpg level set` sets every element's level; `addxp`
  goes to the element used last.
- Both the server and every client need this version (the network version changed).


## Mega dungeons and Avatar spirits (2.4.0)

**The four mega dungeons.** One of each in the Spirit Realm, 800 blocks from the Arrival Stone (0, 0), each with its
way in turned toward the Arrival Stone and a spire of light beside it:

| Dungeon | Where | Avatar | How it's built |
| --- | --- | --- | --- |
| The Hanging Monastery | north, x 0, z -800 | Avatar Senge (Air) | On a rock 30 blocks up; climb the stair tower at its south end |
| The Drowned Moon Court | west, x -800, z 0 | Avatar Nerrik (Water) | Under a mirror lake with a glass roof; a stair trench leads down. The guards' hall is flooded, with ice to cross |
| The Buried Colossus | south, x 0, z 800 | Avatar Dalu (Earth) | Underground; go in through the mouth of the giant's head. Ore veins in the walls |
| The Sunforge Citadel | east, x 800, z 0 | Avatar Ishara (Fire) | A walled fort; lava channels down the halls, a caged sun over the Avatar's hall |

- They are **built the first time a player comes within 96 blocks** of the spot (expect a short pause while it is set
  down). `/bending rpg megas` (admins) lists the four places and whether each is built.
- Inside, south to north: the **hall of guards** (2 Hollow Shades and a Mirror Bender, 3 shades on Hard; both doors seal
  until they are beaten or soothed; two chests), the **hall of chimes** (repeat the four chimes' song to open the last
  door), then the **Avatar's hall** with the Avatar Seal.

**The Avatar spirits.** Original characters: Senge, Nerrik, Dalu and Ishara.
- 640 health (+50% for each extra player nearby), armor 10, immune to knockback and fire.
- **Four phases**, a quarter of their health each, one element per phase, ending on the element of their birth:
  Senge fire, water, earth, air. Nerrik earth, air, fire, water. Dalu air, fire, water, earth. Ishara water, earth,
  air, fire. The last phase hits 30% harder, casts faster and adds a finishing move.
- The Avatar is waiting the first time someone walks into the hall. If everyone leaves for 30 s it heals and returns
  to the seal.
- **Reward, for everyone who hurt it and is still nearby:** that Avatar's advancement (hidden until earned) and, the
  first time only, the right to **choose one new element** (Shift+F). After all four, every element is theirs.
- Drops 2 Grandmaster scrolls and a tier III necklace of its element. The hall's chest appears the first time it falls.
- **Calling it back:** carry 10 of each of the four Bending Essences and right-click the Avatar Seal.
- Spawn eggs for all four are in the creative tab (an egg-spawned Avatar still gives the reward).
- The guide gains a page, The Four Avatars, once a player has entered the realm.

## Bigger artifacts and a taller rift (2.4.1)

- **Artifacts on a Spirit Pedestal** are drawn about three times the size, and four times as thick, so each stands over
  its pedestal as a solid object rather than a small flat item.
- **The rift** is now a thick pillar (12 of the block's 16 pixels wide, with a brighter core inside) instead of two
  thin crossed panes. Spirit Gates and the rift at the Arrival Stone get the same thick shape.
- **The rift in a ring of pedestals stands 15 blocks tall** (or as tall as there is room for under a roof). It still
  only needs the middle of the ring clear two blocks high. A rift already open keeps its old height until an artifact
  is taken off and put back.

## Flight from the Spirit Realm (2.4.2)

- **Any airbender who reaches the Spirit Realm is given the Flight sub-element** (Soar and Dive Bomb appear in their
  Air skill tree, to be unlocked the usual way). It happens the moment they enter, with a message.
- Airbenders who went before this update get it the next time they log in. Someone who has been to the realm and takes
  up air later (as an extra element, or after Start Over) gets it when they choose air.
- An admin taking Flight away from such a player won't stick: it is given back at their next login.

## Bloodbending from the Spirit Realm, and wisps over trees (2.4.3)

- **Any waterbender who reaches the Spirit Realm is given the Blood sub-element**, exactly as airbenders are given
  Flight: on entering, at the next login for those who already went, or on choosing water later. Its moves appear in
  the Water skill tree and are unlocked the usual way (and keep their own rules, such as needing night or a full moon).
- **Lantern Wisps no longer get stuck on leaves.** A wisp looks four blocks ahead and rises over trees and walls before
  it reaches them, slows while it climbs, and goes straight up if it bumps into something anyway. One caught under or
  beside a tree passes through the leaves (only leaves, never solid blocks).

## Real 3D artifacts on pedestals (2.4.4)

- **The artifact over a Spirit Pedestal is now a proper 3D model**, built for the pedestal (the thickened flat item of
  2.4.1 is gone): the Sun Gauntlets are a clenched fist on an armored cuff, the Tide Gourd two round bulbs with its cord
  and cork, the Air Glider a staff with swept-back wings, the Earthshaker Totem two stone faces under moss on its
  roots. Colors are taken from the retextured items. The items themselves are unchanged everywhere else.
  The models are `assets/korraforge/models/pedestal/<element>.json` and share one palette texture,
  `textures/block/artifact_palette.png`, so they can be edited (for example in Blockbench).
- **The rift on the Arrival Stone is 15 blocks tall too.** One made before this update grows the next time someone
  enters the realm.

## The Spiritual sub-element comes with Flight (2.4.5)

- Air's Spirit path runs Soar, Calming Aura, Dive Bomb, Spirit Projection, mixing Flight moves with Spiritual ones, so
  with Flight alone it stopped at Soar. **Airbenders who reach the Spirit Realm are now given both Flight and
  Spiritual**, so the whole path can be unlocked. Players who already have Flight get Spiritual at their next login.
- The path's label in the Air tree now reads "Flight & Spiritual (the Spirit Realm)".

## Real mega dungeons and more Spirit Realm biomes (2.5.0)

**Test on a fresh Spirit Realm.** Both changes only reach ground that hasn't been generated yet. On a test copy of
the world, delete `world/dimensions/korraforge/spirit_realm` (with everyone out of the realm); it is made again the
next time someone goes through a rift. Otherwise the old dungeons and the old single biome stay where they are.

**Biomes.** The realm has its own terrain settings now, and six biomes, met every few hundred blocks:

| Biome | Ground | What grows |
| --- | --- | --- |
| Spirit Wilds | grass, patches of moss | azalea and cherry trees, flowers |
| Fog Barrens | coarse dirt, gravel, podzol | dead bushes, the odd crystal spire |
| Mirror Lakes | the realm's seas: sand and clay below, calcite shores | sparse trees |
| Crystal Steppes (new) | calcite and snow, with grass | amethyst spires and buds |
| Lantern Grove (new) | mycelium and moss | huge mushrooms, shroomlights, glow lichen |
| Elder Woods (new) | podzol, moss, grass | dark oaks, giant spruces, large ferns |

Moss Hollows also appear in the Elder Woods and Lantern Grove; shrines, libraries and nests in the new biomes too.

**The mega dungeons, rebuilt.** Each is now 14 rooms on two levels (about 81 x 192 blocks since 2.5.1), set into the ground
rather than on top of it (the Hanging Monastery still floats, the Sunforge Citadel sits on the ground in a walled
court). Nothing knocked loose while it is built (seeds, flowers) is left lying around.

Upper level, from the way in:
1. **Gate Hall**: an avenue of statues, two chests.
2. **Guard Hall**: the doors seal and the guards come in **two waves**.
3. **Lever Vault** (west of the Guard Hall): set the levers to match the lights above them to open a vault.
4. **Fallen Treasury** (east): a hoard under a loose ceiling that comes down when you reach for it.
5. **The element's crossing**: Air, *Sky Steps*: pillars over a deep pit (a ladder and an updraft to get back up).
   Water, *Frozen Mere*: ice floes on a cold pool, a chest at the bottom. Fire, *Ember Crossing*: stepping stones over
   lava with fire vents. Earth, *Sleeping Ravine*: set the levers to wake a stone bridge over a deep ravine.
6. **The Descent**: a spiral stair to the lower level (up, in the Hanging Monastery).

Lower level:
7. **Landing**.
8. **Arena of Waves** (west): **three waves**.
9. **Maze** (south of the arena): one chest somewhere inside.
10. **Echo Chamber** (north of the arena): the **Echo** of that element's temple boss (Storm Abbot, Tide Matron,
    Root King, Cinder Tyrant) with two Hollow Shades. An Echo has 60% of the boss's health and drops a relic or
    necklace, never an artifact piece.
11. **Hall of Chimes**: repeat the chimes' (or braziers') song to open the Avatar's door.
12. **Hall of Fountains** (east of the Landing): fill the three cauldrons to open the library.
13. **Library**: bookshelves, an enchanting table, a Spirit Anvil and two library chests.
14. **The Avatar's Hall**, as before (the Drowned Moon Court's under its lake, the Sunforge's around a caged sun).

The pieces are written by `dungeons/gen_mega2.py` as tiles in `structures/mega/<element>/` with an `index.json`.
They are built the first time a player comes within 128 blocks of the spot, a few tiles a tick (a short pause).

## Smaller, furnished dungeons; a fort on solid ground; fewer wild spirits (2.5.1)

Same advice as 2.5.0: test on a fresh Spirit Realm (delete `world/dimensions/korraforge/spirit_realm` on a test copy),
because dungeons already built keep their old shape.

- **Rooms are smaller.** 21 x 21 instead of 25 x 25, closer together (shorter halls), and the Avatar's hall is 31 across
  instead of 39. The whole dungeon is about 81 x 192 blocks instead of 97 x 244. The crossings, the maze, the Echo
  Chamber and the arena were resized to fit.
- **Every room is furnished**: hanging lanterns, banners in the element's color, four rugs, tables with candles,
  the element's props along the walls (lecterns and bells for Air; sea pickles and coral for Water; azalea pots and
  composters for Earth; smithing tables and grindstones for Fire), statues, candles and rubble.
- **The Sunforge Citadel** has four corner towers (a ladder up to a fire on top), muster yards with straw dummies,
  ember gardens (a lava pool and wart beds), armories with workbenches and a chest, and a row of braziers along the walls.
- **The Citadel no longer hovers.** Before it is built, the ground under it and 5 blocks round it is levelled: hills and
  trees are cut away and hollows are filled in with blackstone, so it sits on solid ground. (The Hanging Monastery
  still floats on purpose.)
- **Fewer wild spirits.** Hollow Shades and Mirror Benders spawn alone instead of in packs of 2-3, only one natural
  spawn attempt in four counts, and they never spawn inside or just around a mega dungeon. Only the guards and the
  Echo are in the halls.

## Eight fighting spirits (2.6.0)

Two for each element. They behave like the Gale Drifters: **calm until you hit one (then its whole group fights),
but always hostile when they guard a dungeon room**. They spawn in both places: rarely in the wild, in the biome of
their element (and a little in the others), and as the guards of the mega dungeons.

| Element | Spirit | Moves | Biome |
| --- | --- | --- | --- |
| Fire | Cinder Wraith | Ember Volley (three fire bolts), Cinderburst | Fog Barrens |
| Fire | Magma Brute | Molten Slam (ground ring, sets you alight), Lava Lob | Fog Barrens |
| Water | Brine Phantom | Tidal Lash (slows), Undertow (pulls you in) | Mirror Lakes |
| Water | Rime Sentinel | Ice Shards, Frost Ring (slows and freezes) | Mirror Lakes |
| Earth | Rubble Golem | Boulder Toss, Quake (very tough, very slow) | Elder Woods |
| Earth | Root Stalker | Entangle (roots you; swing to break free), Thorn Fan (poison) | Elder Woods |
| Air | Gale Banshee | Wail (flings you up, nauseating), Wind Slash | Crystal Steppes |
| Air | Zephyr Duelist | Blink Strike (appears behind you), Cyclone Darts | Crystal Steppes |

- **Dungeon guards** now come in a different mix each wave: the room's element spirits (the Drowned Moon Court has
  Brine Phantoms and Rime Sentinels, and so on), Hollow Shades and, from the second wave, a Mirror Bender. Waves have
  3, 4 and 5 guards (one more on Hard).
- Each drops a Bending Essence of its element, with some vanilla extras. They have spawn eggs and a page in the guide.
- Like the other spirits they never spawn in or around a mega dungeon: only the guards are in the halls.

## Spirit companions, the Lantern Stag, and same-element peace (2.7.0)

- **Same-element peace.** The eight fighting spirits (2.6.0) no longer start a fight with a bender of their own element
  (a Cinder Wraith ignores a firebender, and so on), in the wild or as guards. Hit one and the usual revenge applies.
- **Four companions to tame**, one per element. Feed one its favorite food (a third of the time it takes to you), then
  right-click with an empty hand to make it sit or follow. It fights what attacks you, and while it is near it gives you a
  bond effect that grows with your level in its element:

  | Companion | Likes | Bond | Where |
  | --- | --- | --- | --- |
  | Cinder Fox (fire) | cooked meat | fire resistance; its bites set things alight | Fog Barrens, Crystal Steppes |
  | Mist Otter (water) | raw fish | water breathing; Dolphin's Grace and healing while you are wet | Mirror Lakes |
  | Mud Beaver (earth) | sweet or glow berries | damage resistance, faster digging | Elder Woods, Lantern Grove |
  | Gale Hare (air) | golden carrots (or carrots) | speed, slow falling | Crystal Steppes, Spirit Wilds |

  Wild ones are calm unless hit. They never spawn in or around a mega dungeon.
- **Lantern Stag**, the realm's mount (Spirit Wilds and Lantern Grove, rare). Tamed like the other mounts (glow berries,
  saddle, the whistle and satchel all work). It is fast, jumps high, walks on water (menu toggle) and gives its rider night
  vision. *Lantern Flash* blinds and lights up everything near it. Its armor (Lantern Stag Armor) lights up attackers and
  makes Lantern Flash recharge 30% faster.

## Lantern Stag redesign (2.7.1)

The Lantern Stag was a recolored Cinder Rhino with antlers. It now has its own model: a slim body, long legs with hooves, a raised neck, a small head with ears and a muzzle, and tall branching gold antlers, with a teal coat, pale belly and dapples. The armor and saddle textures were redrawn to match. The hitbox is taller and narrower (1.1 x 2.1) and riders sit lower on the back. The model and textures are written by `mobs/gen_stag2.py`.

## Overworld dungeon overhaul, part 1: the Floating Air Temple (2.8.0)

The four overworld temples are being rebuilt like the Spirit Realm's mega dungeons: bigger, on several levels, furnished, each
with its own tricks. This version rebuilds the **Floating Air Temple**; the Icy Ruins, Nether Magma Dungeon and Underground
Grove come next, one per version. Only temples in chunks that have not been generated yet are new: ones already in a world
keep their old shape.

**The new temple** is one 106 x 176 block sky citadel of 18 rooms on three levels, on a floating island. A stair tower
that starts on the ground (it gets stone footings down to solid ground) is the way in.

| Level | Rooms |
| --- | --- |
| Entry | Gate Hall, Prayer Garden, Pilgrim's Rest, Guard Hall (two waves), Bell Tower, Meditation Court, Cloud Steps, Updraft Climb |
| Middle | Weather Vane Hall, Sky Library, Barracks (two waves), Storm Warden's arena, Stair Hall |
| Summit | Skyward Landing, Summit Shrine, Sky Vault, the boss hall with the Summoning Altar (open to the sky) |

- **Cloud Steps**: a bridge of Cloud Step blocks over a pit. A cloud thins away a moment after you step on it and returns a few
  seconds later, so keep moving. The pit has water at the bottom (no fall damage) and ladders. A ledge off to the side holds a chest.
- **Updraft Climb**: vents carry you up in two stages to the middle level. Sneak to sink.
- **Bell Tower**: the chime puzzle with six chimes (a longer tune); solving it opens a vault of chests.
- **Weather Vane Hall**: four **Weather Vanes**. Use one to turn it a quarter turn; the next vane round the room turns a half
  turn with it. Make all four face the lit tower (the lamps on a pillar). It always has a way back. Solving it opens the Sky Library.
- **Storm Warden** (new mini boss, in the arena, with two Gale Drifters): Gale Fan, Tempest Ring, and Rend the Clouds, which
  blows away the cloud floor under you so you drop into the pit (water at the bottom, ladders up). It leaves essence, feathers,
  and sometimes a diamond. Spawn egg in the creative tab.
- **Sky Vault**: chests on an island, reached by a cloud bridge.
- New blocks: Cloud Step and Weather Vane. New puzzle kind: vanes. The guard spawner can hold a mini boss.
- New structure type `korraforge:dungeon`: the dungeon is stored as 48 x 48 tiles (`structures/ow/air/`, written by
  `dungeons/gen_ow_air.py`, shared code in `dungeons/ow_base.py`) and placed by worldgen with the usual random turn. The
  structure id (`korraforge:air_temple`), its biomes and spacing are unchanged, so `/locate` and the Explorer's Compass still find it.
- Dropped from the plan: Gale Banshees circling the Bell Tower.

## Overworld dungeon overhaul, part 2: the Icy Ruins (2.9.0)

The **Icy Ruins** are rebuilt the same way as the Air Temple: one 106 x 176 block palace buried under the sea floor (it sits
below the lowest ground under it), on two levels. Only its broken ice tower stands up out of the water. A ladder runs up the
tower's south face; at the top you step in and take the long spiral stair down to the Gate Hall. Ruins already in a world keep their old shape.

| Level | Rooms |
| --- | --- |
| Upper | Gate Hall, Boathouse, Frozen Store, Guard Hall (two waves), Frozen Fountains, Sluice Hall, Ice Gallery, Treasure Reef, Ice Maze, Descent |
| Lower | Landing, Floodway, Frost Matron's arena, Current Tunnel, Reef Library, Antechamber, the boss hall with the Summoning Altar |

- **Frozen Fountains**: five dry cauldrons round a spring under a cap of ice. Break the ice, fill the bucket in the barrel and
  fill every cauldron to the top. Solving it opens the Ice Gallery (chests).
- **Sluice Hall**: a flooded basin with three levers (one on the walkway, one on the island in the middle, one on the bottom of the
  basin). Turn them all off and the basin drains and the door to the Treasure Reef opens (a flooded vault of kelp and coral, with chests under the water).
- **Ice Maze**: a maze of blue ice (very slippery) with chests in some dead ends. It is the way on to the Descent.
- **Floodway** (lower level): a deep pit of dripstone between you and the door. Pull the lever and the pit floods; swim across and
  the door opens. Dry, the pit hurts (ladders at both sides).
- **Current Tunnel**: dive from one pool through a short tunnel under a wall to a hidden vault. Tide Currents push against you on
  the way in (sprint-swim). The tunnel is a side trip.
- **Frost Matron** (new mini boss, in the arena, with two Riptide Raiders): Ice Lance (slows), Frost Cage (pillars of packed ice
  round you that melt after a few seconds) and Blizzard Ring. Beating her opens the way to the Antechamber and the boss hall.
  She drops packed ice, prismarine crystals, essence and sometimes a diamond. Spawn egg in the creative tab.
- New blocks: Tide Current (invisible, pushes living things in water the way it faces). New puzzle kind: tide (levers
  flood or drain a pool, marked by two invisible Light blocks just outside its far corners; solved when it has been turned
  the other way from how it started).
- The dungeon is `structures/ow/water/` (written by `dungeons/gen_ow_water.py`), placed by the same `korraforge:dungeon`
  structure type in "sunk" mode, which now measures the sea floor, not the water. The structure id (`korraforge:icy_ruins`), biomes and spacing are unchanged.
- Known soft spots: on land biomes (Ice Spikes, Snowy Beach) the tower is simply a tall ice tower. If the sea floor under the footprint is very uneven the tower can stand higher or lower than usual.

## Lantern Stag antler fix (2.9.1)

The antlers sat flush against the sides of the head, right on top of the eyes. They now stand one block in from each side, so the eyes are clear. Written by `mobs/gen_stag2.py` (the stag's section of `MountLayers.java` and its textures).

## Dungeon furnishing cleanup (2.9.2)

Every big dungeon (the Air Temple, the Icy Ruins and the Spirit Realm's four mega dungeons) used to scatter lecterns, bells, candles,
cauldrons, tables, sea pickles, composters and the like along the walls and floors at random. That is gone. Rooms now have
lanterns on chains, banners and four corner rugs, laid out evenly, plus only the furniture their own design calls for
(the Bell Tower's bells, the Fountains' cauldrons, bookshelves in libraries, and so on). The random cobwebs in corners and the random carpets in the
Air Temple went too. Only structures not yet generated in a world are affected. The generators are `dungeons/ow_base.py` and `dungeons/gen_mega2.py`.

## Overworld dungeon overhaul, part 3: the Underground Grove (2.10.0)

The **Underground Grove** is rebuilt like the Air Temple and Icy Ruins: one 106 x 176 block temple on two levels, deep underground
(at a fixed height, whatever the ground does; the new structure option is `fixed_y`). The Gate Hall's Grove Entrance block still builds the root
stair and the great hollow tree up on the surface when a player gets near. Groves already in a world keep their old shape.

| Level | Rooms |
| --- | --- |
| Upper | Gate Hall, Mushroom Hollow, Root Cellar, Guard Hall (two waves), Crystal Light, Weight of Stone, Geode Vault, Hidden Garden, Boulder Run, Descent |
| Lower | Landing, Root Maze, Root Elder's arena, Collapsing Tunnel, Grove Library, Antechamber, the boss hall with the Summoning Altar and the Heartroot |

- **Boulder Run**: a winding corridor with a long lane. When you are far down the lane, a **Boulder Launcher** at its end sends a boulder rolling
  at you. It flings whatever it hits (8 damage), so duck into the niches in the walls. It stops after 15 blocks and re-arms half a minute later.
- **Weight of Stone**: a pit between you and the door, with three pressure plates on the far ledge and a barrel of stone. Throw an
  item onto each plate; with all three held down, a Sleeping Stone bridge wakes up across the pit. (The pit has water at the bottom and ladders.)
- **Crystal Light**: five levers on the wall, a crystal above each: a glowing one means that lever should be ON. Solving it opens the Geode Vault.
- **Root Maze** (lower level): a one-block-wide maze of roots with chests in some dead ends. It is the way to the Grove Library.
- **Collapsing Tunnel**: a vault at the end of a tunnel; the loose ceiling above the last stretch comes down on the gravel as you reach it.
- **Root Elder** (new mini boss, in the arena, with two Quarry Brutes): Stone Shard, Root Snare (slows you, then bites) and Quake.
  Beating it opens the way to the Antechamber and the boss hall. It drops moss, amethyst shards, essence and sometimes a diamond. Spawn egg in the creative tab.
- New blocks: Boulder Launcher. New puzzle kind: plates (every pressure plate held down at once; wakes Sleeping Stone).
- The dungeon is `structures/ow/earth/` (written by `dungeons/gen_ow_earth.py`), placed by the `korraforge:dungeon` structure type in "deep" mode.
  The structure id (`korraforge:grove_dungeon`), biomes and spacing are unchanged.
- Known soft spots: the boulder is plain blocks placed and removed, so it can look blocky; throwing an item onto a plate takes a few tries.

## Lantern Stag eye fix (2.10.1)

The stag's two side faces of the head are drawn in opposite directions, and the eye used the same spot on both, so one eye sat at the back of the head by the antlers. Each eye is now drawn forward on its own side. Written by `mobs/gen_stag2.py`.

## Nether Magma Dungeon overhaul (2.11.0)

The fire dungeon is rebuilt like the Icy Ruins and Groves: 106 x 44 x 190, 17 rooms on two levels, standing on a blackstone plinth in the Nether lava sea.

- **Way in**: a covered causeway out of the south side ends in an obsidian gate; a tower stair climbs from the causeway to the Gate Hall.
- **Upper level**: Gate Hall, Smithy, Obsidian Store, Guard Hall (2 waves), Forge Hall (levers, shroomlight = on), **Slag Sluice**, Ember Gallery, Lava Cache, **Vent Run**, Descent.
- **Slag Sluice**: three levers drain a sealed lava basin (new puzzle kind `slag`, the Tide puzzle with lava). One lever is on an island, one is behind a row of fire vents.
- **Vent Run**: a one-block bridge over lava with rows of fire vents; ladders at the sides.
- **Lower level**: Landing, Brazier Hall (repeat the braziers), Slag Marshal arena (lava moat), Magma Halls (hot floors), Ember Library, Antechamber, and the boss hall with a lava ring and the Summoning Altar.
- **Slag Marshal** (new mini boss): Slag Bolt, Ember Rain, Flame Ring. Drops blaze rod, magma cream, sometimes a diamond, and essence. Spawn egg in the creative tab.
- The dungeon is `structures/ow/fire/` (written by `dungeons/gen_ow_fire.py`), placed by the `korraforge:dungeon` type in "deep" mode at `fixed_y` 26. The structure id, biomes and spacing are unchanged.
- Known soft spots: placement at a fixed Nether height may meet terrain; the causeway end may sit over lava or rock; fire vent timing and the slag drain speed are untested.

## Moss Beaver (2.11.1)

The Moss Badger spirit companion is now a Moss Beaver: brown fur, a moss patch on its back, buck teeth and a flat paddle tail. Same behavior (damage resistance, faster digging, sweet or glow berries).
The internal id is still `moss_badger` so saved worlds, spawns and eggs keep working; only the name, model and texture changed. The Burrow Badger mount is unchanged.
Written by `mobs/gen_critters.py`.

## Lantern Stag eyes, again (2.11.2)

Both eyes sat at the back of the head, on the antlers. On the head's two side faces the front edge is the right edge of the right face and the left edge of the left face; the eyes were drawn from the wrong end. Each eye is now two pixels back from the front of its own side. Written by `mobs/gen_stag2.py`.

## Moss Beaver tail (2.11.3)

The paddle tail hung low and came out from under the beaver, by its feet. It now joins the back of the body at belly height. Written by `mobs/gen_critters.py`.

## Beaver tail wag (2.11.4)

The Moss Beaver's tail now swings up and down instead of side to side, with a bigger swing while it walks.

## Beaver back color (2.11.5)

The Moss Beaver's back patches are now a darker brown instead of green. Written by `mobs/gen_critters.py`.

## Moss to Mud (2.11.6)

Moss is a plant, which is water's to bend, so the earth-side names are now mud: **Mud Beaver** (was Moss Beaver), **Mud Elder** (was Moss Elder, the trading spirit) and **Mud Hollow** (was Moss Hollow), with their spawn eggs and guide pages.
Only names and text changed. Internal ids (`moss_badger`, `moss_elder`, `moss_hollow`) are kept so saved worlds, spawns and structures still work. Textures are unchanged, so the Mud Elder is still green-robed. Vanilla moss blocks used as dungeon decoration are unchanged.

## No more moss (2.11.7)

Moss is a plant (water's), so it is gone from the earth side and from the dungeons:

- Every structure was rewritten: moss blocks and carpet became packed mud and brown carpet, mossy stone bricks and their stairs, slabs and walls became mud bricks, and mossy cobblestone became cobblestone. This covers all four dungeons, the Mud Hollow and the older temples.
- The Grove entrance, the boulder, the Root Elder's drops (packed mud now) and the Spirit Realm's moss surface (coarse dirt now) were changed to match.
- Skins recolored from moss green to warm browns: Mud Elder, Root Elder, Root King, Root Stalker, Quarry Brute, Rubble Golem. The Sleeping Stone's awake texture too.
- Left alone: the green earth-element icons and essences, the Burrow Badger armor, azalea and vines (plants), and the plant-bending moves, which still accept vanilla moss as a plant.
- Do not rerun `mobs/warden_skin.py` for the Root Elder, or it will repaint the old green. `dungeons/unmoss.py` is the rewrite script.

## Companion bonds only when near (2.11.8)

The four spirit companions already needed their owner within range, but it was 24 blocks and the effects lingered five seconds. Now the owner must be within 16 blocks (in the same world), and the effects last 2.5 seconds and are refreshed every second, so they fade soon after you walk away. A companion told to sit still gives its bond while you are near. The Mist Otter's healing still ticks every two seconds.

## Dual Bending (2.12.0)

A separate **Dual Bending** tree now sits beside the skill tree on your **starting element's** page (a jump button in the tree screen pans to it). It is not connected to the main tree.

- The middle bubble shows your starter's icon and unlocks by itself with your first Avatar spirit kill (your first element pick).
- Three branches, one per other bendable element (Chi has none). Each branch stays invisible until you have that element.
- Each branch has two moves, shared by both elements of the pair. Moves go to rank 5 and are bought with your **starter's** skill points, so each starter has its own dual tree. A reset of the starter's tree also resets its dual moves.
- A dual move needs both of its elements to be bound or used. Dual moves are not on the main trees, so scroll ranks do not apply to them.

| Form | Elements | Moves |
|---|---|---|
| Mud | Water + Earth | Mud Sling, Mire |
| Steam | Water + Fire | Steam Burst, Scalding Cloud |
| Weather | Water + Air | Fog Bank, Weather Control |
| Clay | Earth + Fire | Clay Trap, Brick Armor |
| Sound | Earth + Air | Earthen Scream, Tremor Taunt |
| Smoke | Fire + Air | Smoke Bomb, Smoke Step |

Notes: Fog Bank slowly freezes like powder snow. Weather Control: left click toggles rain (never thunder), Overworld only, long cooldown; hold sneak for a tornado. Tremor Taunt pulls hostiles within 10 blocks, bosses included, for 8 seconds. Brick Armor gives 12 absorption. Smoke is the only form with invisibility. Smoke Step teleports up to 30 blocks to where you look, landing beside the wall (it only fails if there is truly no room), then five seconds of invisibility.

Icons come from `mobs/gen_dual_icons.py` (do not rerun `gen_items.py`).

Untested in game. Soft spots: the dual tree drawing, Tremor Taunt on boss AI, Fog Bank's freeze, Brick Armor's absorption, Weather Control's world-wide weather change and Smoke Step's landing spot.

## Mixed Bending chapter in the book (2.12.1)

The Bending Guide has a new **Mixed Bending** chapter in the Bending tab, listing all 12 mixed moves by form (Mud, Steam, Weather, Clay, Sound, Smoke) in your wording. It only appears once dual bending has opened (first Avatar spirit kill, or a second element), and the book rebuilds itself when that changes. It replaces the short Dual Bending page from 2.12.0.

Untested in game; only passed syntax, import and JSON checks.

## Weather Control (2.12.2)

Rain Dance is now **Weather Control** (id `WeatherControl`, new icon file name; unreleased, so no saves are affected). Left click still starts or stops rain, with the long cooldown. **Hold sneak** to summon a tornado where you look; steer it with your aim while you hold. It lifts and spins mobs, up to 15 seconds, and **when you release sneak it flings everything it was holding** the way you face. The tornado has its own 12 second cooldown, so the rain's long rest does not block it. It never grabs you. Soft spots: fling strength and how bosses react are untested.

Untested in game; only passed syntax, import and JSON checks.

## Dual tree colors (2.12.3)

A dual branch now takes the color of the element being mixed in, so the tree shows what is blending: on an Air starter's tree the Smoke branch is red (Fire), on a Fire starter's it is grey (Air), and so on. The dual tree's middle bubble uses the starter's own color. Previously each form had one fixed color. Untested in game; only passed syntax, import and JSON checks.

## Dual Bending title under the tree (2.12.4)

The "DUAL BENDING" heading now sits below the dual tree instead of above its middle bubble, clear of the lower branch labels. Untested in game; only passed syntax, import and JSON checks.

## Dual tree middle piece (2.12.5)

The middle bubble of the dual tree now shows your element's Bending Focus instead of a move icon, and its tooltip says "Opened" (or "Locked") instead of a rank. Untested in game; only passed syntax, import and JSON checks.

## Dual move fixes and Mirror Bender skins (2.12.6)

- **Smoke Bomb, Tremor Taunt, Fog Bank, Steam Burst** now count their time in server ticks and are capped at three times their base time, so scaling can never make them last. Smoke Bomb removes the invisibility it gave when it ends, and Tremor Taunt makes the mobs it pulled in let go of you. I could not find why they lasted so long in 2.12.0 by reading the code, so this is a safety cap and may not be the root cause: tell me if they still linger.
- **Fog Bank** did nothing because the game takes 2 freeze ticks back every tick and the move added only 2. It now adds 4, so mobs slow and then take cold damage. It affects the caster too (you tried it on yourself).
- **Earthen Scream** only works when you stand on earthbendable ground (on the ground, not in water).
- **Clay Trap** bricks stay for 5 minutes. When the clay bakes into brick, flames, embers and smoke pour off the cube. The cube only comes down early if a brick is broken; if the target dies, the blocks still stay out their five minutes.
- **Steam Burst** is now Hold Shift (not click). It pours for up to 5 seconds while held, hurting and blinding every half second (1 damage a hit), and the 8 second cooldown starts when it stops.
- **Guide:** a move whose description is too long for a page now carries over onto the next page instead of running into the page number (Weather Control).
- **Mirror Bender** skin changes with the element it copies: blue for Water, red for Fire, brown for Earth, pale cream for Air, violet before it has copied anyone. New textures `mirror_bender_water/fire/earth/air.png`, made by `mobs/mirror_variants.py` (does not touch the base skin).

Untested in game; only passed syntax, import and JSON checks.

## Your bending spares your pets and mounts (2.12.7)

Damage from your own bending no longer hurts your tamed pets and mounts: tamed wolves, cats and parrots, your spirit companions, tamed horses and donkeys, and our mounts. A bending move also no longer sets them on fire. This is checked in one place when a bending hit lands (and when fire is applied), so it covers every move. Plain punches and other people's pets are unchanged, and other effects (knockback, slowness, blindness) can still touch a pet. Untested in game; only passed syntax, import and JSON checks.

## Mount armor survives the Satchel (2.12.8)

A mount's armor was never written to its save data (only its saddle and chest were), so it vanished whenever the mount was saved and loaded again: picking it up in a Mount Satchel and letting it out, and also logging out and back in. It is now saved as `ArmorItem` and put back on load. Mounts already stripped of their armor do not get it back. Untested in game; only passed syntax, import and JSON checks.

## Aqua Ward on pets and mounts (2.12.9)

Aqua Ward could only shield other players, even though the book says "yourself or others". It can now also shield your own tamed pets and mounts when you look at them. I could not find any other fault in Aqua Ward by reading the code; if it still fails, tell me what happens (message shown, no shield, no hearts). Untested in game; only passed syntax, import and JSON checks.

## Tide Gourd and Healing Waters (2.12.10)

Healing Waters had its own water check that only looked for a water bottle, so the Tide Gourd (worn, or in your main hand) did not count and you could not heal without a bottle. It now uses the same check as the other water moves, so the Gourd counts as water. If the Gourd is your only water, no bottle is used up (it never runs dry). The other water moves already counted the Gourd. Untested in game; only passed syntax, import and JSON checks.

## Soulbound artifacts (2.13.0)

New item: the **Soul Thread** (shapeless: string, soul sand, ender pearl; also in the Korra Forge creative tab). Hold an artifact in one hand and the thread in the other and use it: the artifact is **soulbound** to you for good (its tooltip says "Soulbound to <you>"). Only a bender of the artifact's element can bind it, and an artifact binds once.

When you die, soulbound artifacts that are bound to you, whether in your inventory or the Artifact slot, do not drop. They are set aside and come back to you when you respawn (if the server stops between your death and the respawn, they are returned when you log in). They return to your inventory, not the Artifact slot, so Ctrl + right-click to wear them again. With the keepInventory rule on, nothing changes. Someone else's soulbound artifact still drops normally if they die. It does not stop other players from picking an artifact up or using it. Added to the guide under Items > Artifacts (Soulbinding). Untested in game; only passed syntax, import and JSON checks.

## Keybinds registered in one place (2.13.1)

The Controls screen showed "Mount Defense Move" twice and no artifact key. I could not find a second Mount key in the code, so I could not see how that happened by reading it. The Mount and Artifact keys were each registered from a small nested class; both are now registered together with the Move Wheel key in `ClientSetup`, exactly once each. The Artifact key (V by default) is now named "Artifact Power (Glide, Water Jet, Fire Jet, Earth Surf)". If the list still looks wrong, send me the whole Korra Forge section of the Controls screen. Untested in game; only passed syntax, import and JSON checks.

## Irrigate is a watering can (2.13.2)

Irrigate no longer soaks a big circle around you in one tap. It now works like a watering can from other mods: **hold sneak and aim at the ground** (up to 6 blocks) and water pours on a small patch (radius 2) where you look. Farmland under it is kept soaked, and each crop in the patch gets a growth tick every quarter second, so a field grows steadily as you sweep across it row by row. It stays on while you hold (up to 20 seconds), then a 5 second rest. It needs water nearby, rain or a water bottle (or the Tide Gourd). Wheat, carrots, potatoes, beetroot, stems, berries, cocoa and modded crops count; grass, saplings and mushrooms do not. Untested in game; only passed syntax, import and JSON checks. Growth speed is the first thing to tune.

## Mount armor redesign (2.14.0)

All five mount armors are redone as **dark plate barding**: riveted gunmetal plates in overlapping bands, with only a thin trim stripe, a spine ridge and a small crest in each mount's element color (sky blue for the Cloud Bison, blue for the Tundra Hound, bronze for the Burrow Badger, ember orange for the Cinder Rhino, lantern gold for the Lantern Stag). The old flat bright blankets with cyan outlines and checker patterns are gone, and the armor item icons match (a plate with the same trim).

Fit: the armor now sits closer to the body (0.4 instead of 0.7 of a block out), so it reads as plates instead of a puffy blanket. The **Cloud Bison's armor now covers the shoulder hump and the broad chest front** (it only covered the main body and head before). The Tundra Hound and Burrow Badger armor now also covers the muzzle.

The armor textures are made by `mobs/gen_mount_armor.py`; the mounts' own skins are not touched (the Cloud Bison skin you edited by hand is left out of this zip on purpose). Untested in game; only passed syntax, import and JSON checks.

## Mount armor: open face and a varied pattern (2.14.1)
The mount armor skins were redrawn. The head armor is now a brow plate and a top-of-head plate only: the eyes, mouth and jaw are uncovered, and the separate snout armor pieces on the Tundra Hound and Burrow Badger are gone. No armor piece has a plate on the underside (the faces toward the ground) any more. The uniform brick pattern was replaced with irregular beveled gunmetal panels (rivets and scratches differ per panel), a dark strap with an element-colored buckle on the body sides, and a thin element-colored trim. Only the five `*_armor.png` skins, their icons and the armor head boxes in `MountLayers.java` changed. `cloud_bison.png` is not in this zip, so your hand-edited skin is safe.

## Saddle over armor, and an Add Chest button (2.14.2)
When a mount wears armor and a saddle, the saddle is now drawn on top of the plates (on a slightly bigger copy of the body, so the armor no longer hides it). Without armor it looks as before. The mount menu (E) also has an **Add Chest** button under the ability button, for when you are riding and cannot right-click your own mount: it takes one chest from your inventory, puts it on the mount and closes the menu, so open it again to use the chest. The button only shows while the mount has no chest. Right-clicking the mount with a chest still works.

## New saddle textures (2.14.3)
All five saddle skins were redrawn as leather riding pads: stitched edges, element-colored piping, button cushions, side flaps and a girth strap. The Cloud Bison's saddle is now a long pad over its whole free back with four cushions in two rows (one for each rider) plus a pommel pad on the hump, and a brass buckle on each girth strap. The other four mounts have a single-rider pad. Only the five `*_saddle.png` files changed. `cloud_bison.png` is not in this zip, so your hand-edited skin is safe.

## Cloud Bison howdah and back crate (2.14.4)
The Cloud Bison's saddle is now a howdah: a leather floor over the rear of its back (plain leather, no seat squares), wooden rails along both sides that alternate tall and low, and a taller backrest at the rear. The driver still sits up front on the hump, and the other three riders sit in the howdah. Its chest is no longer a pair of side bags: putting a chest on it shows a rope-lashed wooden crate on its back behind the backrest (`cloud_bison_chest.png`). The other mounts keep their side bags. New model layers `cloud_bison#howdah` and `cloud_bison#crate` are in `MountLayers.java`, drawn by `MountRenderer.extra(...)`. `cloud_bison.png` is not in this zip, so your hand-edited skin is safe (the old side-bag area of that skin is simply unused now).

## Howdah fixes: tail, flicker, solid rails (2.14.5)
- The howdah's wood texture sat on the same part of `cloud_bison_saddle.png` as the tail, so an unarmored, saddled bison had planks painted on its tail. The wood now lives in a free corner of the sheet (x 216 and up), and the saddle sheet is checked to be empty on the tail, head, chest front and legs.
- The backrest's middle board overlapped its side boards, so their faces flickered. They now meet edge to edge.
- The rails, backrest and back crate are solid for players walking on its back: each tick your own game pushes you back out of them (an entity can only have one hitbox, so this is done in `MountClient.howdahWalls`). The front of the howdah stays open toward the driver on the hump, and riders are not affected.

## Teams: no friendly fire (2.15.0)
Players can form teams of up to 8. Open the Team page from the player-head button beside the title in the Shift+F menu: it lists your teammates (the leader can remove them with x), online players you can invite (+), and Leave Team. Invites arrive in chat with clickable [Accept] and [Decline] and last 60 seconds. The same actions are commands: `/bending team` (list), `invite <player>`, `accept`, `decline`, `leave`, `kick <name>`.
- Teammates can't hurt each other: bending, melee, arrows and other projectiles are all blocked.
- This covers anything a teammate owns too: tamed wolves and cats, horses, the five bending mounts, and summons from other mods that record an owner.
- A teammate's pets won't target you or your pets, and yours won't target theirs.
- Bending doesn't knock back or set fire to teammates. Aqua Ward can be cast on a teammate's pet or mount (it and Healing Waters already worked on players).
- Teammates have a dot in the team's color before their name tag.
- A team of one ends on its own. If the leader leaves, the next member leads. Teams are saved with the world (`korraforge_teams.dat`).
New code: `team/Teams.java`, `team/TeamNetwork.java`, `client/TeamClient.java`, `client/TeamScreen.java`.

## Artifacts grow with each Avatar spirit beaten (2.15.1)
Every Avatar spirit you beat (each one that grants an element pick, up to 4) makes your artifact stronger:
- Bending bonus: +20% to every aspect, plus 10% more per spirit (up to +60%). Cooldowns, charge times and other "lower is better" numbers: -20%, plus 5% more per spirit (up to -40%).
- Movement: Glider boosts, Water Jet, Fire Jet and Earth Surf are 15% faster per spirit (up to +60%). Water Jet's water and Fire Jet's heat last 25% longer per spirit (up to +100%). The Glider gets one more boost per spirit (up to 7).
- The artifact tooltip shows the current bonus, and beating a spirit says "Your artifact grows stronger." The count reaches the client in the wheel sync (`WheelSync.avatarKills`), also after `/bending rpg ... set`.

## Artifact upgrades: duration instead of speed (2.15.2)
Beating Avatar spirits no longer makes artifact movement faster: speed is back to normal. Instead it lasts longer: +50% per spirit (up to 3 times as long at 4 spirits). That is Water Jet's water (6 s up to 18 s), Fire Jet's heat (6 s up to 18 s) and each Glider boost (1.5 s up to 4.5 s). The Glider still gets one extra boost per spirit (up to 7), and the bending bonus from 2.15.1 is unchanged. Earth Surf has no time limit, so only its bending bonus grows.

## Mount Satchel holds spirit companions (2.15.3)
Right-click one of your tamed spirit companions (Cinder Fox, Mist Otter, Moss Beaver, Gale Hare) with a Mount Satchel to pick it up, the same way as a mount; right-click the ground to let it out. Only its owner can pick it up, and each satchel still holds one creature. The satchel's tooltip and the guide's Mount Satchel page now mention companions.

## Fusing rings, bracelets, belts and charms (2.16.0)
The Spirit Anvil now fuses any two special relics, whatever their slot or element (for example a Feather Ring with a Sun Bracelet and a Tremor Charm), for the same 30 levels. The result is the relic in the left slot with every power of both; fuse it again to add more. Two relics can't share a power, and necklaces still fuse only with necklaces (same element, same tier). A fused relic shows all its powers in its tooltip and has an enchanted shine.
A Phoenix Charm fused with other powers cheats death once and then loses only its Phoenix power: the relic and its other powers stay. A plain, unfused Phoenix Charm still recharges in 10 minutes as before. The guide's Spirit Anvil page explains it.

## Relic fusing: same type only, Phoenix recharges (2.16.1)
Special relics now fuse only with the same type: rings with rings, bracelets with bracelets, belts with belts, charms with charms (elements can still be mixed, so all four rings can become one). A ring and a bracelet show "Both must be rings". A fused Phoenix Charm now recharges in 10 minutes like a plain one instead of losing its power. The anvil hint reads "Two of the Same Kind", and the guide page was updated.

## Relic power tiers (2.16.2)
Fusing two relics with the same power raises that power's tier, up to Tier III (two Rings of Stone: Resistance II; three: Resistance III). Tiers per power:
- Ring of Stone, Miner's Bracelet, Gale Bracelet, Cloud Belt: effect level II / III (Resistance, Haste, Speed, Jump Boost).
- Rain Sash: heals 2 / 3 times as fast. Moon Charm and Sun Bracelet: the damage bonus doubles / triples. Hearth Belt: hunger at 1/3 / 1/4 speed.
- Phoenix Charm: back at 6 / 8 hearts, recharges in 7 / 5 minutes. Tremor Charm: 24 / 32 blocks. Sky Charm: triple / quadruple jump.
- Ring of the Deep, Current Bracelet, Ring of Embers, Deepsight Belt and Feather Ring have nothing to gain, so they can't be fused onto themselves ("Its power can't go higher").
Wearing two relics with the same power uses the higher tier (they don't add up). Tooltips show each power's tier.

## Relic tiers: same tier to go up (2.16.3)
A power now goes up a tier only when both relics have it at the same tier: Tier I + Tier I = Tier II, Tier II + Tier II = Tier III. A Tier I and a Tier II of the same power won't fuse ("Its power must be the same tier"). Powers that only one of the two relics has still come over at their own tier.

## Quick Swap key (2.16.4)
Changing move by holding a key and scrolling is now a keybind: "Quick Swap Move (hold + scroll)" under Korra Forge in Controls. It starts as Left Ctrl, as before, and can be any key or mouse button. The bending menu's key list shows the key you picked; the focus tooltip and the guide mention it.

## Bender's Pouch (2.17.0)
A new item for bending supplies. Crafted shaped: string top middle; leather, glass bottle, leather across the middle; leather bottom middle.
- Right-click to open its 18 slots. It only takes water bottles, empty glass bottles, iron ingots and iron nuggets. Bottles stack to 16 in each slot. The slot holding the open pouch is locked so it can't be moved while open.
- Bending takes from the pouch before the rest of your inventory: water bottles for every bottlebending move and Healing Waters, iron ingots for Metal Clips and Metal Cable, iron nuggets for Shrapnel. Used bottles go back into the pouch (into the inventory if it's full), and bottle refills (WaterReturn, Healing Waters) fill the pouch's empty bottles first.
- Right-click a water source block with it to fill every empty bottle inside at once.
- Its tooltip lists what's inside. It works from the offhand or anywhere in your inventory (the first pouch found is used). The guide has a Bender's Pouch page with the recipe.
New code: `pouch/Pouch.java`, `pouch/BendersPouch.java`, `pouch/PouchMenu.java`, `client/PouchScreen.java`; texture `item/benders_pouch.png` (from `mobs/pouch_icon.py`).

## Soulbind anything, open-ended necklaces (2.18.0)
**Soulbinding:** a Soul Thread now works on any of Korra Forge's own items that don't stack (artifacts, relics, necklaces, the Bender's Pouch, the Mount Satchel and Whistle, mount armor...). Put the item and a Soul Thread anywhere in a crafting grid (new `korraforge:soulbind` recipe), or hold the item in one hand and use the thread in the other as before. The item is bound to whoever crafts it, shows "Soulbound to <name>" in its tooltip, and stays with you when you die, from your inventory or any Curios slot (before, only the Artifact slot was checked). Artifacts still need a bender of their element to bind them by hand.
**Necklaces:** no more 3-aspect limit, and necklaces of different elements can be fused (still the same tier, and no aspect twice). The left necklace is kept, with every aspect of both. Each aspect only boosts its own element's bending, so it only works if you have that element. The tooltip groups a mixed necklace's aspects by element.

## Necklaces boost everything, soulbind Curios items (2.18.1)
- Necklace aspects are no longer tied to an element: every aspect boosts all of the wearer's bending (a Tide Pearl's -Charge Time shortens fire, earth and air charge times too). The same boost from two necklaces doesn't add up (the stronger counts), so fusing two necklaces that share a boost, even from different elements, is refused ("They share an aspect").
- The Soul Thread also binds anything that goes in a Curios slot, from any mod (for example Toolbelt's belt, which keeps its tools). An item counts if it has a `curios:` slot tag or gives Curios a curio capability, and it must not stack.

## Soulbind tools and armor, enchanting-style anvil cost (2.18.2)
- The Soul Thread also binds any tool, weapon or armor piece from any mod (anything with durability, or worn as armor).
- The Spirit Anvil works like an enchanting table: you need 30 levels to combine, but it only takes 3. The anvil shows "Needs 30 Levels, Costs 3", and the guide page says so.

## Sleeping ends world events (2.18.3)
Sleeping skipped the clock straight past sunrise, so a night event never saw its sunrise: it kept running and its countdown bar sat stuck. Now, when everyone's sleep ends the night, every running world event in that world ends right away (with its normal end message). As a safety net, any clock jump past sunrise or sunset (for example /time set) now counts as that sunrise or sunset, so events can't get stuck that way either.

## Mire no longer kills trapped mobs (2.18.4)
Mire, Quicksand and Storm Call stop jumping with a Jump Boost of 128, which Minecraft stores as -128. A negative Jump Boost adds to fall damage, so any tiny drop while trapped (mud sits 2 pixels lower than dirt) did about 125 damage and killed the mob instantly; most mobs often drop nothing when not killed by a player, so it looked like they vanished. Fall damage now ignores a negative Jump Boost, so trapped mobs take only normal fall damage. Mire also lifts anyone standing in it onto the dirt when the mud turns back.

## Tide Gourd before bottles (2.18.5)
With a Tide Gourd carried or worn, waterbending and Healing Waters now draw from it first and never spend a water bottle, from the Bender's Pouch or the inventory. Bottles are only used without a gourd.

## Phoenix Charm message and death order (2.18.6)
- The Phoenix Charm's message read "burns away death", which sounded like the charm itself burned up. It now says "Your Phoenix Charm saves you from death! It recharges in 10 minutes." (7 or 5 at Tier II or III). The charm is never used up.
- The charm now runs before soulbinding on death, and soulbinding runs last of all. Before, both ran at the same priority in no set order, so a death the charm cancelled could leave your soulbound items set aside for a respawn that never came.

## Lost soulbound items come back (2.18.7)
When a death was cancelled after soulbinding had already set your bound items aside for the respawn (the Phoenix Charm before 2.18.6), they stayed set aside: they only came back on your next login or real death. Now, once a second, any soulbound items set aside while you're alive are given straight back (into your inventory, or dropped at your feet if it's full).

## Move 1-10 keys (2.18.8)
Ten new keybinds under Korra Forge in Controls, "Move 1 (wheel slot)" to "Move 10 (wheel slot)", jump straight to that slot of your move wheel. They start unbound. Once one is set, its key shows just outside that slot on the move wheel (in game and on the Arrange Your Wheel page), in the corner of that move's bubble in the Skill Tree, and in its tooltip ("On Your Move Wheel (Key: G)"). Unset keys show nothing. Long key names are shortened (Left Shift = LShift, Keypad 1 = Num1, mouse Button 4 = M4).

## Move keys on the bending board (2.18.9)
The Move 1-10 keys now also show on the bending board (the sidebar on the right while playing): a set key appears after the move's name in dark gray, like "Water Spout [G]". Unset keys show nothing. Keybinds live on your own game, so it sends the labels to the server when you join a world and whenever you change them (new `Network.MoveKeys` message).
