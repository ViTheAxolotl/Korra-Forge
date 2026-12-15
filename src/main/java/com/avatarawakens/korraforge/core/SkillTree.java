package com.avatarawakens.korraforge.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * The bending skill trees (0.13.0): one "whirlpool" per element. The root move sits in the centre and is free; five
 * currents spiral out from it. Each current is a path of moves and gold boosts: to buy a node you need at least rank 1
 * in the node before it. Moves go up to rank 5, boosts to rank 3, and every rank costs 1 skill point. Players get 2
 * skill points per bending level.
 *
 * This class is shared by the server (rules, scaling) and the client (drawing the tree, previews), so it must not touch
 * anything that only exists on one side.
 */
public final class SkillTree {
    public static final int MOVE_MAX_RANK = 5;
    public static final int BOOST_MAX_RANK = 3;
    public static final int POINTS_PER_LEVEL = 2;
    /** Vanilla XP levels a tree reset costs. */
    public static final int RESPEC_LEVELS = 15;

    // Move ranks: each rank past 1.
    public static final double RANK_DAMAGE = 0.60;
    public static final double RANK_COOLDOWN = 0.08;
    public static final double RANK_OTHER = 0.08;

    // Milestones: every 5 bending levels.
    public static final int MILESTONE_EVERY = 5;
    public static final int MILESTONE_FULL = 10; // the first 10 milestones (to level 50) give the full bonus
    public static final double MILESTONE_DAMAGE = 0.10, MILESTONE_DAMAGE_LATE = 0.05;
    public static final double MILESTONE_COOLDOWN = 0.03, MILESTONE_COOLDOWN_LATE = 0.015;

    /** Cooldowns never go below this share of the base cooldown, however much is stacked. */
    public static final double MIN_COOLDOWN = 0.25;

    /** Moves whose "damage" is healing: the Healing boost raises it. */
    public static final Set<String> HEALING_MOVES = Set.of("healingwaters", "purify", "restoringmist", "aquaward", "mendingwave", "meditate");

    public enum Kind { ROOT, MOVE, BOOST }

    /** The gold boost nodes. Each rank applies to every move of the tree's element. */
    public enum Boost {
        DAMAGE("damage", "Damage", "+3% damage", 0.03),
        COOLDOWN("cooldown", "Cooldown", "-3% cooldown", 0.03),
        RANGE("range", "Range", "+3% range", 0.03),
        RADIUS("radius", "Radius", "+3% radius", 0.03),
        DURATION("duration", "Duration", "+4% duration", 0.04),
        HEALING("healing", "Healing", "+4% healing", 0.04),
        CHARGE("charge", "Charge Time", "-4% charge time", 0.04),
        SPEED("speed", "Speed", "+4% speed", 0.04),
        KNOCKBACK("knockback", "Knockback", "+3% knockback", 0.03),
        CONTROL("control", "Slow & Hold", "+4% slow & hold time", 0.04),
        REACH("reach", "Water Reach", "+2 blocks water reach", 2);

        public final String key, title, perRank;
        public final double amount;

        Boost(String key, String title, String perRank, double amount) {
            this.key = key;
            this.title = title;
            this.perRank = perRank;
            this.amount = amount;
        }

        public static Boost fromKey(String key) {
            for (Boost b : values()) if (b.key.equals(key)) return b;
            throw new IllegalArgumentException("Unknown boost " + key);
        }

        /** What one rank does, in a sentence (for the tree popup). */
        public String explain(String elementName) {
            String all = "all your " + elementName + " moves";
            return switch (this) {
                case DAMAGE -> "Each rank: " + all + " deal 3% more damage.";
                case COOLDOWN -> "Each rank: " + all + " recharge 3% faster.";
                case RANGE -> "Each rank: " + all + " reach 3% farther.";
                case RADIUS -> "Each rank: " + all + " cover a 3% bigger area.";
                case DURATION -> "Each rank: " + all + " last 4% longer.";
                case HEALING -> "Each rank: your healing moves heal 4% more.";
                case CHARGE -> "Each rank: " + all + " charge 4% faster.";
                case SPEED -> "Each rank: " + all + " move 4% faster.";
                case KNOCKBACK -> "Each rank: " + all + " push 3% harder.";
                case CONTROL -> "Each rank: slows, holds and traps from " + all + " last 4% longer.";
                case REACH -> "Each rank: you can draw water from 2 blocks farther away.";
            };
        }

