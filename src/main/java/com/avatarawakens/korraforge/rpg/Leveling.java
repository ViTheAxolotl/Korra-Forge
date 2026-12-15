package com.avatarawakens.korraforge.rpg;

import com.avatarawakens.korraforge.core.Abilities;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Bending levels, ported from the Avatar Awakens ProjectKorraRPG build (LevelManager / AbilityRanking).
 * Finishing a move gives XP (once per move every 3 s). Each element's moves unlock in a set order, weakest
 * first: 2 at level 1 and 1 more each level. Higher levels also make moves stronger (see RpgConfig scaling).
 * XP is saved on the player with the rest of their bending.
 */
public final class Leveling {
    private static final Map<UUID, Map<String, Long>> LAST_GAIN = new HashMap<>();

    private Leveling() {}

    public static boolean enabled() {
        return RpgConfig.LEVELING_ENABLED.get();
    }

    /** Levels have no real cap since the skill tree (0.13.0): this is only a safety limit. */
    public static final int LEVEL_LIMIT = 1000;

    public static int maxLevel() {
        return LEVEL_LIMIT;
    }

    // ---- XP curve ----

    public static long xpToNext(int level) {
        return Math.max(1L, RpgConfig.XP_BASE.get() + (long) (level - 1) * RpgConfig.XP_INCREASE.get());
    }

    public static long totalXpForLevel(int level) {
        long total = 0;
        for (int i = 1; i < level; i++) total += xpToNext(i);
        return total;
    }

    public static int levelFromXp(long xp) {
        int level = 1;
        long remaining = xp;
        int max = maxLevel();
        while (level < max) {
            long need = xpToNext(level);
            if (remaining < need) break;
            remaining -= need;
            level++;
        }
        return level;
    }

    /** A player's level in one element (each element levels up on its own since 2.3.0). */
    public static int level(BendingPlayer bp, Element e) {
        if (e == null) return 1;
        int i = e.ordinal();
        long xp = bp.getXp(e);
        if (bp.cachedLevelXp[i] != xp || bp.cachedLevel[i] < 0) {
            bp.cachedLevel[i] = levelFromXp(xp);
            bp.cachedLevelXp[i] = xp;
        }
        return bp.cachedLevel[i];
    }

    /** The headline level: that of the element chosen first. */
    public static int level(BendingPlayer bp) {
        return level(bp, bp.primary());
    }

    public static long xpIntoLevel(BendingPlayer bp, Element e) {
        return bp.getXp(e) - totalXpForLevel(level(bp, e));
    }

    public static long xpIntoLevel(BendingPlayer bp) {
        return xpIntoLevel(bp, bp.primary());
    }

    // ---- scaling ----

    /** The level multiplier for an attribute, e.g. x1.20 Damage at level 6. */
    public static double multiplier(String attribute, int level) {
        for (Map.Entry<String, net.minecraftforge.common.ForgeConfigSpec.DoubleValue[]> e : RpgConfig.SCALING.entrySet()) {
            if (!e.getKey().equalsIgnoreCase(attribute)) continue;
            double per = e.getValue()[0].get();
            double limit = e.getValue()[1].get();
            double mult = 1.0 + per * (level - 1);
            return per >= 0 ? Math.min(mult, limit) : Math.max(mult, limit);
        }
        return 1.0;
    }

    public static double multiplier(BendingPlayer bp, String attribute) {  // headline level
        if (!enabled()) return 1.0;
        return multiplier(attribute, level(bp));
    }

    public static List<String> scalingNames() {
        return new ArrayList<>(RpgConfig.SCALING.keySet());
    }

    /** Cooldown and charge time get better when they go down. */
    public static boolean isImprovement(String attribute, double mult) {
        boolean lowerIsBetter = attribute.equalsIgnoreCase("Cooldown") || attribute.equalsIgnoreCase("ChargeTime");
        return lowerIsBetter ? mult <= 1.0 : mult >= 1.0;
    }

    // ---- move unlocks ----

    public static int unlockedCount(int level) {
        return RpgConfig.BASE_MOVES.get() + (level - 1) * RpgConfig.MOVES_PER_LEVEL.get();
    }

