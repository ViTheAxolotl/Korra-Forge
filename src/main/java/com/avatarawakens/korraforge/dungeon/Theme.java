package com.avatarawakens.korraforge.dungeon;

import com.avatarawakens.korraforge.core.Element;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Which temple a dungeon block belongs to. */
public enum Theme implements StringRepresentable {
    AIR(Element.AIR), WATER(Element.WATER), FIRE(Element.FIRE), EARTH(Element.EARTH);

    public static final EnumProperty<Theme> PROPERTY = EnumProperty.create("theme", Theme.class);
    public final Element element;

    Theme(Element element) { this.element = element; }

    @Override
    public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
}