        /** The total of n ranks, e.g. "+9% damage". */
        public String total(int n) {
            if (this == REACH) return "+" + (int) (amount * n) + " blocks water reach";
            double pct;
            if (this == COOLDOWN || this == CHARGE) pct = (1 - Math.pow(1 - amount, n)) * 100;
            else pct = amount * n * 100;
            String sign = this == COOLDOWN || this == CHARGE ? "-" : "+";
            return sign + trim(pct) + "% " + perRank.substring(perRank.indexOf('%') + 2);
        }
    }

    public static final class Node {
        public final String id;
        public final Element element;
        /** The current (arm) this node is on, or -1 for the root. */
        public final int current;
        public final Kind kind;
        /** The move's name (ROOT and MOVE nodes). */
        public final String move;
        public final Boost boost;
        public final boolean capstone;
        /** The node that must have at least rank 1 first (null for the root). */
        public final Node prev;
        public final int maxRank;
        /** Position in tree units (the root is at 0,0; about 90 units between moves). */
        public final double x, y;
        /** True for the nodes of a dual tree (2.12.0): the starting element's side tree of mixed moves. */
        public final boolean dual;
        /** The second element a dual move needs (null for the dual tree's root and for normal nodes). */
        public final Element partner;

        Node(String id, Element element, int current, Kind kind, String move, Boost boost, boolean capstone, Node prev, double x, double y) {
            this(id, element, current, kind, move, boost, capstone, prev, x, y, false, null);
        }

        Node(String id, Element element, int current, Kind kind, String move, Boost boost, boolean capstone, Node prev, double x, double y,
             boolean dual, Element partner) {
            this.dual = dual;
            this.partner = partner;
            this.id = id;
            this.element = element;
            this.current = current;
            this.kind = kind;
            this.move = move;
            this.boost = boost;
            this.capstone = capstone;
            this.prev = prev;
            this.maxRank = kind == Kind.BOOST ? BOOST_MAX_RANK : MOVE_MAX_RANK;
            this.x = x;
            this.y = y;
        }

        public boolean isMove() { return kind != Kind.BOOST; }
    }

    public record Current(String name, String about, int rgb, List<Node> nodes, double labelX, double labelY) {}

    public static final class Tree {
        public final Element element;
        public final String title;
        public final Node root;
        public final List<Current> currents;
        public final List<Node> nodes;
        final Map<String, Node> byId = new LinkedHashMap<>();
        final Map<String, Node> byMove = new LinkedHashMap<>();

        Tree(Element element, String title, Node root, List<Current> currents, List<Node> nodes) {
            this.element = element;
            this.title = title;
            this.root = root;
            this.currents = currents;
            this.nodes = nodes;
            for (Node n : nodes) {
                byId.put(n.id, n);
                if (n.move != null) byMove.put(n.move.toLowerCase(Locale.ROOT), n);
            }
        }

        public Node node(String id) { return byId.get(id); }

        public Node forMove(String move) { return move == null ? null : byMove.get(move.toLowerCase(Locale.ROOT)); }

        /** Every rank of every node bought (a full tree), counting the root's free first rank as bought. */
        public int maxPoints() {
            int n = 0;
            for (Node node : nodes) n += node.maxRank;
            return n - 1;
        }
    }

    private static final Map<Element, Tree> TREES = new EnumMap<>(Element.class);

    private SkillTree() {}

    public static Tree of(Element e) { return e == null ? null : TREES.get(e); }

    /** The node that unlocks a move, in any tree, or null (moves not on a tree, like Bloodbending). */
    public static Node forMove(String move) {
        for (Tree t : TREES.values()) {
            Node n = t.forMove(move);
            if (n != null) return n;
        }
        return null;
    }

