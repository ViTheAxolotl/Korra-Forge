package com.avatarawakens.korraforge.rpg;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.SubElement;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.world.BossEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One RPG world event (Full Moon, Sozin's Comet...). Loaded from config/korraforge/worldevents/<name>.json,
 * which use the same fields as ProjectKorraRPG's WorldEvents/*.yml files.
 */
public final class WorldEvent {
    public enum Time { DAY, NIGHT, BOTH }

    public final String name;
    public final String description;
    public final List<String> aliases;
    /** Entries like "Damage::MULTIPLICATION" or "Cooldown::DIVISION". */
    public final List<String> attributes;
    public final List<Element> elements;
    public final List<SubElement> subElements;
    public final Time time;
    public final int frequency;
    /** Strength of the event. 0 (or less) means the affected bending stops working. */
    public final double modifier;
    public final String startMessage;
    public final String endMessage;
    public final boolean darkenSky;
    public final boolean createFog;
    public final List<String> blacklist;
    public final ChatFormatting textColor;
    public final BossEvent.BossBarColor barColor;

    private WorldEvent(String name, String description, List<String> aliases, List<String> attributes, List<Element> elements,
                       List<SubElement> subElements, Time time, int frequency, double modifier, String startMessage, String endMessage,
                       boolean darkenSky, boolean createFog, List<String> blacklist, ChatFormatting textColor, BossEvent.BossBarColor barColor) {
        this.name = name;
        this.description = description;
        this.aliases = aliases;
        this.attributes = attributes;
        this.elements = elements;
        this.subElements = subElements;
        this.time = time;
        this.frequency = Math.max(1, frequency);
        this.modifier = modifier;
        this.startMessage = startMessage;
        this.endMessage = endMessage;
        this.darkenSky = darkenSky;
        this.createFog = createFog;
        this.blacklist = blacklist;
        this.textColor = textColor;
        this.barColor = barColor;
    }

    /** True if this event changes the given ability (its sub-element, or else its element, is listed). */
    public boolean affects(Ability ability) {
        if (ability.subElement != null && subElements.contains(ability.subElement)) return true;
        return elements.contains(ability.element);
    }

    public boolean matches(String nameOrAlias) {
        String n = nameOrAlias.toLowerCase(Locale.ROOT);
        return name.toLowerCase(Locale.ROOT).equals(n) || aliases.stream().anyMatch(a -> a.equalsIgnoreCase(n));
    }

    // ---- JSON ----

    static WorldEvent fromJson(JsonObject o) {
        String name = str(o, "name", null);
        if (name == null || name.isEmpty()) throw new IllegalArgumentException("missing \"name\"");
        List<Element> els = new ArrayList<>();
        List<SubElement> subs = new ArrayList<>();
        for (String e : list(o, "elements")) {
            Element el = Element.fromName(e);
            SubElement sub = SubElement.fromName(e);
            if (el != null) els.add(el);
            else if (sub != null) subs.add(sub);
        }
        if (els.isEmpty() && subs.isEmpty()) throw new IllegalArgumentException("\"elements\" is empty or unknown");
        Time time;
        try {
            time = Time.valueOf(str(o, "time", "BOTH").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            time = Time.BOTH;
        }
        ChatFormatting text = ChatFormatting.getByName(str(o, "text-color", "WHITE"));
        if (text == null) text = ChatFormatting.WHITE;
        BossEvent.BossBarColor bar = BossEvent.BossBarColor.byName(str(o, "bar-color", "WHITE").toLowerCase(Locale.ROOT));
        return new WorldEvent(name, str(o, "description", ""), list(o, "aliases"), list(o, "attributes"), els, subs, time,
                o.has("frequency") ? o.get("frequency").getAsInt() : 1, o.has("modifier") ? o.get("modifier").getAsDouble() : 1.0,
                str(o, "start-message", name + " has begun!"), str(o, "end-message", name + " has ended!"),
                o.has("darken-sky") && o.get("darken-sky").getAsBoolean(), o.has("create-fog") && o.get("create-fog").getAsBoolean(),
                list(o, "event-blacklist"), text, bar);
    }

    private static String str(JsonObject o, String key, String def) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : def;
    }

    private static List<String> list(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (o.has(key) && o.get(key).isJsonArray()) for (var e : o.getAsJsonArray(key)) out.add(e.getAsString());
        return out;
    }

    // ---- the six default events (same as ProjectKorraRPG's) ----

    static final String MULT = "::MULTIPLICATION";
    static final String DIV = "::DIVISION";

    static List<JsonObject> defaults() {
        List<JsonObject> out = new ArrayList<>();
        out.add(make("FullMoon", List.of("fm", "fullm", "fmoon", "moon"),
                List.of("Damage" + MULT, "Height" + MULT, "Range" + MULT, "Width" + MULT, "Knockback" + MULT, "ChargeTime" + DIV, "Cooldown" + DIV, "Speed" + MULT),
                List.of("Water"), "blue", "dark_aqua", 3.0, 8, "NIGHT",
                "When the full moon rises overhead waterbending is greatly enhanced due to its lunar affinity. This is almost always to the point where a single waterbender can overpower multiple opponents with relative ease.",
                "A full moon is rising, empowering waterbending like never before.",
                "The full moon has passed, waterbending is no longer empowered!", false, List.of()));
        out.add(make("SozinsComet", List.of("sc", "sozinsc", "scomet", "comet"),
                List.of("Damage" + MULT, "Range" + MULT, "Knockback" + MULT, "ChargeTime" + DIV, "Duration" + MULT, "Speed" + MULT, "Width" + MULT),
                List.of("Fire"), "red", "dark_red", 5.0, 100, "BOTH",
                "As Sozin's Comet streaks through the upper atmosphere, firebending is drastically enhanced. With an extraterrestrial heat source so much closer to the planet than the Sun, all firebenders become capable of massive destruction.",
                "Sozin's Comet is passing overhead! Firebending is now at its most powerful.",
                "Sozin's comet has passed, firebending is no longer empowered!", true, List.of("SolarEclipse")));
        out.add(make("SolarEclipse", List.of("se", "solare", "seclipse", "solar"), List.of(), List.of("Fire"), "red", "red", 0.0, 14, "DAY",
                "As the sky darkens during a solar eclipse, all firebending subsides. Firebenders typically draw their power from the sun and are unable to do so while their connection is temporarily severed.",
                "A solar eclipse is out! Firebenders are temporarily powerless.", "The solar eclipse has ended!", false, List.of()));
        out.add(make("LunarEclipse", List.of("le", "lunare", "leclipse", "lunar"), List.of(), List.of("Water"), "blue", "aqua", 0.0, 22, "NIGHT",
                "As the moon darkens during a lunar eclipse, all waterbending subsides. Waterbenders typically draw their power from the moon and are unable to do so while their connection is temporarily severed.",
                "A lunar eclipse is out! Waterbenders are temporarily powerless.", "The lunar eclipse has ended!", false, List.of("FullMoon")));
        out.add(make("HarmonicConvergence", List.of("hc", "harmonic", "convergence", "hconvergence"),
                List.of("Damage" + MULT, "ChargeTime" + DIV, "Cooldown" + DIV, "Knockback" + MULT, "Duration" + MULT, "Width" + MULT, "Speed" + MULT, "Height" + MULT),
                List.of("Air", "Earth", "Fire", "Water"), "pink", "white", 3.0, 10000, "BOTH",
                "Harmonic Convergence is a supernatural phenomenon that occurs once every ten thousand years. When the planets align, spiritual energy is greatly amplified, causing the spirit portals at the North and South Poles to merge, while an aura of spirit energy envelops the Earth.",
                "Harmonic Convergence has flooded the world with spiritual energy, empowering all bending for the day!",
                "Harmonic Convergence has ended!", false, List.of("SolarEclipse", "LunarEclipse")));
        out.add(make("BloodMoon", List.of("bloodm", "bm", "bmoon"), List.of(), List.of("Fire", "Water"), "red", "dark_aqua", 0.0, 64, "NIGHT",
                "A bloodmoon occurs when someone disgraces the moon spirit, subsequently causing the moon to turn a blood-red and breaking firebenders and waterbenders spiritual connections!",
                "Someone disgraced the moon spirit and has caused the moon to turn blood-red and causing firebending and waterbending to subside. Firebenders and waterbenders are powerless!",
                "The moon spirit has been restored and the blood moon has gone away!", false, List.of("SozinsComet", "LunarEclipse", "FullMoon")));
        return out;
    }

    private static JsonObject make(String name, List<String> aliases, List<String> attributes, List<String> elements, String bar, String text,
                                   double modifier, int frequency, String time, String description, String start, String end,
                                   boolean darkenSky, List<String> blacklist) {
        JsonObject o = new JsonObject();
        o.addProperty("name", name);
        o.addProperty("description", description);
        o.add("aliases", array(aliases));
        o.add("attributes", array(attributes));
        o.add("elements", array(elements));
        o.addProperty("time", time);
        o.addProperty("frequency", frequency);
        o.addProperty("modifier", modifier);
        o.addProperty("start-message", start);
        o.addProperty("end-message", end);
        o.addProperty("darken-sky", darkenSky);
        o.addProperty("create-fog", false);
        o.add("event-blacklist", array(blacklist));
        o.addProperty("text-color", text);
        o.addProperty("bar-color", bar);
        return o;
    }

    private static JsonArray array(List<String> items) {
        JsonArray a = new JsonArray();
        items.forEach(a::add);
        return a;
    }
}
