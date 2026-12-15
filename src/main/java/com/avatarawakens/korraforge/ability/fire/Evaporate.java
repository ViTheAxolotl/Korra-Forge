package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Evaporate (Avatar Awakens utility, unlocks at level 11): tap sneak at water to boil it away in a 3-block radius,
 * kelp and seagrass included. The water comes back after 5 minutes. Good for clearing a flooded cave or getting at
 * ores under a lake. Range 15, cooldown 10 s.
 */
public class Evaporate extends Ability {
    public static final String NAME = "Evaporate";
    static final double RANGE = 15;
    static final double RADIUS = 3;
    static final long DURATION = 300_000;
    static final long COOLDOWN = 10_000;

    public static class Def extends Evaporate {}

    public Evaporate() {
        super(NAME, Element.FIRE, "Utility: boil away the water around a spot for 5 minutes, to clear a flooded cave or reach ores under a lake.",
                "Look at water (or stand in it) and tap sneak. Clears a 3-block radius.");
    }

    @Override
    public void onSneak(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        ServerLevel level = player.serverLevel();
        BlockPos centre;
        if (player.isInWater()) {
            centre = player.blockPosition();
        } else {
            BlockHitResult hit = Util.clip(player, Scaling.of("Range", RANGE), ClipContext.Fluid.ANY);
            if (hit.getType() == HitResult.Type.MISS) return;
            centre = hit.getBlockPos();
        }
        double r = Scaling.of("Radius", RADIUS);
        int ri = (int) Math.ceil(r);
        int cleared = 0;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-ri, -ri, -ri), centre.offset(ri, ri, ri))) {
            if (p.distSqr(centre) > r * r) continue;
            BlockState s = level.getBlockState(p);
            boolean water = s.is(Blocks.WATER) || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT) || s.is(Blocks.SEAGRASS) || s.is(Blocks.TALL_SEAGRASS);
            if (!water || TempBlocks.isTemp(level, p)) continue;
            // Flag 2: no neighbour updates, so the water around doesn't rush straight back in.
            if (TempBlocks.place(level, p.immutable(), Blocks.AIR.defaultBlockState(), DURATION, player, 2)) {
                cleared++;
                if (level.random.nextInt(3) == 0) Util.particles(level, ParticleTypes.CLOUD, Vec3.atCenterOf(p), 2, 0.3, 0.05);
            }
        }
        if (cleared == 0) {
            player.displayClientMessage(Component.literal("There's no water there to boil away.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Util.sound(level, Vec3.atCenterOf(centre), SoundEvents.FIRE_EXTINGUISH, 1.2f, 0.7f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