    public static Node node(String id) {
        for (Tree t : TREES.values()) {
            Node n = t.node(id);
            if (n != null) return n;
        }
        for (Tree t : DUALS.values()) {
            Node n = t.node(id);
            if (n != null) return n;
        }
        return null;
    }

    // ---- dual bending (2.12.0) ----

    /**
     * A pair of elements and what they make together. Both elements share the same two moves: a Waterbender who has
     * taken Earth sees Mud on their tree, and an Earthbender who has taken Water sees the very same Mud moves.
     */
    public record DualPair(String form, Element a, Element b, int rgb, String first, String second) {
        public boolean has(Element e) { return a == e || b == e; }

        public Element other(Element e) { return a == e ? b : a; }
    }

    public static final List<DualPair> DUAL_PAIRS = List.of(
            new DualPair("Mud", Element.WATER, Element.EARTH, 0xA0703C, "MudSling", "Mire"),
            new DualPair("Steam", Element.WATER, Element.FIRE, 0xDCE4EC, "SteamBurst", "ScaldingCloud"),
            new DualPair("Weather", Element.WATER, Element.AIR, 0x8CBEE6, "FogBank", "WeatherControl"),
            new DualPair("Clay", Element.EARTH, Element.FIRE, 0xD27846, "ClayTrap", "BrickArmor"),
            new DualPair("Sound", Element.EARTH, Element.AIR, 0xD2BE6E, "EarthenScream", "TremorTaunt"),
            new DualPair("Smoke", Element.FIRE, Element.AIR, 0x8C8C9A, "SmokeBomb", "SmokeStep"));

    /** An element's own color, as 0xRRGGBB. A dual branch takes the color of the element mixed in, so it shows what is being blended. */
    public static int elementRgb(Element e) {
        Integer c = e.color.getColor();
        return c == null ? 0xFFFFFF : c;
    }

    /** The dual pair of two elements, or null. */
    public static DualPair dualPair(Element x, Element y) {
        for (DualPair p : DUAL_PAIRS) if (p.has(x) && p.has(y) && x != y) return p;
        return null;
    }

    /** The pair a dual move belongs to, or null for any other move. */
    public static DualPair dualPairOf(String move) {
        if (move == null) return null;
        for (DualPair p : DUAL_PAIRS) if (p.first.equalsIgnoreCase(move) || p.second.equalsIgnoreCase(move)) return p;
        return null;
    }

    private static final Map<Element, Tree> DUALS = new EnumMap<>(Element.class);

    /** The side tree of mixed moves that sits beside a starting element's tree, or null (Chi has none). */
    public static Tree dualOf(Element starter) { return starter == null ? null : DUALS.get(starter); }

    /** A dual move's node on this starting element's dual tree, or null. */
    public static Node dualNode(Element starter, String move) {
        Tree t = dualOf(starter);
        return t == null ? null : t.forMove(move);
    }

    /** Which elements can start a dual tree: the four bendable ones. */
    private static void buildDualTrees() {
        for (Element s : new Element[]{Element.AIR, Element.WATER, Element.EARTH, Element.FIRE}) {
            Tree main = TREES.get(s);
            if (main == null) continue;
            double extent = 1;
            for (Node n : main.nodes) extent = Math.max(extent, Math.max(Math.abs(n.x), Math.abs(n.y)));
            for (Current c : main.currents) extent = Math.max(extent, Math.max(Math.abs(c.labelX()), Math.abs(c.labelY())));
            double ox = extent + 520;   // off to the right of the main tree, not connected to it
            String prefix = s.name().toLowerCase(Locale.ROOT) + ".dual.";
            Node root = new Node(prefix + "root", s, -1, Kind.ROOT, main.root.move, null, false, null, ox, 0, true, null);
            List<Node> nodes = new ArrayList<>();
            nodes.add(root);
            List<Current> currents = new ArrayList<>();
            int i = 0;
            for (Element other : new Element[]{Element.AIR, Element.WATER, Element.EARTH, Element.FIRE}) {
                if (other == s) continue;
                DualPair pair = dualPair(s, other);
                double base = -Math.PI / 2 + i * (2 * Math.PI / 3);
                List<Node> mine = new ArrayList<>();
                Node prev = root;
                double r = 0;
                for (String move : new String[]{pair.first, pair.second}) {
                    r += mine.isEmpty() ? 150 : 92;
                    Node n = new Node(prefix + move.toLowerCase(Locale.ROOT), s, i, Kind.MOVE, move, null, false, prev,
                            ox + Math.cos(base) * r, Math.sin(base) * r, true, other);
                    mine.add(n);
                    prev = n;
                }
                r += 115;
                nodes.addAll(mine);
                currents.add(new Current(pair.form, "mixed with " + other.displayName, elementRgb(other), Collections.unmodifiableList(mine),
                        ox + Math.cos(base) * r, Math.sin(base) * r));
                i++;
            }
            DUALS.put(s, new Tree(s, "Dual Bending", root, Collections.unmodifiableList(currents), Collections.unmodifiableList(nodes)));
        }
    }