    /** The level a move at this position in the order unlocks at, or -1 if never. */
    public static int unlockLevel(int index) {
        int base = RpgConfig.BASE_MOVES.get();
        int per = RpgConfig.MOVES_PER_LEVEL.get();
        if (index < base) return 1;
        if (per <= 0) return -1;
        int level = (index - base) / per + 2;
        return level > maxLevel() ? -1 : level;
    }

    /**
     * Utility moves (0.9.0) unlock at a fixed level instead of taking a place in the unlock order, so adding them never
     * moves any other move's unlock level. Each element gets one at level 8, 9, 10 and 11.
     */
    public static final java.util.Map<String, Integer> FIXED_LEVEL = new java.util.LinkedHashMap<>();
    static {
        String[][] utility = {
                {"AirLantern", "CloudStep", "Breeze", "AirPocket"},
                {"Glowwater", "Riptide", "GlacierSteps", "Irrigate"},
                {"Geode", "EarthSurf", "EarthBridge", "OreSense"},
                {"Flare", "FlameHop", "Kiln", "Evaporate"},
                {"Glowstick", "Grapple", "WallClimb", "Meditate"},
        };
        for (String[] moves : utility) for (int i = 0; i < moves.length; i++) FIXED_LEVEL.put(moves[i].toLowerCase(), 8 + i);
        // Sub-element moves (0.12.1): from level 14 up, never more than 2 new moves per level for an element
        // (counting its normal moves too: Earth's run to level 15).
        Object[][] sub = {
                // Water: Healing and Plant
                {"RestoringMist", 14}, {"VineWhip", 14}, {"Purify", 15}, {"BrambleField", 15},
                {"AquaWard", 16}, {"RootSnare", 16}, {"MendingWave", 17}, {"LeafStorm", 17},
                // Earth: Lava, Metal, Sand
                {"Eruption", 14}, {"Shrapnel", 15}, {"Sandstorm", 16}, {"MoltenShot", 16}, {"MetalCable", 17}, {"Quicksand", 17},
                // Fire: Lightning, Combustion, Blue Fire
                {"StormCall", 14}, {"ChainReaction", 14}, {"AzureWave", 16}, {"StaticCharge", 15}, {"BlastJump", 15}, {"BlueComet", 16},
                // Air: Flight, Spiritual
                {"Soar", 14}, {"CalmingAura", 14}, {"DiveBomb", 15}, {"SpiritProjection", 15},
        };
        for (Object[] m : sub) FIXED_LEVEL.put(((String) m[0]).toLowerCase(), (Integer) m[1]);
    }

    /** The fixed unlock level of a utility move, or -1 for a normal move. */
    public static int fixedLevel(Ability a) {
        Integer l = a == null ? null : FIXED_LEVEL.get(a.name.toLowerCase());
        return l == null ? -1 : l;
    }

    /**
     * A normal move's place in the unlock order: how many normal moves come before it in the list. Utility moves are
     * shown in line with the others (by level) but don't take a place, so they never shift anyone's unlock level.
     */
    static int progressionIndex(List<Ability> list, int index) {
        int n = 0;
        for (int i = 0; i < index; i++) if (fixedLevel(list.get(i)) < 0) n++;
        return n;
    }

    /** True if the move at this position of an available() list is unlocked for this player. */
    public static boolean isUnlockedAt(BendingPlayer bp, List<Ability> list, int index) {
        if (!enabled() || bypasses(bp)) return true;
        Boolean tree = Skills.treeUnlocked(bp, list.get(index));
        if (tree != null) return tree;
        int fixed = fixedLevel(list.get(index));
        if (fixed > 0) return level(bp, list.get(index).element) >= fixed;
        return progressionIndex(list, index) < unlockedCount(level(bp, list.get(index).element));
    }

    /** The level the move at this position of an available() list unlocks at, or -1. */
    public static int unlockLevelAt(List<Ability> list, int index) {
        if (com.avatarawakens.korraforge.core.SkillTree.forMove(list.get(index).name) != null || list.get(index).partner != null) return -1;
        int fixed = fixedLevel(list.get(index));
        if (fixed > 0) return fixed > maxLevel() ? -1 : fixed;
        return unlockLevel(progressionIndex(list, index));
    }

