package com.avatarawakens.korraforge.core;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Per-player bending state: elements, the move wheel and cooldowns. Elements and the wheel are saved on the player. */
public class BendingPlayer {
    private static final String TAG = "korraforge";
    public static final double BLUE_FIRE_COOLDOWN_FACTOR = 0.9;
    public static final float BLUE_FIRE_DAMAGE_FACTOR = 1.1f;

    public final UUID uuid;
    private final Set<Element> elements = EnumSet.noneOf(Element.class);
    /** Sub-elements an admin granted (needed for the non-standard ones like Blood). */
    private final Set<SubElement> grantedSubs = EnumSet.noneOf(SubElement.class);
    /** Standard sub-elements an admin took away. */
    private final Set<SubElement> revokedSubs = EnumSet.noneOf(SubElement.class);
    /** Most moves on the move wheel at once with one element (also how many the sidebar board lists). */
    public static final int WHEEL_SIZE = 15;
    /** Every element after the first adds this many places to the wheel. */
    public static final int WHEEL_PER_ELEMENT = 5;
    /** The element chosen first: its focus is the one carried, and its level is the headline one. */
    private Element primary;
    /** Extra elements this player has earned the right to choose (one per Avatar spirit beaten, 0-4). Kept through Start Over. */
    private int bonusElements;
    /** The element of the last move used or that last dealt damage: kill XP goes to it. */
    private Element lastElement;
    /** The moves on the player's move wheel, in order (clockwise from the top). */
    private final java.util.List<String> wheel = new java.util.ArrayList<>();
    /** Which wheel move the bending item uses. */
    private int selected;
    private final Map<String, Long> cooldowns = new HashMap<>();
    private boolean boardEnabled = true;
    private long chiBlockedUntil;
    /** Bending turned on (true) or off with /bending toggle or Shift+F. */
    private boolean toggled = true;
    /** Set when an admin removed all of this player's bending, so they aren't given a random element again. */
    private boolean removed;
    /** Bending XP (RPG leveling), kept separately for each element. */
    private final java.util.EnumMap<Element, Long> xpBy = new java.util.EnumMap<>(Element.class);
    /** Skill tree ranks bought, by node id (see SkillTree). */
    private final Map<String, Integer> ranks = new HashMap<>();
    /** Scroll ranks (dungeon loot), by SkillTree.SCROLL_NOVICE/SCROLL_BEYOND + node id. Kept when the tree is reset. */
    private final Map<String, Integer> scrolls = new HashMap<>();
    /** One free tree reset (everyone gets one when the skill tree arrives). */
    private boolean freeRespec = true;

    BendingPlayer(UUID uuid) {
        this.uuid = uuid;
    }

    // ---- elements ----
    public Set<Element> getElements() { return elements; }
    public boolean hasElement(Element e) { return elements.contains(e); }
    public boolean hasAnyElement() { return !elements.isEmpty(); }

    public void setElement(Element e) {
        removed = false;
        // An admin changing someone's element: the level they had carries over to the new one.
        long carried = primary == null ? 0 : getXp(primary);
        xpBy.clear();
        if (carried > 0) xpBy.put(e, carried);
        primary = e;
        elements.clear();
        grantedSubs.clear();
        revokedSubs.clear();
        elements.add(e);
        clearWheel();
        ranks.clear();
        scrolls.clear();
    }

    // ---- sub-elements ----
    public boolean hasSubElement(SubElement s) {
        if (!hasElement(s.parent)) return false;
        return s.standard ? !revokedSubs.contains(s) : grantedSubs.contains(s);
    }

    /** Grants a sub-element, adding its parent element too if needed. */
    public void addSubElement(SubElement s) {
        elements.add(s.parent);
        revokedSubs.remove(s);
        if (!s.standard) grantedSubs.add(s);
    }

    public void removeSubElement(SubElement s) {
        grantedSubs.remove(s);
        if (s.standard) revokedSubs.add(s);
        wheel.removeIf(n -> {
            Ability a = Abilities.get(n);
            return a != null && a.subElement == s;
        });
        clampSelected();
    }

