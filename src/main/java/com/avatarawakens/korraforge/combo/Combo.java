package com.avatarawakens.korraforge.combo;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.SubElement;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * A ProjectKorra combo: a move triggered by doing a sequence of clicks and sneaks with certain abilities selected.
 * Combos aren't bound to a slot; they trigger on their own when the last step of the sequence is done.
 */
public abstract class Combo extends Ability {
    /** The inputs ProjectKorra combos are built from. */
    public enum Click { LEFT_CLICK, LEFT_CLICK_ENTITY, SNEAK_DOWN, SNEAK_UP, RIGHT_CLICK_BLOCK }

    public record Step(String ability, Click click) {}

    public final List<Step> steps;

    protected Combo(String name, Element element, String description, String instructions, Step... steps) {
        super(name, element, description, instructions);
        this.steps = List.of(steps);
    }

    protected Combo(String name, SubElement sub, String description, String instructions, Step... steps) {
        super(name, sub, description, instructions);
        this.steps = List.of(steps);
    }

    protected static Step s(String ability, Click click) {
        return new Step(ability, click);
    }

    /** Start the combo (called the tick after its last step, when the player can use it and it isn't on cooldown). */
    public abstract void start(ServerPlayer player, BendingPlayer bp);
}