    /** How many moves of this list the player has unlocked. */
    public static int countUnlocked(BendingPlayer bp, List<Ability> list) {
        int n = 0;
        for (int i = 0; i < list.size(); i++) if (isUnlockedAt(bp, list, i)) n++;
        return n;
    }

    /**
     * Every ported move of an element (sub-element moves included), in unlock order. The normal moves come first (so
     * their positions, and unlock levels, are exactly as before), then the fixed-level utility moves by level.
     */
    public static List<Ability> ordered(Element group) {
        List<Ability> remaining = new ArrayList<>();
        List<Ability> utility = new ArrayList<>();
        for (Ability a : Abilities.all()) {
            if (a.element != group || a.partner != null) continue;   // dual moves are bought on the dual tree, not unlocked by level
            if (fixedLevel(a) > 0) utility.add(a);
            else remaining.add(a);
        }
        List<Ability> sorted = new ArrayList<>();
        var order = RpgConfig.ORDER.get(group.displayName);
        if (order != null) {
            for (String name : withNewMoves(order.get(), RpgConfig.DEFAULT_ORDER.get(group.displayName))) {
                for (int i = 0; i < remaining.size(); i++) {
                    if (remaining.get(i).name.equalsIgnoreCase(name)) {
                        sorted.add(remaining.remove(i));
                        break;
                    }
                }
            }
        }
        remaining.sort((x, y) -> x.name.compareToIgnoreCase(y.name));
        sorted.addAll(remaining);
        utility.sort((x, y) -> fixedLevel(x) != fixedLevel(y) ? Integer.compare(fixedLevel(x), fixedLevel(y)) : x.name.compareToIgnoreCase(y.name));
        sorted.addAll(utility);
        return sorted;
    }

    /**
     * The configured order, plus any move from the built-in order that the config file doesn't mention (moves added
     * by an update, when the server still has an older korraforge-rpg.toml). Each is slotted in right after the move
     * it follows in the built-in order, or at the front if it comes first (the level 1 starters).
     */
    static List<String> withNewMoves(List<? extends String> configured, List<String> defaults) {
        List<String> out = new ArrayList<>();
        for (String n : configured) out.add(n);
        if (defaults == null) return out;
        for (int i = 0; i < defaults.size(); i++) {
            String name = defaults.get(i);
            boolean listed = false;
            for (String n : out) if (n.equalsIgnoreCase(name)) { listed = true; break; }
            if (listed) continue;
            int at = 0;
            if (i > 0) {
                String prev = defaults.get(i - 1);
                for (int j = 0; j < out.size(); j++) if (out.get(j).equalsIgnoreCase(prev)) { at = j + 1; break; }
            }
            out.add(at, name);
        }
        return out;
    }

    /**
     * The moves of an element this player could ever use (has the element and sub-element), in unlock order, with
     * the fixed-level utility moves slotted in line: each goes after the last normal move that unlocks at or before
     * its level.
     */
    public static List<Ability> available(BendingPlayer bp, Element group) {
        List<Ability> normal = new ArrayList<>();
        List<Ability> utility = new ArrayList<>();
        for (Ability a : ordered(group)) {
            if (!bp.canUse(a)) continue;
            if (fixedLevel(a) > 0) utility.add(a);
            else normal.add(a);
        }
        List<Ability> out = new ArrayList<>();
        int u = 0;
        for (int i = 0; i < normal.size(); i++) {
            int lvl = unlockLevel(i);
            while (u < utility.size() && lvl > 0 && fixedLevel(utility.get(u)) < lvl) out.add(utility.get(u++));
            out.add(normal.get(i));
        }
        while (u < utility.size()) out.add(utility.get(u++));
        return out;
    }

    /** True if this player ignores level limits: the current avatar, while the avatar system is on. */
    public static boolean bypasses(BendingPlayer bp) {
        return RpgConfig.AVATAR_ENABLED.get() && Avatar.isCurrent(bp.uuid);
    }

    public static int unlockedFor(BendingPlayer bp, List<Ability> available) {
        if (!enabled() || bypasses(bp)) return available.size();
        return countUnlocked(bp, available);
    }