    // ---- ranks and points ----

    /** A node's rank, given the stored ranks. The root's first rank is free for anyone with the element. */
    public static int rank(Node n, ToIntFunction<String> stored, boolean hasElement) {
        int r = stored.applyAsInt(n.id);
        if (n.kind == Kind.ROOT && hasElement) r = Math.max(1, r);
        return Math.min(r, n.maxRank);
    }

    /** Highest rank a move can reach with Master and Grandmaster Scrolls (dungeon loot). */
    public static final int SCROLL_MAX_RANK = 7;
    /** Stored-rank keys for scroll ranks: free ranks from Novice Scrolls, and ranks past 5 from Master/Grandmaster. */
    public static final String SCROLL_NOVICE = "+n:", SCROLL_BEYOND = "+b:";

    /**
     * A node's rank including scrolls: Novice Scrolls add free ranks (up to 5); Master and Grandmaster Scrolls add
     * ranks 6 and 7, which only count while the move is at 5.
     */
    public static int effectiveRank(Node n, ToIntFunction<String> stored, boolean hasElement) {
        int r = rank(n, stored, hasElement);
        if (!n.isMove()) return r;
        r = Math.min(MOVE_MAX_RANK, r + stored.applyAsInt(SCROLL_NOVICE + n.id));
        if (r >= MOVE_MAX_RANK) r += Math.min(SCROLL_MAX_RANK - MOVE_MAX_RANK, stored.applyAsInt(SCROLL_BEYOND + n.id));
        return r;
    }

    /** Points spent on the stored ranks (the root's free rank doesn't count). */
    public static int spent(Map<String, Integer> stored) {
        int total = 0;
        for (Map.Entry<String, Integer> e : stored.entrySet()) {
            Node n = node(e.getKey());
            if (n == null) continue;
            int r = Math.min(e.getValue(), n.maxRank);
            total += n.kind == Kind.ROOT ? Math.max(0, r - 1) : r;
        }
        return total;
    }

    public static int totalPoints(int level) {
        return Math.max(0, level) * POINTS_PER_LEVEL;
    }

    /** Summed ranks of one kind of boost in a tree. */
    public static int boostRanks(Tree tree, Boost kind, ToIntFunction<String> stored) {
        if (tree == null) return 0;
        int n = 0;
        for (Node node : tree.nodes) if (node.boost == kind) n += Math.min(stored.applyAsInt(node.id), node.maxRank);
        return n;
    }

    // ---- what ranks, boosts and milestones do ----

    /** A move's rank multiplier for an attribute. Rank 0 (locked) counts as rank 1 for previews. */
    public static double rankFactor(int rank, String attribute) {
        int r = Math.max(0, Math.min(rank, SCROLL_MAX_RANK) - 1);
        return switch (attribute) {
            case "Damage" -> 1 + RANK_DAMAGE * r;
            case "Cooldown" -> 1 - RANK_COOLDOWN * r;
            case "Range", "Radius", "Height", "Width", "Duration" -> 1 + RANK_OTHER * r;
            default -> 1.0;
        };
    }

