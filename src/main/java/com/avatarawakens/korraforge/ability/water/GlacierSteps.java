package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * GlacierSteps (Avatar Awakens utility, unlocks at level 10): left click to freeze a 1-wide path of packed ice
 * about 10 blocks out where you're looking. Look level for a bridge, up for a staircase, down for steps going down.
 * Works over land, water and lava. Needs water access. Lasts 5 minutes (1 minute over lava); two paths at a time, so
 * a third melts the oldest. Mining the ice just removes it. Cooldown 3 s.
 */
public class GlacierSteps extends ActiveAbility {
    public static final String NAME = "GlacierSteps";
    static final double RANGE = 10;
    static final long DURATION = 300_000;
    static final long LAVA_DURATION = 60_000;
    static final long COOLDOWN = 3000;
    static final int MAX_PATHS = 2;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, "Utility (bridging and climbing): freeze a path of ice where you're looking: a bridge, a staircase up a cliff, or a way across lava.",
                    "Left click. Look level for a bridge, up for stairs (jump up each step), down to go down. Needs water nearby, rain, or a water bottle. Two paths at a time.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            if (!WaterUtil.hasWaterAccess(player, 8)) {
                player.displayClientMessage(Component.literal("You need water nearby, rain, or a water bottle.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            Vec3 look = player.getLookAngle();
            double flatLen = Math.sqrt(look.x * look.x + look.z * look.z);
            if (flatLen < 0.15) {
                player.displayClientMessage(Component.literal("Look further ahead to make a path.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            // Two paths at a time, so making the next one while standing on the last doesn't drop you.
            var paths = AbilityManager.getAll(player, GlacierSteps.class);
            if (paths.size() >= MAX_PATHS) {
                GlacierSteps oldest = paths.get(0);
                oldest.melt = true;
                AbilityManager.remove(oldest);
            }
            AbilityManager.start(new GlacierSteps(player, bp, Scaling.of("Range", RANGE)));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.GLASS_PLACE, 1.0f, 0.8f);
        }
    }

    private final List<BlockPos> path = new ArrayList<>();
    private final List<BlockPos> placed = new ArrayList<>();
    private int next;
    boolean melt;

    public GlacierSteps(ServerPlayer player, BendingPlayer bp, double range) {
        super(player, bp);
        Vec3 look = player.getLookAngle();
        double flatLen = Math.sqrt(look.x * look.x + look.z * look.z);
        double dx = look.x / flatLen, dz = look.z / flatLen;
        double slope = Math.max(-1.0, Math.min(1.0, look.y / flatLen));
        if (Math.abs(slope) < 0.3) slope = 0; // close to level: a flat bridge
        else slope = Math.signum(slope); // otherwise a proper staircase, one up (or down) per block
        int baseY = (int) Math.floor(player.getY() - 0.01) - 1;
        for (int i = 1; i <= (int) range; i++) {
            BlockPos p = BlockPos.containing(player.getX() + dx * i, baseY + Math.round(i * slope), player.getZ() + dz * i);
            if (!path.contains(p)) path.add(p);
        }
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        for (int n = 0; n < 2 && next < path.size(); n++, next++) {
            BlockPos p = path.get(next);
            BlockState here = level.getBlockState(p);
            if (!(here.isAir() || here.canBeReplaced() || !level.getFluidState(p).isEmpty()) || TempBlocks.isTemp(level, p)) continue;
            boolean lava = level.getFluidState(p).is(FluidTags.LAVA);
            if (TempBlocks.place(level, p, Blocks.PACKED_ICE.defaultBlockState(), lava ? LAVA_DURATION : DURATION, player)) {
                placed.add(p);
                Util.particles(level, ParticleTypes.SNOWFLAKE, Vec3.atCenterOf(p).add(0, 0.6, 0), 4, 0.3, 0.01);
                if (lava) Util.particles(level, ParticleTypes.CLOUD, Vec3.atCenterOf(p).add(0, 0.6, 0), 3, 0.3, 0.02);
            }
        }
        if (next < path.size() && ticks % 2 == 0) Util.sound(level, player.position(), SoundEvents.GLASS_PLACE, 0.4f, 1.4f);
        return elapsed() < DURATION;
    }

    @Override
    public void onRemove() {
        if (!melt) return; // time up (TempBlocks melts it) or you logged off (it stays until its time runs out)
        for (BlockPos p : placed) {
            if (TempBlocks.isTemp(level, p) && level.getBlockState(p).is(Blocks.PACKED_ICE)) TempBlocks.revert(level, p);
        }
    }
}
