package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Dig through earth. Ported from ProjectKorra's EarthTunnel: range 10, radius up to 1, while sneaking.
 * Dug earth refills after 5 minutes (PK's revert time), so tunnels don't scar the world.
 */
public class EarthTunnel extends ActiveAbility {
    public static final String NAME = "EarthTunnel";
    static final double RANGE = 10;
    static final double MAX_RADIUS = 1;
    static final long REVERT_TIME = 300_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Utility: bore a tunnel through the earth in front of you.",
                    "Hold sneak while looking at earth to dig a tunnel in that direction.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (!AbilityManager.has(player, EarthTunnel.class)) AbilityManager.start(new EarthTunnel(player, bp));
        }
    }

    private double depth = 1;

    public EarthTunnel(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME)) return false;
        if (depth > Scaling.of("Range", RANGE)) depth = 1;   // start over from your current position and aim
        Vec3 point = player.getEyePosition().add(player.getLookAngle().scale(depth));
        BlockPos center = BlockPos.containing(point);
        int dug = 0;
        int r = (int) Math.ceil(MAX_RADIUS);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            if (Vec3.atCenterOf(pos).distanceTo(point) > MAX_RADIUS + 0.5) continue;
            BlockState s = level.getBlockState(pos);
            if (!Util.isEarth(s)) continue;
            BlockPos p = pos.immutable();
            if (TempBlocks.place(level, p, Blocks.AIR.defaultBlockState(), REVERT_TIME, player)) {
                dug++;
                Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, s), Vec3.atCenterOf(p), 4, 0.3, 0.05);
            }
        }
        if (dug > 0 && ticks % 4 == 0) Util.sound(level, point, SoundEvents.GRAVEL_BREAK, 0.6f, 0.8f);
        depth += 0.5;
        return true;
    }
}