    public java.util.List<SubElement> getSubElements() {
        java.util.List<SubElement> out = new java.util.ArrayList<>();
        for (SubElement s : SubElement.values()) if (hasSubElement(s)) out.add(s);
        return out;
    }

    /** True if the player has the element and (if the ability needs one) the sub-element. */
    public boolean canUse(Ability ability) {
        return ability != null && hasElement(ability.element) && (ability.partner == null || hasElement(ability.partner))
                && (ability.subElement == null || hasSubElement(ability.subElement));
    }

    /** Dual bending (2.12.0) opens with the first Avatar spirit's gift: a second element pick, or a second element. */
    public boolean dualUnlocked() { return bonusElements > 0 || elements.size() > 1; }

    public void addElement(Element e) {
        removed = false;
        elements.add(e);
        if (primary == null || !elements.contains(primary)) primary = e;
    }

    /** The element chosen first (or the first one they have), or null with no bending. */
    public Element primary() {
        if (primary != null && elements.contains(primary)) return primary;
        for (Element e : Element.values()) if (elements.contains(e)) return e;
        return null;
    }

    // ---- extra elements ----
    public int getBonusElements() { return bonusElements; }
    public void setBonusElements(int n) { bonusElements = Math.max(0, Math.min(Element.values().length - 1, n)); }
    /** How many elements this player may choose: one, plus one for each Avatar spirit beaten. */
    public int maxElements() { return 1 + bonusElements; }
    /** True if they may choose another element right now. */
    public boolean canChooseMore() { return !removed && elements.size() < maxElements() && elements.size() < Element.values().length; }

    /** The element of the last move used (if they still have it), else their first element. */
    public Element lastElement() {
        return lastElement != null && elements.contains(lastElement) ? lastElement : primary();
    }
    public void noteElement(Element e) { if (e != null) lastElement = e; }

    /** Most moves on this player's wheel: 15, plus 5 for every element after the first. */
    public int wheelSize() { return WHEEL_SIZE + WHEEL_PER_ELEMENT * Math.max(0, elements.size() - 1); }

    /** Replace elements and sub-element grants wholesale (used by the avatar system). */
    public void setAll(Set<Element> els, Set<SubElement> granted, Set<SubElement> revoked) {
        elements.clear();
        elements.addAll(els);
        if (primary == null || !elements.contains(primary)) primary = primary();
        grantedSubs.clear();
        grantedSubs.addAll(granted);
        revokedSubs.clear();
        revokedSubs.addAll(revoked);
    }

    public Set<SubElement> getGrantedSubs() { return EnumSet.copyOf(grantedSubs.isEmpty() ? EnumSet.noneOf(SubElement.class) : grantedSubs); }
    public Set<SubElement> getRevokedSubs() { return EnumSet.copyOf(revokedSubs.isEmpty() ? EnumSet.noneOf(SubElement.class) : revokedSubs); }

    public boolean isRemoved() { return removed; }

    // ---- toggle ----
    public boolean isToggled() { return toggled; }
    public void setToggled(boolean on) { toggled = on; }

    // ---- leveling ----
    public long getXp(Element e) { return e == null ? 0 : xpBy.getOrDefault(e, 0L); }
    public void setXp(Element e, long xp) {
        if (e == null) return;
        if (xp <= 0) xpBy.remove(e);
        else xpBy.put(e, xp);
    }
    /** XP of the first element (the headline level). */
    public long getXp() { return getXp(primary()); }
    public void clearXp() { xpBy.clear(); }

    /** Each element's level worked out from its xp, remembered so it isn't recomputed many times a tick. */
    public final int[] cachedLevel = {-1, -1, -1, -1, -1};
    public final long[] cachedLevelXp = {-1, -1, -1, -1, -1};

    public void removeElement(Element e) {
        elements.remove(e);
        xpBy.remove(e);
        if (primary == e) primary = primary();
        String prefix = e.name().toLowerCase(java.util.Locale.ROOT) + ".";
        ranks.keySet().removeIf(k -> k.startsWith(prefix));
        scrolls.keySet().removeIf(k -> k.substring(3).startsWith(prefix));
        wheel.removeIf(n -> {
            Ability a = Abilities.get(n);
            return a != null && a.element == e;
        });
        clampSelected();
    }