    public static boolean isUnlocked(ServerPlayer player, BendingPlayer bp, Ability ability) {
        try {
            if (ability == null || !enabled() || bypasses(bp)) return true;
            // Moves on a skill tree are unlocked by buying them there.
            Boolean tree = Skills.treeUnlocked(bp, ability);
            if (tree != null) return tree;
            int fixed = fixedLevel(ability);
            if (fixed > 0) return level(bp, ability.element) >= fixed;
            List<Ability> list = available(bp, ability.element);
            int index = list.indexOf(ability);
            return index < 0 || progressionIndex(list, index) < unlockedCount(level(bp, ability.element));
        } catch (IllegalStateException configNotLoaded) {
            return true;
        }
    }

    /** The level an ability unlocks at for this player, or -1. */
    public static int unlockLevelFor(BendingPlayer bp, Ability ability) {
        List<Ability> list = available(bp, ability.element);
        int index = list.indexOf(ability);
        return index < 0 ? -1 : unlockLevelAt(list, index);
    }

    /** Take moves off the wheel that the player can't use any more (locked by level, or element/sub-element lost). */
    public static void enforceBinds(ServerPlayer player, BendingPlayer bp) {
        boolean changed = false;
        for (String n : new ArrayList<>(bp.getWheel())) {
            Ability a = Abilities.get(n);
            if (a == null || !bp.canUse(a) || !isUnlocked(player, bp, a)) {
                bp.removeFromWheel(n);
                changed = true;
            }
        }
        if (bp.trimWheel()) changed = true;
        if (changed) bp.save(player);
    }

    // ---- gaining XP ----

    /** A move was used (it ended or went on cooldown): give XP, at most once per move every few seconds. */
    public static void awardUse(BendingPlayer bp, Ability ability) {
        try {
            if (!enabled() || RpgConfig.XP_PER_COMPLETION.get() <= 0) return;
            ServerPlayer player = online(bp.uuid);
            if (player == null) return;
            long now = System.currentTimeMillis();
            Map<String, Long> last = LAST_GAIN.computeIfAbsent(bp.uuid, k -> new HashMap<>());
            Long previous = last.get(ability.name);
            if (previous != null && now - previous < RpgConfig.XP_COOLDOWN_MS.get()) return;
            last.put(ability.name, now);
            Element el = bp.hasElement(ability.element) ? ability.element : bp.primary();
            if (el == null) return;
            int before = level(bp, el);
            setXp(player, bp, el, bp.getXp(el) + RpgConfig.XP_PER_COMPLETION.get(), true);
            if (RpgConfig.ACTION_BAR.get() && level(bp, el) == before) sendActionBar(player, bp, el);
        } catch (IllegalStateException configNotLoaded) {
            // ignore
        }
    }

    /** XP with no move named (a kill, an admin's gift): it goes to the element of the move used last. */
    public static void addXp(ServerPlayer player, BendingPlayer bp, long amount) {
        addXp(player, bp, bp.lastElement(), amount);
    }

    public static void addXp(ServerPlayer player, BendingPlayer bp, Element el, long amount) {
        if (el == null || !bp.hasElement(el)) el = bp.primary();
        if (el == null) return;
        setXp(player, bp, el, bp.getXp(el) + amount, true);
    }

    /** Set the level of one element. */
    public static void setLevel(ServerPlayer player, BendingPlayer bp, Element el, int level) {
        int clamped = Math.max(1, Math.min(level, maxLevel()));
        setXp(player, bp, el, totalXpForLevel(clamped), true);
    }

    /** Set the level of every element the player has. */
    public static void setLevel(ServerPlayer player, BendingPlayer bp, int level) {
        for (Element el : Element.values()) if (bp.hasElement(el)) setLevel(player, bp, el, level);
    }

    public static void reset(ServerPlayer player, BendingPlayer bp) {
        for (Element el : Element.values()) if (bp.hasElement(el)) setXp(player, bp, el, 0, false);
    }

    public static void forget(UUID uuid) {
        LAST_GAIN.remove(uuid);
    }

