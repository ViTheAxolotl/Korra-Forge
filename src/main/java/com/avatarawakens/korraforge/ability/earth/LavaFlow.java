package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * Melt earth into lava, or cool lava into stone. Ported from ProjectKorra's LavaFlow:
 * Shift: hold sneak to melt the ground around you into a spreading pool of lava (up to radius 7), keeping a
 *   1.5-block platform under you. When you let go, the lava cools back 10 s later. Cooldown 20 s.
 * Click on earth (range 10): after 1.5 s the earth there melts into lava (radius 5) for 7 s. Cooldown 10 s.
 * Click on lava (range 10): cool the lava (radius 5) into stone for 20 s. Cooldown 0.5 s.
 * Lava is only placed where it's walled in by ground on every side, so it never flows out over the land.
 */
public final class LavaFlow {
    public static final String NAME = "LavaFlow";
    static final long SHIFT_COOLDOWN = 20_000;
    static final long SHIFT_CLEANUP = 10_000;
    static final double SHIFT_RADIUS = 7;
    static final double PLATFORM_RADIUS = 1.5;
    /** Radius growth per tick while holding sneak (ProjectKorra's 0.01 felt far too slow here). */
    static final double SHIFT_FLOW_SPEED = 0.05;
    static final long SHIFT_MAX_HOLD = 15_000;
    static final double CLICK_RANGE = 10;
    static final double CLICK_RADIUS = 5;
    static final long CLICK_LAVA_COOLDOWN = 10_000;
    static final long CLICK_LAVA_CLEANUP = 7000;
    static final long CLICK_LAVA_DELAY = 1500;
    static final double CLICK_LAVA_SPEED = 0.045;
    static final long CLICK_LAND_COOLDOWN = 500;
    static final String COOL_KEY = NAME + "Cool";
    static final long CLICK_LAND_CLEANUP = 20_000;
    static final double CLICK_LAND_SPEED = 0.10;
    static final int UPWARD = 2;
    static final int DOWNWARD = 4;

