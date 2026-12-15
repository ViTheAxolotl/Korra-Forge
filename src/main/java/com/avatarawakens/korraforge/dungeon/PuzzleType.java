package com.avatarawakens.korraforge.dungeon;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** What a Puzzle Controller watches. */
public enum PuzzleType implements StringRepresentable {
    /** Chimes or braziers: repeat the order it shows you. */
    SEQUENCE,
    /** Levers: match the lit/unlit hint blocks two above each lever. */
    LEVERS,
    /** Cauldrons: fill them all with water. */
    FOUNTAINS,
    /** A trap: when a player steps close, the loose ceiling nearby falls. */
    COLLAPSE,
    /** Weather vanes: turn them all to face the lit tower; turning one also turns the next. */
    VANES,
    /** Sluice gates: levers flood or drain a pool (the box between two Light markers just outside its far corners); once it has been turned the other way from how it began, the seals open. */
    TIDE,
    /** Scales: every pressure plate must be held down at once (an item thrown onto it will do). When it is solved, Sleeping Stone wakes into a bridge. */
    PLATES,
    /** Slag sluices: the Tide puzzle with lava (levers drain or fill a lava basin). */
    SLAG;

    public static final EnumProperty<PuzzleType> PROPERTY = EnumProperty.create("puzzle", PuzzleType.class);

    @Override
    public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
}
