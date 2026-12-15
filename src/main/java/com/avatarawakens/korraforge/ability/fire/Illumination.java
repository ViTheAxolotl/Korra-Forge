package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.Vec3;

/**
 * Carry a small flame that lights up the area around you. Ported from ProjectKorra's Illumination
 * (light level 13). Uses an invisible light block that follows you; nothing is left behind.
 */
public class Illumination extends ActiveAbility {
    public static final String NAME = "Illumination";
    static final int LIGHT_LEVEL = 13;
    static final long COOLDOWN = 500;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, "Utility: a small flame that lights up dark places around you.",
                    "Left click to light up your surroundings. Left click again to put the light out.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            Illumination existing = AbilityManager.get(player, Illumination.class);
            if (existing != null) {
                AbilityManager.remove(existing);
                return;
            }
            if (bp.isOnCooldown(NAME)) return;
            AbilityManager.start(new Illumination(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    private BlockPos lit;

    public Illumination(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (player.isInWater()) return false;
        BlockPos head = player.blockPosition().above();
        if (!head.equals(lit)) {
            if (lit != null) TempBlocks.revert(level, lit);
            lit = null;
            if (level.getBlockState(head).isAir()
                    && TempBlocks.place(level, head, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, LIGHT_LEVEL), 2000, null)) {
                lit = head;
            }
        } else {
            // Keep it from expiring while you stand still.
            TempBlocks.place(level, lit, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, LIGHT_LEVEL), 2000, null);
        }
        if (ticks % 5 == 0) {
            Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0, -0.5, 0);
            Util.particles(level, ParticleTypes.FLAME, hand, 1, 0.02, 0.0);
        }
        return true;
    }

    @Override
    public void onRemove() {
        if (lit != null) TempBlocks.revert(level, lit);
    }
}
