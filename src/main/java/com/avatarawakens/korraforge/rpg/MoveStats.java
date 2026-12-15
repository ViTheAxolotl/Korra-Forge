package com.avatarawakens.korraforge.rpg;

import com.avatarawakens.korraforge.core.Ability;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A move's base numbers (damage, cooldown, range...) for the bending menu, so it can show what the move actually
 * does at your level instead of just a percentage. Read from the move's own constants (DAMAGE, COOLDOWN, RANGE...).
 */
final class MoveStats {
    record Stat(String attribute, double base) {}

    /**
     * Scaling attribute -> the constant names that can hold it (first found wins), in the order they're shown.
     * Moves that keep their numbers in a stats object (IceBlast, IceSpike's shard) are read from its fields instead,
     * e.g. STATS.damage.
     */
    private static final Map<String, String[]> FIELDS = new LinkedHashMap<>();
    static {
        FIELDS.put("Damage", new String[]{"DAMAGE", "MAX_DAMAGE", "FROST_DAMAGE"});
        FIELDS.put("Cooldown", new String[]{"COOLDOWN"});
        FIELDS.put("ChargeTime", new String[]{"CHARGE_TIME"});
        FIELDS.put("Range", new String[]{"RANGE"});
        FIELDS.put("Radius", new String[]{"RADIUS"});
        FIELDS.put("Duration", new String[]{"DURATION"});
        FIELDS.put("Speed", new String[]{"SPEED"});
        FIELDS.put("Knockback", new String[]{"KNOCKBACK"});
    }

    /** Field names inside a stats object, per attribute. */
    private static final Map<String, String> OBJECT_FIELDS = Map.of("Damage", "damage", "Range", "range", "Speed", "blocksPerTick");

    private static final Map<Class<?>, List<Stat>> CACHE = new HashMap<>();

    private MoveStats() {}

    static List<Stat> of(Ability ability) {
        return CACHE.computeIfAbsent(ability.getClass(), MoveStats::read);
    }

    /** Look in the move's class, its parent classes, then the class it's written inside. */
    private static List<Stat> read(Class<?> type) {
        List<Class<?>> places = new ArrayList<>();
        for (Class<?> c = type; c != null && c != Ability.class && c != Object.class; c = c.getSuperclass()) places.add(c);
        if (type.getEnclosingClass() != null) places.add(type.getEnclosingClass());
        List<Stat> out = new ArrayList<>();
        for (Map.Entry<String, String[]> f : FIELDS.entrySet()) {
            Double found = null;
            search:
            for (Class<?> c : places) {
                for (String name : f.getValue()) {
                    found = constant(c, name);
                    if (found != null) break search;
                }
            }
            if (found == null && OBJECT_FIELDS.containsKey(f.getKey())) {
                for (Class<?> c : places) {
                    found = fromStatsObject(c, OBJECT_FIELDS.get(f.getKey()));
                    if (found != null) break;
                }
            }
            if (found != null && found > 0) out.add(new Stat(f.getKey(), found));
        }
        return out;
    }

    /** A number field inside a static stats object of the class, e.g. IceBlast.STATS.damage. */
    private static Double fromStatsObject(Class<?> c, String fieldName) {
        for (Field holder : c.getDeclaredFields()) {
            if (!Modifier.isStatic(holder.getModifiers()) || holder.getType().isPrimitive() || holder.getType() == String.class) continue;
            try {
                holder.setAccessible(true);
                Object obj = holder.get(null);
                if (obj == null) continue;
                Field f = obj.getClass().getDeclaredField(fieldName);
                f.setAccessible(true);
                Object v = f.get(obj);
                if (v instanceof Number n) return n.doubleValue();
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return null;
    }

    private static Double constant(Class<?> c, String name) {
        try {
            Field field = c.getDeclaredField(name);
            if (!Modifier.isStatic(field.getModifiers())) return null;
            field.setAccessible(true);
            Object v = field.get(null);
            return v instanceof Number n ? n.doubleValue() : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** A value in words: damage in hearts, times in seconds, distances in blocks. */
    static String format(String attribute, double value) {
        return switch (attribute) {
            case "Damage" -> trim(value / 2.0) + (value / 2.0 == 1.0 ? " heart" : " hearts");
            case "Cooldown", "ChargeTime", "Duration" -> trim(value / 1000.0) + "s";
            case "Range", "Radius" -> trim(value) + " blocks";
            default -> trim(value);
        };
    }

    /** The difference, signed, in the same units. */
    static String formatChange(String attribute, double delta) {
        String s = format(attribute, Math.abs(delta));
        return (delta >= 0 ? "+" : "-") + s;
    }

    private static String trim(double v) {
        String s = String.format(Locale.ROOT, "%.2f", v);
        if (s.contains(".")) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s;
    }
}