    private static void setXp(ServerPlayer player, BendingPlayer bp, Element el, long newXp, boolean notify) {
        long cap = totalXpForLevel(maxLevel());
        int oldLevel = level(bp, el);
        bp.setXp(el, Math.max(0, Math.min(newXp, cap)));
        int newLevel = level(bp, el);
        bp.save(player);
        if (newLevel > oldLevel) {
            if (notify) announceLevelUp(player, bp, el, oldLevel, newLevel);
        } else if (newLevel < oldLevel) {
            player.sendSystemMessage(Component.literal("Your " + bendingName(el) + " level is now " + newLevel + ".").withStyle(ChatFormatting.YELLOW));
            Skills.checkOverspent(player, bp);
            enforceBinds(player, bp);
        } else if (bp.getXp(el) == 0) {
            Skills.checkOverspent(player, bp);
            enforceBinds(player, bp);
        }
    }

    /** "Waterbending", "Chiblocking". */
    public static String bendingName(Element el) {
        return el.displayName + (el == Element.CHI ? "blocking" : "bending");
    }

    private static void sendActionBar(ServerPlayer player, BendingPlayer bp, Element el) {
        int level = level(bp, el);
        // With one element it reads as it always did; with more, it says which element the XP went to.
        boolean many = bp.getElements().size() > 1;
        MutableComponent text = Component.literal((many ? bendingName(el) : "Bending") + " Level " + level).withStyle(many ? el.color : ChatFormatting.AQUA);
        if (level >= maxLevel()) text.append(Component.literal(" (MAX)").withStyle(ChatFormatting.GRAY));
        else text.append(Component.literal("  " + xpIntoLevel(bp, el) + "/" + xpToNext(level) + " XP").withStyle(ChatFormatting.GRAY));
        player.displayClientMessage(text, true);
    }

    private static void announceLevelUp(ServerPlayer player, BendingPlayer bp, Element el, int oldLevel, int newLevel) {
        String what = bp.getElements().size() > 1 ? bendingName(el).toLowerCase(Locale.ROOT) : "bending";
        MutableComponent header = Component.literal("Level Up! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal(player.getName().getString()).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" reached " + what + " level ").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(String.valueOf(newLevel)).withStyle(ChatFormatting.WHITE))
                .append(Component.literal("!").withStyle(ChatFormatting.YELLOW));
        MinecraftServer server = player.getServer();
        if (RpgConfig.BROADCAST_LEVEL_UP.get() && server != null) server.getPlayerList().broadcastSystemMessage(header, false);
        else player.sendSystemMessage(header);
        if (bypasses(bp)) return;
        int gained = (newLevel - oldLevel) * com.avatarawakens.korraforge.core.SkillTree.POINTS_PER_LEVEL;
        player.sendSystemMessage(Component.literal("+" + gained + " skill points").withStyle(ChatFormatting.GREEN)
                .append(Component.literal(" (" + Skills.points(bp, el) + " to spend). Press Shift+F to open your skill tree.").withStyle(ChatFormatting.GRAY)));
        // Every 5 levels: a milestone that makes every move stronger.
        int every = com.avatarawakens.korraforge.core.SkillTree.MILESTONE_EVERY;
        if (newLevel / every > oldLevel / every) {
            int m = com.avatarawakens.korraforge.core.SkillTree.milestones(newLevel);
            String dmg = m > com.avatarawakens.korraforge.core.SkillTree.MILESTONE_FULL ? "5%" : "10%";
            String cd = m > com.avatarawakens.korraforge.core.SkillTree.MILESTONE_FULL ? "1.5%" : "3%";
            player.sendSystemMessage(Component.literal("Milestone! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal("All your " + (bp.getElements().size() > 1 ? el.displayName.toLowerCase(Locale.ROOT) + " " : "") + "moves now deal " + dmg + " more damage and recharge " + cd + " faster.")
                            .withStyle(ChatFormatting.YELLOW)));
        }
    }

    static ServerPlayer online(UUID uuid) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.getPlayerList().getPlayer(uuid);
    }

    static String pretty(String attribute) {
        return attribute.replaceAll("([a-z])([A-Z])", "$1 $2");
    }

    static String format(double mult) {
        return "x" + String.format(Locale.ROOT, "%.2f", mult);
    }

    /** Convenience: the BendingPlayer of an online player. */
    static BendingPlayer data(ServerPlayer player) {
        return BendingData.get(player);
    }
}