    private LavaFlow() {}

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.LAVA, "Zone control: melt the ground into lava, or cool lava back into stone.",
                    "Hold sneak to melt the ground around you into lava. Left click on earth to melt it into a lava pool after a moment, or left click on lava to cool it into stone.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Shift.class)) return;
            AbilityManager.start(new Shift(player, bp));
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            ServerLevel level = player.serverLevel();
            BlockHitResult hit = Util.clip(player, CLICK_RANGE, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() == HitResult.Type.MISS) return;
            BlockPos pos = hit.getBlockPos();
            if (isLava(level, pos)) {
                // Cooling has its own short cooldown, so you can always cool the lava you just made.
                if (bp.isOnCooldown(COOL_KEY)) return;
                AbilityManager.start(new Click(player, bp, pos.immutable(), false));
                bp.addCooldown(COOL_KEY, CLICK_LAND_COOLDOWN);
            } else if (Util.isEarth(level.getBlockState(pos))) {
                if (bp.isOnCooldown(NAME)) {
                    player.displayClientMessage(Component.literal(String.format("LavaFlow is recharging (%.0fs).",
                            bp.cooldownRemaining(NAME) / 1000.0)).withStyle(ChatFormatting.GRAY), true);
                    return;
                }
                AbilityManager.start(new Click(player, bp, pos.immutable(), true));
                bp.addCooldown(NAME, CLICK_LAVA_COOLDOWN);
            } else {
                player.displayClientMessage(Component.literal("Look at earth or lava.").withStyle(ChatFormatting.GRAY), true);
            }
        }
    }

    static boolean isLava(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.LAVA) && level.getBlockState(pos).is(Blocks.LAVA);
    }

    /** The surface block of the column at (x, z), near the given height, or null. */
    static BlockPos topBlock(ServerLevel level, int x, int y, int z) {
        for (int dy = UPWARD; dy >= -DOWNWARD; dy--) {
            BlockPos p = new BlockPos(x, y + dy, z);
            BlockState s = level.getBlockState(p);
            if (s.isAir() || s.canBeReplaced()) continue;
            BlockState above = level.getBlockState(p.above());
            if (above.isAir() || above.canBeReplaced() || above.is(Blocks.LAVA)) return p;
        }
        return null;
    }

    /** Melt one earth block into lava if it's walled in, so the lava can't run off. */
    static boolean melt(ServerLevel level, BlockPos pos, long durationMs, ServerPlayer player) {
        if (!Util.isEarth(level.getBlockState(pos)) && !isLava(level, pos)) return false;
        if (!Util.isSolid(level, pos.below()) && !isLava(level, pos.below())) return false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = pos.relative(d);
            if (!Util.isSolid(level, n) && !isLava(level, n)) return false;
        }
        // Clear grass, flowers and snow sitting on top so the lava is visible and nothing floats.
        BlockState above = level.getBlockState(pos.above());
        if (!above.isAir() && above.canBeReplaced() && !above.liquid()) {
            TempBlocks.place(level, pos.above(), Blocks.AIR.defaultBlockState(), durationMs, player);
        }
        return TempBlocks.place(level, pos, Blocks.LAVA.defaultBlockState(), durationMs, player);
    }

    /** Holding sneak: a lava pool spreading out around you. */
    static class Shift extends ActiveAbility {
        private final Vec3 origin;
        private double radius;
        private final Set<BlockPos> melted = new HashSet<>();

        Shift(ServerPlayer player, BendingPlayer bp) {
            super(player, bp);
            this.origin = player.position();
        }

        @Override
        public String name() { return NAME; }

        @Override
        public boolean tick() {
            if (!player.isShiftKeyDown() || !stillBound(NAME) || elapsed() > SHIFT_MAX_HOLD) return false;
            radius = Math.min(SHIFT_RADIUS, radius + SHIFT_FLOW_SPEED);
            int r = (int) Math.ceil(radius);
            int y = (int) Math.floor(origin.y) - 1;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    double d2 = x * x + z * z;
                    if (d2 <= PLATFORM_RADIUS * PLATFORM_RADIUS || d2 > radius * radius) continue;
                    BlockPos top = topBlock(level, (int) Math.floor(origin.x) + x, y, (int) Math.floor(origin.z) + z);
                    // Skip columns that are already lava on top, so the pool never digs downward.
                    if (top == null || melted.contains(top) || isLava(level, top.above())) continue;
                    // The pool grows outward from blocks that are already lava (or from the platform's edge).
                    if (d2 > PLATFORM_RADIUS * 4 && !touchesLava(top)) continue;
                    // Melting stays in place until 10 s after you let go (refreshed below).
                    if (melt(level, top, SHIFT_MAX_HOLD + SHIFT_CLEANUP, player)) melted.add(top.immutable());
                }
            }
            if (ticks % 4 == 0) {
                Util.particles(level, ParticleTypes.LAVA, origin, 2, radius * 0.5, 0.0);
                if (ticks % 20 == 0) Util.sound(level, origin, SoundEvents.LAVA_AMBIENT, 0.8f, 1.0f);
            }
            return true;
        }

        private boolean touchesLava(BlockPos p) {
            for (Direction d : Direction.Plane.HORIZONTAL) if (melted.contains(p.relative(d))) return true;
            return false;
        }

        @Override
        public void onRemove() {
            // Cool everything 10 s after letting go.
            for (BlockPos p : melted) {
                if (isLava(level, p)) TempBlocks.place(level, p, Blocks.LAVA.defaultBlockState(), SHIFT_CLEANUP, null);
                BlockPos above = p.above();
                if (TempBlocks.isTemp(level, above) && level.getBlockState(above).isAir()) {
                    TempBlocks.place(level, above, Blocks.AIR.defaultBlockState(), SHIFT_CLEANUP, null);
                }
            }
            bp.addCooldown(NAME, SHIFT_COOLDOWN);
        }
    }

    /** A click: earth melting into lava, or lava cooling into stone, spreading out from a point. */
    static class Click extends ActiveAbility {
        private final BlockPos origin;
        private final boolean makeLava;
        private double radius;

        Click(ServerPlayer player, BendingPlayer bp, BlockPos origin, boolean makeLava) {
            super(player, bp);
            this.origin = origin;
            this.makeLava = makeLava;
        }

        @Override
        public String name() { return NAME; }

        @Override
        public boolean tick() {
            if (makeLava && elapsed() < CLICK_LAVA_DELAY) {
                if (ticks % 3 == 0) Util.particles(level, ParticleTypes.LAVA, Vec3.atCenterOf(origin).add(0, 0.6, 0), 2, CLICK_RADIUS * 0.3, 0.0);
                return true;
            }
            double max = CLICK_RADIUS;
            radius = Math.min(max, radius + (makeLava ? CLICK_LAVA_SPEED : CLICK_LAND_SPEED) * 4);
            int r = (int) Math.ceil(radius);
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (x * x + z * z > radius * radius) continue;
                    if (makeLava) {
                        BlockPos top = topBlock(level, origin.getX() + x, origin.getY(), origin.getZ() + z);
                        if (top != null && !isLava(level, top.above()) && Util.isEarth(level.getBlockState(top))) {
                            long left = Math.max(500, CLICK_LAVA_CLEANUP - elapsed());
                            melt(level, top, left, player);
                        }
                    } else {
                        // Cool every lava block in this column near the spot you clicked.
                        for (int dy = -2; dy <= 1; dy++) {
                            BlockPos p = origin.offset(x, dy, z);
                            if (isLava(level, p)) TempBlocks.place(level, p, Blocks.STONE.defaultBlockState(), CLICK_LAND_CLEANUP, player);
                        }
                    }
                }
            }
            if (ticks % 4 == 0) {
                Util.particles(level, makeLava ? ParticleTypes.LAVA : ParticleTypes.SMOKE, Vec3.atCenterOf(origin).add(0, 1, 0), 4, radius * 0.4, 0.01);
                if (!makeLava) Util.sound(level, Vec3.atCenterOf(origin), SoundEvents.LAVA_EXTINGUISH, 0.5f, 1.0f);
            }
            return radius < max;
        }
    }
}
