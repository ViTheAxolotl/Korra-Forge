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
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Raise a pillar (left click) or a wall (sneak) of earth. Ported from ProjectKorra's RaiseEarth:
 * select range 20, height 6, wall width 6, speed 10 blocks/s, cooldown 0.5 s.
 * The raised earth reverts after a while, like PK's earth revert.
 */
public class RaiseEarth extends ActiveAbility {
    public static final String NAME = "RaiseEarth";
    static final double SELECT_RANGE = 20;
    static final int HEIGHT = 6;
    static final int WALL_WIDTH = 6;
    static final int TICKS_PER_BLOCK = 2;   // 10 blocks per second
    static final long COOLDOWN = 500;
    static final long REVERT_TIME = 30_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Defense: pull the ground up into a pillar or a wall.",
                    "Left click on earth to raise a pillar. Tap sneak while looking at earth to raise a wall.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            BlockPos target = targetEarth(player);
            if (target == null) return;
            AbilityManager.start(new RaiseEarth(player, bp, List.of(target)));
            bp.addCooldown(NAME, COOLDOWN);
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            BlockPos center = targetEarth(player);
            if (center == null) return;
            Vec3 look = player.getLookAngle();
            // The wall runs sideways to where you're looking.
            Direction side = Direction.getNearest(-look.z, 0, look.x);
            List<BlockPos> bases = new ArrayList<>();
            for (int i = -WALL_WIDTH / 2; i < WALL_WIDTH - WALL_WIDTH / 2; i++) {
                BlockPos base = findGround(player, center.relative(side, i));
                if (base != null) bases.add(base);
            }
            if (bases.isEmpty()) return;
            AbilityManager.start(new RaiseEarth(player, bp, bases));
            bp.addCooldown(NAME, COOLDOWN);
        }

        private static BlockPos targetEarth(ServerPlayer player) {
            BlockHitResult hit = Util.clip(player, SELECT_RANGE, ClipContext.Fluid.NONE);
            if (hit.getType() == HitResult.Type.MISS) return null;
            BlockPos pos = hit.getBlockPos();
            return Util.isEarth(player.serverLevel().getBlockState(pos)) ? pos : null;
        }

        /** The top earth block at this column, searching a few blocks up and down. */
        private static BlockPos findGround(ServerPlayer player, BlockPos near) {
            var level = player.serverLevel();
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos p = near.above(dy);
                if (Util.isEarth(level.getBlockState(p)) && level.getBlockState(p.above()).canBeReplaced()) return p;
            }
            return null;
        }
    }

    private final List<BlockPos> bases;
    private final List<BlockState> states = new ArrayList<>();
    private final boolean[] blocked;
    private int raised;

    public RaiseEarth(ServerPlayer player, BendingPlayer bp, List<BlockPos> bases) {
        super(player, bp);
        this.bases = bases;
        this.blocked = new boolean[bases.size()];
        for (BlockPos b : bases) states.add(level.getBlockState(b));
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (ticks % TICKS_PER_BLOCK != 0) return true;
        raised++;
        if (raised > Scaling.of("Height", HEIGHT)) return false;
        boolean any = false;
        for (int i = 0; i < bases.size(); i++) {
            if (blocked[i]) continue;
            BlockPos pos = bases.get(i).above(raised);
            BlockState here = level.getBlockState(pos);
            if (!here.canBeReplaced()) {
                blocked[i] = true;
                continue;
            }
            BlockState earth = states.get(i);
            if (!TempBlocks.place(level, pos, earth, REVERT_TIME, player)) {
                blocked[i] = true;
                continue;
            }
            any = true;
            liftEntities(pos);
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), Vec3.atCenterOf(pos), 6, 0.4, 0.05);
        }
        if (any) Util.sound(level, Vec3.atCenterOf(bases.get(0).above(raised)), SoundEvents.GRAVEL_BREAK, 0.7f, 0.7f);
        return any;
    }

    /** Push anything standing in the new block up and out of the way. */
    private void liftEntities(BlockPos pos) {
        for (Entity e : level.getEntities((Entity) null, new AABB(pos), en -> !en.isSpectator())) {
            e.setPos(e.getX(), pos.getY() + 1.0, e.getZ());
            Util.setVelocity(e, e.getDeltaMovement().add(0, 0.3, 0));
        }
    }
}