    /** The element-wide boost multiplier for an attribute. */
    public static double boostFactor(Tree tree, ToIntFunction<String> stored, String attribute, boolean healingMove) {
        if (tree == null) return 1.0;
        return switch (attribute) {
            case "Damage" -> 1 + Boost.DAMAGE.amount * boostRanks(tree, Boost.DAMAGE, stored)
                    + (healingMove ? Boost.HEALING.amount * boostRanks(tree, Boost.HEALING, stored) : 0);
            case "Cooldown" -> Math.pow(1 - Boost.COOLDOWN.amount, boostRanks(tree, Boost.COOLDOWN, stored));
            case "ChargeTime" -> Math.pow(1 - Boost.CHARGE.amount, boostRanks(tree, Boost.CHARGE, stored));
            case "Range" -> 1 + Boost.RANGE.amount * boostRanks(tree, Boost.RANGE, stored);
            case "Radius", "Height", "Width" -> 1 + Boost.RADIUS.amount * boostRanks(tree, Boost.RADIUS, stored);
            case "Duration" -> 1 + Boost.DURATION.amount * boostRanks(tree, Boost.DURATION, stored)
                    + Boost.CONTROL.amount * boostRanks(tree, Boost.CONTROL, stored);
            case "Speed" -> 1 + Boost.SPEED.amount * boostRanks(tree, Boost.SPEED, stored);
            case "Knockback" -> 1 + Boost.KNOCKBACK.amount * boostRanks(tree, Boost.KNOCKBACK, stored);
            default -> 1.0;
        };
    }

    public static int milestones(int level) {
        return Math.max(0, level / MILESTONE_EVERY);
    }

    /** The level of the next milestone after this level. */
    public static int nextMilestone(int level) {
        return (Math.max(0, level) / MILESTONE_EVERY + 1) * MILESTONE_EVERY;
    }

    public static double milestoneFactor(int level, String attribute) {
        int m = milestones(level);
        int full = Math.min(m, MILESTONE_FULL), late = Math.max(0, m - MILESTONE_FULL);
        return switch (attribute) {
            case "Damage" -> 1 + MILESTONE_DAMAGE * full + MILESTONE_DAMAGE_LATE * late;
            case "Cooldown" -> Math.pow(1 - MILESTONE_COOLDOWN, full) * Math.pow(1 - MILESTONE_COOLDOWN_LATE, late);
            default -> 1.0;
        };
    }

    /** Everything from the tree together: the move's rank, the element's boosts and milestones (not world events). */
    public static double factor(Tree tree, ToIntFunction<String> stored, int rank, int level, String attribute, String move) {
        boolean healing = move != null && HEALING_MOVES.contains(move.toLowerCase(Locale.ROOT));
        double f = rankFactor(rank, attribute) * boostFactor(tree, stored, attribute, healing) * milestoneFactor(level, attribute);
        if (attribute.equals("Cooldown")) f = Math.max(MIN_COOLDOWN, f);
        return f;
    }

    /** Lower is better for these. */
    public static boolean lowerIsBetter(String attribute) {
        return attribute.equals("Cooldown") || attribute.equals("ChargeTime");
    }

    // ---- the trees ----

    /** A move or, in a list, the boosts between two moves (one after the other). "*" marks a capstone. */
    private static Object[] path(Object... items) { return items; }

    private static String[] b(String... kinds) { return kinds; }

