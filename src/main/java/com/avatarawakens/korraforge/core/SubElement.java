package com.avatarawakens.korraforge.core;

import net.minecraft.ChatFormatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ProjectKorra's sub-elements. Benders get the "standard" ones of their element automatically (ProjectKorra gives
 * them to everyone through default permissions); Blood, Flight, Spiritual and BlueFire have to be granted by an admin
 * with /bending add.
 */
public enum SubElement {
    FLIGHT("Flight", Element.AIR, false),
    SPIRITUAL("Spiritual", Element.AIR, false),
    BLOOD("Blood", Element.WATER, false),
    HEALING("Healing", Element.WATER, true),
    ICE("Ice", Element.WATER, true),
    PLANT("Plant", Element.WATER, true),
    LAVA("Lava", Element.EARTH, true),
    METAL("Metal", Element.EARTH, true),
    SAND("Sand", Element.EARTH, true),
    LIGHTNING("Lightning", Element.FIRE, true),
    COMBUSTION("Combustion", Element.FIRE, true),
    BLUE_FIRE("BlueFire", Element.FIRE, false);

    public final String displayName;
    public final Element parent;
    /** True if every bender of the parent element gets this automatically. */
    public final boolean standard;
    public final ChatFormatting color;

    SubElement(String displayName, Element parent, boolean standard) {
        this.displayName = displayName;
        this.parent = parent;
        this.standard = standard;
        this.color = subColor(parent);
    }

    /** ProjectKorra's default sub-element colors are the darker shade of the parent's color. */
    private static ChatFormatting subColor(Element e) {
        return switch (e) {
            case AIR -> ChatFormatting.DARK_GRAY;
            case WATER -> ChatFormatting.DARK_AQUA;
            case EARTH -> ChatFormatting.DARK_GREEN;
            case FIRE -> ChatFormatting.DARK_RED;
            case CHI -> ChatFormatting.YELLOW;
        };
    }

    public static SubElement fromName(String name) {
        if (name == null) return null;
        String n = name.trim().toLowerCase(Locale.ROOT).replace("_", "");
        for (SubElement s : values()) {
            String base = s.displayName.toLowerCase(Locale.ROOT);
            if (base.equals(n) || (base + "bending").equals(n) || (base + "bender").equals(n)) return s;
        }
        return null;
    }

    public static List<SubElement> of(Element parent) {
        List<SubElement> out = new ArrayList<>();
        for (SubElement s : values()) if (s.parent == parent) out.add(s);
        return out;
    }
}
