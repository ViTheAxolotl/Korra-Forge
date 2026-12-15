package com.avatarawakens.korraforge.core;

import net.minecraft.ChatFormatting;

import java.util.Locale;

public enum Element {
    AIR("Air", ChatFormatting.GRAY),
    WATER("Water", ChatFormatting.AQUA),
    EARTH("Earth", ChatFormatting.GREEN),
    FIRE("Fire", ChatFormatting.RED),
    CHI("Chi", ChatFormatting.GOLD);

    public final String displayName;
    public final ChatFormatting color;

    Element(String displayName, ChatFormatting color) {
        this.displayName = displayName;
        this.color = color;
    }

    public static Element fromName(String name) {
        if (name == null) return null;
        String n = name.trim().toLowerCase(Locale.ROOT);
        for (Element e : values()) {
            if (e.name().toLowerCase(Locale.ROOT).equals(n)
                    || (e.name().toLowerCase(Locale.ROOT) + "bending").equals(n)
                    || (e.name().toLowerCase(Locale.ROOT) + "bender").equals(n)) {
                return e;
            }
        }
        return null;
    }
}
