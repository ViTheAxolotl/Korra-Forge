package com.avatarawakens.korraforge.core;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Definition of a bindable ability. The definition decides what happens when the player left-clicks or
 * starts sneaking with it on their selected slot; ongoing effects are ActiveAbility instances.
 */
public abstract class Ability {
    public final String name;
    public final Element element;
    public final String description;
    public final String instructions;
    /** The sub-element needed to use this ability, or null for a base ability. */
    public final SubElement subElement;
    /** The second element of a dual move (Mud Sling needs Water and Earth), or null for every other move. */
    public final Element partner;

    protected Ability(String name, Element element, String description, String instructions) {
        this(name, element, (SubElement) null, description, instructions);
    }

    protected Ability(String name, SubElement subElement, String description, String instructions) {
        this(name, subElement.parent, subElement, description, instructions);
    }

    /** A dual move: needs both elements. {@code element} is the first of the pair, {@code partner} the second. */
    protected Ability(String name, Element element, Element partner, String description, String instructions) {
        this.name = name;
        this.element = element;
        this.partner = partner;
        this.subElement = null;
        this.description = description;
        this.instructions = instructions;
    }

    private Ability(String name, Element element, SubElement subElement, String description, String instructions) {
        this.partner = null;
        this.name = name;
        this.element = element;
        this.subElement = subElement;
        this.description = description;
        this.instructions = instructions;
    }

    /** Chat color for this ability: the sub-element's color if it has one. */
    public net.minecraft.ChatFormatting color() {
        return subElement != null ? subElement.color : element.color;
    }

    /** Called when the player swings their main hand with this ability selected. */
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {}

    /** Called when the player starts sneaking with this ability selected. */
    public void onSneak(ServerPlayer player, BendingPlayer bp) {}

    /** Called when the player punches a living entity with this ability selected (used by chiblocking). */
    public void onHitEntity(ServerPlayer player, BendingPlayer bp, LivingEntity target) {}
}