    public void removeAllElements() {
        removed = true;
        primary = null;
        elements.clear();
        grantedSubs.clear();
        revokedSubs.clear();
        clearWheel();
        ranks.clear();
        scrolls.clear();
    }

    // ---- skill tree ----
    public Map<String, Integer> getRanks() { return java.util.Collections.unmodifiableMap(ranks); }

    public int storedRank(String nodeId) {
        return nodeId.startsWith("+") ? scrolls.getOrDefault(nodeId, 0) : ranks.getOrDefault(nodeId, 0);
    }

    public Map<String, Integer> getScrolls() { return java.util.Collections.unmodifiableMap(scrolls); }

    /** Add scroll ranks (key = SkillTree.SCROLL_NOVICE or SCROLL_BEYOND + node id). */
    public void addScroll(String key, int amount) { scrolls.merge(key, amount, Integer::sum); }

    public void setRank(String nodeId, int rank) {
        if (rank <= 0) ranks.remove(nodeId);
        else ranks.put(nodeId, rank);
    }

    public void clearRanks() { ranks.clear(); }

    /** Clear one element's tree (its node ids start with the element's name). */
    public void clearRanks(Element e) {
        String prefix = e.name().toLowerCase(java.util.Locale.ROOT) + ".";
        ranks.keySet().removeIf(k -> k.startsWith(prefix));
    }

    /** The bought ranks of one element's tree. */
    public Map<String, Integer> getRanks(Element e) {
        String prefix = e.name().toLowerCase(java.util.Locale.ROOT) + ".";
        Map<String, Integer> out = new HashMap<>();
        for (Map.Entry<String, Integer> r : ranks.entrySet()) if (r.getKey().startsWith(prefix)) out.put(r.getKey(), r.getValue());
        return out;
    }

    public boolean hasFreeRespec() { return freeRespec; }
    public void setFreeRespec(boolean free) { freeRespec = free; }

    // ---- move wheel ----
    public java.util.List<String> getWheel() { return java.util.Collections.unmodifiableList(wheel); }

    public boolean onWheel(String ability) {
        for (String n : wheel) if (n.equalsIgnoreCase(ability)) return true;
        return false;
    }

    public boolean isWheelFull() { return wheel.size() >= wheelSize(); }

    /** Drop moves off the end if the wheel is over its size (an element was lost). True if any went. */
    public boolean trimWheel() {
        boolean cut = false;
        while (wheel.size() > wheelSize()) {
            wheel.remove(wheel.size() - 1);
            cut = true;
        }
        if (cut) clampSelected();
        return cut;
    }

    /** Add a move to the wheel (at the end). False if it's already there or the wheel is full. */
    public boolean addToWheel(String ability) {
        if (onWheel(ability) || isWheelFull()) return false;
        wheel.add(ability);
        return true;
    }

    public boolean removeFromWheel(String ability) {
        String current = selectedName();
        boolean removed = wheel.removeIf(n -> n.equalsIgnoreCase(ability));
        if (removed) {
            // Keep the same move selected if it's still there.
            int idx = current == null ? -1 : wheel.indexOf(current);
            selected = idx >= 0 ? idx : selected;
            clampSelected();
        }
        return removed;
    }

    /** Move the move at one position of the wheel to another (the others shift along). The selected move stays selected. */
    public void moveOnWheel(int from, int to) {
        if (from < 0 || from >= wheel.size()) return;
        to = Math.max(0, Math.min(wheel.size() - 1, to));
        if (from == to) return;
        String current = selectedName();
        String moving = wheel.remove(from);
        wheel.add(to, moving);
        int idx = current == null ? -1 : wheel.indexOf(current);
        if (idx >= 0) selected = idx;
    }

    /** Swap two moves on the wheel. The selected move stays selected (wherever it ends up). */
    public void swapOnWheel(int a, int b) {
        if (a < 0 || b < 0 || a >= wheel.size() || b >= wheel.size() || a == b) return;
        String current = selectedName();
        java.util.Collections.swap(wheel, a, b);
        int idx = current == null ? -1 : wheel.indexOf(current);
        if (idx >= 0) selected = idx;
    }