    static {
        tree(Element.WATER, "Five Currents", "WaterLash",
                cur("Tide", "water attacks", 47, 143, 216, path("WaterManipulation", b("damage"), "Undertow", b("cooldown", "radius"), "Torrent", b("damage", "knockback"), "Surge", b("radius", "damage"), "*OctopusForm")),
                cur("Frost", "ice", 124, 201, 232, path("PhaseChange", b("control"), "FrostDagger", b("charge", "damage"), "IceBlast", b("range", "damage"), "IceSpike", b("control", "cooldown"), "*FrostBreath")),
                cur("Mending", "healing", 63, 191, 154, path("HealingWaters", b("healing"), "Purify", b("cooldown"), "RestoringMist", b("duration", "healing"), "AquaWard", b("healing", "cooldown"), "*MendingWave")),
                cur("Grove", "plants", 111, 174, 62, path("VineWhip", b("range"), "Irrigate", b("control"), "RootSnare", b("radius"), "BrambleField", b("damage", "duration"), "*LeafStorm")),
                cur("Flow", "movement", 185, 164, 240, path("WaterBubble", b("reach"), "WaterSpout", b("speed"), "Glowwater", b("duration"), "Riptide", b("speed", "cooldown"), "GlacierSteps")));
        tree(Element.AIR, "Five Winds", "AirPalm",
                cur("Gale", "air attacks", 225, 232, 240, path("GaleDarts", b("damage"), "AirSwipe", b("cooldown", "damage"), "AirBurst", b("radius", "damage"), "*Suffocate")),
                cur("Tempest", "control", 120, 190, 235, path("AirBlast", b("knockback"), "AirSuction", b("range"), "Downdraft", b("radius", "damage"), "*Tornado")),
                cur("Sky", "movement", 175, 160, 240, path("AirSpout", b("speed"), "AirScooter", b("duration"), "*CloudStep")),
                cur("Refuge", "defence & utility", 110, 215, 190, path("AirLantern", b("duration"), "Breeze", b("range"), "AirPocket", b("duration", "radius"), "*AirShield")),
                cur("Spirit", "Flight & Spiritual (the Spirit Realm)", 240, 200, 120, path("Soar", b("speed"), "CalmingAura", b("duration"), "DiveBomb", b("damage", "radius"), "*SpiritProjection")));
        tree(Element.EARTH, "Five Strata", "RockShard",
                cur("Stone", "earth attacks", 175, 160, 135, path("StoneFists", b("damage"), "EarthBlast", b("cooldown"), "Fissure", b("range", "damage"), "Shockwave", b("charge", "damage"), "*EarthSmash")),
                cur("Bastion", "control & defence", 110, 175, 80, path("RaiseEarth", b("duration"), "EarthGrab", b("control"), "Quicksand", b("radius"), "Collapse", b("radius", "cooldown"), "*EarthArmor")),
                cur("Trail", "movement & senses", 210, 175, 110, path("Catapult", b("speed"), "Tremorsense", b("range"), "EarthTunnel", b("range"), "EarthBridge", b("duration"), "EarthSurf")),
                cur("Forge", "metal & mining", 175, 185, 200, path("Geode", b("duration"), "OreSense", b("radius"), "Extraction", b("cooldown"), "MetalCable", b("range"), "Shrapnel", b("damage", "range"), "*MetalClips")),
                cur("Magma & Sand", "lava & sand", 235, 120, 50, path("MoltenShot", b("damage"), "Sandstorm", b("radius", "duration"), "LavaFlow", b("radius", "damage"), "*Eruption")));
        tree(Element.FIRE, "Five Flames", "FireJab",
                cur("Blaze", "fire attacks", 240, 90, 40, path("FireBlast", b("damage"), "Flamethrower", b("duration"), "Blaze", b("radius", "damage"), "WallOfFire", b("damage", "radius"), "*FireBurst")),
                cur("Storm", "lightning", 120, 180, 255, path("StaticCharge", b("charge", "damage"), "Lightning", b("charge", "range"), "*StormCall")),
                cur("Detonation", "combustion", 250, 170, 50, path("BlastJump", b("radius", "damage"), "ChainReaction", b("range", "damage"), "*Combustion")),
                cur("Hearth", "utility", 230, 200, 120, path("Illumination", b("duration"), "HeatControl", b("cooldown"), "Flare", b("duration"), "Kiln", b("cooldown"), "EmberTrap", b("damage", "radius"), "*Evaporate")),
                cur("Phoenix", "movement & defence (blue fire is admin-granted)", 90, 190, 255, path("FlameHop", b("speed"), "FireJet", b("speed", "duration"), "FireShield", b("duration"), "BlueComet", b("damage", "speed"), "*AzureWave")));
        tree(Element.CHI, "Five Paths", "Stiletto",
                cur("Strikes", "punches & kicks", 235, 180, 70, path("QuickStrike", b("damage"), "RapidPunch", b("damage", "cooldown"), "*SwiftKick")),
                cur("Pressure", "chiblocks & control", 220, 90, 80, path("LegSweep", b("control"), "Counter", b("control", "cooldown"), "*Paralyze")),
                cur("Stances", "stances & recovery", 190, 140, 230, path("AcrobatStance", b("duration"), "Meditate", b("healing", "duration"), "*WarriorStance")),
                cur("Tools", "gadgets", 150, 210, 120, path("Glowstick", b("duration"), "Smokescreen", b("radius", "cooldown"), "*Grapple")),
                cur("Agility", "movement", 120, 200, 230, path("HighJump", b("speed"), "*WallClimb")));
    }

