package com.avatarawakens.korraforge.combo;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.rpg.WorldEvents;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * ProjectKorra's ComboManager: remembers each player's recent inputs (which ability was selected and whether they
 * clicked, punched, right-clicked a block, or started/stopped sneaking) and starts a combo when the latest inputs
 * match its sequence.
 */
public final class Combos {
    private static final Map<String, Combo> BY_NAME = new LinkedHashMap<>();
    private static final Map<UUID, Deque<Entry>> HISTORY = new HashMap<>();
    private static final List<Runnable> PENDING = new ArrayList<>();
    private static final int MAX_HISTORY = 10;
    /** Inputs older than this no longer count towards a combo. */
    private static final long MAX_AGE = 10_000;

    private record Entry(String ability, Combo.Click click, long time) {}

    static {
        register(new AirCombos.Twister());
        register(new AirCombos.AirStream());
        register(new AirCombos.AirSweep());
        register(new WaterCombos.IceBullet());
        register(new EarthCombos.EarthDomeSelf());
        register(new EarthCombos.EarthDomeOthers());
        register(new EarthCombos.EarthPillars());
        register(new FireCombos.FireKick());
        register(new FireCombos.FireSpin());
        register(new FireCombos.FireWheel());
        register(new FireCombos.JetBlast());
        register(new FireCombos.JetBlaze());
        register(new ChiCombos.Immobilize());
    }

    private Combos() {}

    private static void register(Combo c) {
        BY_NAME.put(c.name.toLowerCase(Locale.ROOT), c);
    }

    public static Combo get(String name) {
        return name == null ? null : BY_NAME.get(name.toLowerCase(Locale.ROOT));
    }

    public static Collection<Combo> all() {
        return BY_NAME.values();
    }

    public static List<Combo> byElement(Element e) {
        List<Combo> out = new ArrayList<>();
        for (Combo c : BY_NAME.values()) if (c.element == e) out.add(c);
        return out;
    }

    /** Record an input for the ability the player has selected, and start a combo if this completes one. */
    public static void record(ServerPlayer player, BendingPlayer bp, Combo.Click click) {
        Ability bound = bp.getBoundAbility(player);
        if (bound == null || !bp.canUse(bound) || !bp.isToggled()) return;
        // IceBullet: clicking with IceBlast fires a shard while the ice shell is up.
        if (bound.name.equals("IceBlast")) {
            if (click == Combo.Click.LEFT_CLICK || click == Combo.Click.LEFT_CLICK_ENTITY) WaterCombos.IceBullet.shoot(player, false);
            else if (click == Combo.Click.RIGHT_CLICK_BLOCK) WaterCombos.IceBullet.shoot(player, true);
        }
        Deque<Entry> history = HISTORY.computeIfAbsent(player.getUUID(), k -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        Entry last = history.peekLast();
        // A punch sends both a "punch entity" and a "swing" input; count it once, as the punch.
        if (last != null && now - last.time < 150 && last.ability.equals(bound.name)) {
            if (click == Combo.Click.LEFT_CLICK && last.click == Combo.Click.LEFT_CLICK_ENTITY) return;
            if (click == Combo.Click.LEFT_CLICK_ENTITY && last.click == Combo.Click.LEFT_CLICK) history.pollLast();
        }
        history.addLast(new Entry(bound.name, click, now));
        while (history.size() > MAX_HISTORY) history.pollFirst();
        for (Iterator<Entry> it = history.iterator(); it.hasNext(); ) {
            if (now - it.next().time > MAX_AGE) it.remove();
        }
        Combo combo = match(history, bp);
        if (combo == null) return;
        history.clear();
        // Like ProjectKorra, start it a tick later so the last step's own ability has started first.
        PENDING.add(() -> trigger(player, bp, combo));
    }

    private static Combo match(Deque<Entry> history, BendingPlayer bp) {
        List<Entry> list = new ArrayList<>(history);
        for (Combo c : BY_NAME.values()) {
            if (!bp.canUse(c)) continue;
            int n = c.steps.size();
            if (list.size() < n) continue;
            boolean ok = true;
            for (int i = 1; i <= n; i++) {
                Entry e = list.get(list.size() - i);
                Combo.Step s = c.steps.get(n - i);
                boolean sameClick = e.click == s.click() || (e.click == Combo.Click.LEFT_CLICK_ENTITY && s.click() == Combo.Click.LEFT_CLICK);
                if (!e.ability.equalsIgnoreCase(s.ability()) || !sameClick) {
                    ok = false;
                    break;
                }
            }
            if (ok) return c;
        }
        return null;
    }

    private static void trigger(ServerPlayer player, BendingPlayer bp, Combo combo) {
        if (player.hasDisconnected() || !player.isAlive() || player.isSpectator()) return;
        if (!bp.isToggled() || bp.isChiBlocked() || !bp.canUse(combo) || bp.isOnCooldown(combo.name)) return;
        if (WorldEvents.blocks(player.serverLevel(), combo)) return;
        Scaling.enter(player, bp, combo);
        try {
            combo.start(player, bp);
        } catch (Exception ex) {
            KorraForge.LOGGER.error("Combo {} failed to start", combo.name, ex);
        } finally {
            Scaling.exit();
        }
    }

    /** Run combos queued last tick. Called every server tick. */
    public static void tick() {
        if (PENDING.isEmpty()) return;
        List<Runnable> run = new ArrayList<>(PENDING);
        PENDING.clear();
        run.forEach(Runnable::run);
    }

    /** Right click with an item in hand (not on a block): only IceBullet uses it. */
    public static void rightClickAir(ServerPlayer player, BendingPlayer bp) {
        Ability bound = bp.getBoundAbility(player);
        if (bound != null && bound.name.equals("IceBlast") && bp.canBend(player, bound)) WaterCombos.IceBullet.shoot(player, true);
    }

    /** Landing from a big fall with Catapult selected triggers EarthPillars. */
    public static void onFall(ServerPlayer player, BendingPlayer bp, float distance) {
        Ability bound = bp.getBoundAbility(player);
        if (bound == null || !bound.name.equals("Catapult") || !bp.canBend(player, bound)) return;
        Scaling.enter(player, bp, get(EarthCombos.EarthPillars.NAME));
        try {
            EarthCombos.EarthPillars.onLand(player, bp, distance);
        } finally {
            Scaling.exit();
        }
    }

    public static void forget(UUID uuid) {
        HISTORY.remove(uuid);
    }

    public static void clear() {
        HISTORY.clear();
        PENDING.clear();
    }

    /** "AirShield (sneak) > AirSuction (left click) > ..." */
    public static String sequenceText(Combo c) {
        StringBuilder sb = new StringBuilder();
        for (Combo.Step s : c.steps) {
            if (sb.length() > 0) sb.append(" > ");
            sb.append(s.ability()).append(" (").append(switch (s.click()) {
                case LEFT_CLICK -> "left click";
                case LEFT_CLICK_ENTITY -> "punch a target";
                case SNEAK_DOWN -> "press sneak";
                case SNEAK_UP -> "release sneak";
                case RIGHT_CLICK_BLOCK -> "right click a block";
            }).append(")");
        }
        return sb.toString();
    }
}