    public void clearWheel() {
        wheel.clear();
        selected = 0;
    }

    public int getSelected() { return selected; }

    public void setSelected(int index) {
        if (index >= 0 && index < wheel.size()) selected = index;
    }

    private void clampSelected() {
        if (selected >= wheel.size()) selected = Math.max(0, wheel.size() - 1);
    }

    private String selectedName() {
        return selected >= 0 && selected < wheel.size() ? wheel.get(selected) : null;
    }

    /** The move chosen on the wheel, whether or not the bending item is in hand. */
    public Ability getSelectedAbility() {
        return Abilities.get(selectedName());
    }

    /** The move you'd use right now: the wheel's selected move, but only while you hold your bending item. */
    public Ability getBoundAbility(ServerPlayer player) {
        return BendingItem.isHeld(player) ? getSelectedAbility() : null;
    }

    // ---- bending board ----
    public boolean isBoardEnabled() { return boardEnabled; }
    public void setBoardEnabled(boolean enabled) { boardEnabled = enabled; }

    // ---- cooldowns ----
    public boolean isOnCooldown(String ability) {
        Long until = cooldowns.get(ability);
        if (until == null) return false;
        if (until <= System.currentTimeMillis()) {
            cooldowns.remove(ability);
            return false;
        }
        return true;
    }

    public long cooldownRemaining(String ability) {
        Long until = cooldowns.get(ability);
        return until == null ? 0 : Math.max(0, until - System.currentTimeMillis());
    }

    /** When this move's cooldown ends (System.currentTimeMillis()), or 0 if it has none. */
    public long cooldownUntil(String ability) {
        Long until = cooldowns.get(ability);
        return until == null ? 0 : until;
    }

    public void addCooldown(String ability, long millis) {
        if (millis <= 0) return;
        // Blue fire: fire abilities recharge faster (ProjectKorra's BlueFire.CooldownFactor, 0.9).
        Ability a = Abilities.forKey(ability);
        if (a != null && a.element == Element.FIRE && hasSubElement(SubElement.BLUE_FIRE)) millis = (long) (millis * BLUE_FIRE_COOLDOWN_FACTOR);
        if (a != null) noteElement(a.element);
        // Bending level and world events (e.g. the full moon) shorten cooldowns.
        millis = Math.round(millis * Scaling.cooldownFactor(this, a));
        cooldowns.put(ability, System.currentTimeMillis() + millis);
        // A move went on cooldown, so it was used: that earns RPG XP.
        if (a != null) com.avatarawakens.korraforge.rpg.Leveling.awardUse(this, a);
    }

    // ---- chiblocking ----
    public void chiBlock(long millis) { chiBlockedUntil = Math.max(chiBlockedUntil, System.currentTimeMillis() + millis); }
    public boolean isChiBlocked() { return System.currentTimeMillis() < chiBlockedUntil; }

    /** True if the player may use this ability right now (has the element, isn't chiblocked, is alive, not a spectator). */
    public boolean canBend(ServerPlayer player, Ability ability) {
        return canUse(ability) && toggled && player.isAlive() && !player.isSpectator()
                && !isChiBlocked()
                && com.avatarawakens.korraforge.rpg.Leveling.isUnlocked(player, this, ability)
                && !com.avatarawakens.korraforge.rpg.WorldEvents.blocks(player.serverLevel(), ability);
    }

