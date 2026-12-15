package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.PlacedBlock;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Geode (Avatar Awakens utility, unlocks at level 8): left click stone or earth to turn it into a glowing block of
 * amethyst. (Amethyst gives off no light by itself, so an invisible light sits on the face you clicked.) It turns
 * back after 5 minutes; mining it just turns it back early, with no drops. Up to 8 at once (the oldest turns back).
 * Range 10, cooldown 0.5 s. Ores can't be changed.
 */
public class Geode extends Ability {
    public static final String NAME = "Geode";
    static final double RANGE = 10;
    static final long DURATION = PlacedBlock.FIVE_MINUTES;
    static final int MAX_LIGHTS = 8;
    static final long COOLDOWN = 500;

    public static class Def extends Geode {}

    public Geode() {
        super(NAME, Element.EARTH, "Utility (light): coax the crystal out of stone, turning a block of earth into glowing amethyst. Up to 8 at once; each turns back after 5 minutes.",
                "Left click stone, dirt, sand or other earth. Mining it just turns it back (no drops).");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        var level = player.serverLevel();
        BlockHitResult hit = Util.clip(player, Scaling.of("Range", RANGE), ClipContext.Fluid.NONE);
        if (hit.getType() == HitResult.Type.MISS) return;
        BlockPos pos = hit.getBlockPos();
        if (!Util.isEarth(level.getBlockState(pos)) || TempBlocks.isTemp(level, pos)
                || !PlacedBlock.place(player, bp, NAME, pos, Blocks.AMETHYST_BLOCK.defaultBlockState(), DURATION, MAX_LIGHTS,
                ParticleTypes.WAX_OFF, 0, pos.relative(hit.getDirection()))) {
            player.displayClientMessage(Component.literal("Left click natural stone or earth.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Util.particles(level, ParticleTypes.WAX_OFF, Vec3.atCenterOf(pos), 15, 0.5, 0.05);
        Util.sound(level, Vec3.atCenterOf(pos), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f, 1.2f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