    static {
        buildDualTrees();
    }

    private record CurDef(String name, String about, int rgb, Object[] items) {}

    private static CurDef cur(String name, String about, int r, int g, int bl, Object[] items) {
        return new CurDef(name, about, (r << 16) | (g << 8) | bl, items);
    }

    /** Lay a tree out as a whirlpool (the same maths as the approved pictures): each current curls outward. */
    private static void tree(Element element, String title, String rootMove, CurDef... defs) {
        final double twist = 0.0013;
        String prefix = element.name().toLowerCase(Locale.ROOT);
        List<Node> nodes = new ArrayList<>();
        Node root = new Node(prefix + ".root", element, -1, Kind.ROOT, rootMove, null, false, null, 0, 0);
        nodes.add(root);
        List<Current> currents = new ArrayList<>();
        double span = 2 * Math.PI / defs.length;
        for (int i = 0; i < defs.length; i++) {
            CurDef d = defs[i];
            double base = -Math.PI / 2 + i * span;
            double r = 0;
            Node prev = root;
            String last = "centre";
            int boostNo = 0;
            List<Node> mine = new ArrayList<>();
            String curKey = d.name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
            for (Object it : d.items) {
                if (it instanceof String[] kinds) {
                    for (String k : kinds) {
                        double dist = last.equals("centre") ? 150 : last.equals("boost") ? 74 : 92;
                        r = step(r, dist, twist);
                        double a = base + r * twist;
                        Node n = new Node(prefix + "." + curKey + ".b" + (++boostNo), element, i, Kind.BOOST, null, Boost.fromKey(k), false, prev,
                                Math.cos(a) * r, Math.sin(a) * r);
                        mine.add(n);
                        prev = n;
                        last = "boost";
                    }
                } else {
                    String s = (String) it;
                    boolean cap = s.startsWith("*");
                    String move = cap ? s.substring(1) : s;
                    double dist = last.equals("centre") ? 150 : 92;
                    r = step(r, dist, twist);
                    double a = base + r * twist;
                    Node n = new Node(prefix + "." + move.toLowerCase(Locale.ROOT), element, i, Kind.MOVE, move, null, cap, prev,
                            Math.cos(a) * r, Math.sin(a) * r);
                    mine.add(n);
                    prev = n;
                    last = "move";
                }
            }
            double r2 = step(r, 115, twist), a2 = base + r2 * twist;
            nodes.addAll(mine);
            currents.add(new Current(d.name, d.about, d.rgb, Collections.unmodifiableList(mine), Math.cos(a2) * r2, Math.sin(a2) * r2));
        }
        TREES.put(element, new Tree(element, title, root, Collections.unmodifiableList(currents), Collections.unmodifiableList(nodes)));
    }

    private static double step(double r, double dist, double twist) {
        return r + dist / Math.sqrt(1 + (r * twist) * (r * twist));
    }

    public static String trim(double v) {
        String s = String.format(Locale.ROOT, "%.1f", v);
        if (s.endsWith(".0")) s = s.substring(0, s.length() - 2);
        return s;
    }
}