    // ---- saving ----
    void load(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag tag = persisted.getCompound(TAG);
        elements.clear();
        ListTag els = tag.getList("elements", Tag.TAG_STRING);
        for (int i = 0; i < els.size(); i++) {
            Element e = Element.fromName(els.getString(i));
            if (e != null) elements.add(e);
        }
        grantedSubs.clear();
        revokedSubs.clear();
        readSubs(tag.getList("subs", Tag.TAG_STRING), grantedSubs);
        readSubs(tag.getList("revokedSubs", Tag.TAG_STRING), revokedSubs);
        wheel.clear();
        if (tag.contains("wheel")) {
            ListTag w = tag.getList("wheel", Tag.TAG_STRING);
            for (int i = 0; i < w.size() && wheel.size() < wheelSize(); i++) if (!onWheel(w.getString(i))) wheel.add(w.getString(i));
            selected = tag.getInt("selected");
        } else {
            // Before 0.10.0 moves were bound to the 9 hotbar slots: move those binds onto the wheel, in slot order.
            CompoundTag b = tag.getCompound("binds");
            for (int i = 0; i < 9; i++) {
                String s = b.getString(String.valueOf(i));
                if (!s.isEmpty() && !onWheel(s)) wheel.add(s);
            }
            selected = 0;
        }
        clampSelected();
        boardEnabled = !tag.contains("board") || tag.getBoolean("board");
        toggled = !tag.contains("toggled") || tag.getBoolean("toggled");
        removed = tag.getBoolean("removed");
        primary = Element.fromName(tag.getString("primary"));
        if (primary == null || !elements.contains(primary)) primary = primary();
        bonusElements = Math.max(0, Math.min(Element.values().length - 1, tag.getInt("bonusElements")));
        xpBy.clear();
        if (tag.contains("xpBy")) {
            CompoundTag x = tag.getCompound("xpBy");
            for (String k : x.getAllKeys()) {
                Element e = Element.fromName(k);
                if (e != null && x.getLong(k) > 0) xpBy.put(e, x.getLong(k));
            }
        } else if (primary != null && tag.getLong("xp") > 0) {
            // Before 2.3.0 there was one level for everything: it becomes the level of their element.
            xpBy.put(primary, tag.getLong("xp"));
        }
        ranks.clear();
        if (tag.contains("tree")) {
            CompoundTag t = tag.getCompound("tree");
            for (String k : t.getAllKeys()) if (t.getInt(k) > 0) ranks.put(k, t.getInt(k));
            freeRespec = tag.getBoolean("freeRespec");
            scrolls.clear();
            CompoundTag sc = tag.getCompound("scrolls");
            for (String k : sc.getAllKeys()) if (sc.getInt(k) > 0) scrolls.put(k, sc.getInt(k));
        } else {
            // From before the skill tree: every point is there to spend, plus one free reset.
            freeRespec = true;
        }
    }

    public void save(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag tag = new CompoundTag();
        ListTag els = new ListTag();
        for (Element e : elements) els.add(StringTag.valueOf(e.name()));
        tag.put("elements", els);
        tag.put("subs", writeSubs(grantedSubs));
        tag.put("revokedSubs", writeSubs(revokedSubs));
        ListTag w = new ListTag();
        for (String n : wheel) w.add(StringTag.valueOf(n));
        tag.put("wheel", w);
        tag.putInt("selected", selected);
        tag.putBoolean("board", boardEnabled);
        tag.putBoolean("toggled", toggled);
        tag.putBoolean("removed", removed);
        tag.putLong("xp", getXp());
        if (primary() != null) tag.putString("primary", primary().name());
        tag.putInt("bonusElements", bonusElements);
        CompoundTag x = new CompoundTag();
        for (Map.Entry<Element, Long> en : xpBy.entrySet()) x.putLong(en.getKey().name(), en.getValue());
        tag.put("xpBy", x);
        CompoundTag t = new CompoundTag();
        for (Map.Entry<String, Integer> r : ranks.entrySet()) t.putInt(r.getKey(), r.getValue());
        tag.put("tree", t);
        tag.putBoolean("freeRespec", freeRespec);
        CompoundTag sc = new CompoundTag();
        for (Map.Entry<String, Integer> r : scrolls.entrySet()) sc.putInt(r.getKey(), r.getValue());
        tag.put("scrolls", sc);
        persisted.put(TAG, tag);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static void readSubs(ListTag list, Set<SubElement> into) {
        for (int i = 0; i < list.size(); i++) {
            try {
                into.add(SubElement.valueOf(list.getString(i)));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private static ListTag writeSubs(Set<SubElement> subs) {
        ListTag list = new ListTag();
        for (SubElement s : subs) list.add(StringTag.valueOf(s.name()));
        return list;
    }
}
