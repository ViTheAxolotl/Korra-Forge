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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Pull earth down into the ground. Ported from ProjectKorra's Collapse: select range 20, column height 6,
 * radius 7 for the sneak version, speed 8 blocks/s, cooldown 0.5 s.
 * Raised earth (from RaiseEarth) collapses back to normal; natural earth sinks and refills after 30 s.
 */
public class Collapse extends ActiveAbility {
    public static final String NAME = "Collapse";
    static final double SELECT_RANGE = 20;
    static final int HEIGHT = 6;
    static final int RADIUS = 7;
    static final int TICKS_PER_BLOCK = 3;   // about 8 blocks per second
    static final long COOLDOWN = 500;
    static final long REVERT_TIME = 30_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Utility: pull earth down into the ground, opening pits or bringing down pillars.",
                    "Left click on earth to collapse that column. Tap sneak while looking at earth to collapse everything around that spot.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            BlockPos target = targetEarth(player);
            if (target == null) return;
            AbilityManager.start(new Collapse(player, bp, List.of(topOfColumn(player, target))));
            bp.addCooldown(NAME, COOLDOWN);
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            BlockPos center = targetEarth(player);
            if (center == null) return;
            List<BlockPos> tops = new ArrayList<>();
            var level = player.serverLevel();
            for (int dx = -Scaling.of("Radius", RADIUS); dx <= Scaling.of("Radius", RADIUS); dx++) {
                for (int dz = -Scaling.of("Radius", RADIUS); dz <= Scaling.of("Radius", RADIUS); dz++) {
                    if (dx * dx + dz * dz > Scaling.of("Radius", RADIUS) * Scaling.of("Radius", RADIUS)) continue;
                    // Only columns that stick up above the targeted ground.
                    for (int dy = Scaling.of("Height", HEIGHT); dy >= 1; dy--) {
                        BlockPos p = center.offset(dx, dy, dz);
                        if (Util.isEarth(level.getBlockState(p)) && level.getBlockState(p.above()).canBeReplaced()) {
                            tops.add(p);
                            break;
                        }
                    }
                }
            }
            if (tops.isEmpty()) tops.add(topOfColumn(player, center));
            AbilityManager.start(new Collapse(player, bp, tops));
            bp.addCooldown(NAME, COOLDOWN);
        }

        static BlockPos targetEarth(ServerPlayer player) {
            BlockHitResult hit = Util.clip(player, SELECT_RANGE, ClipContext.Fluid.NONE);
            if (hit.getType() == HitResult.Type.MISS) return null;
            BlockPos pos = hit.getBlockPos();
            return Util.isEarth(player.serverLevel().getBlockState(pos)) ? pos : null;
        }

        static BlockPos topOfColumn(ServerPlayer player, BlockPos pos) {
            var level = player.serverLevel();
            BlockPos top = pos;
            while (Util.isEarth(level.getBlockState(top.above())) && top.getY() - pos.getY() < Scaling.of("Height", HEIGHT)) top = top.above();
            return top;
        }
    }

    private final List<BlockPos> columns;
    private final int[] removed;

    public Collapse(ServerPlayer player, BendingPlayer bp, List<BlockPos> tops) {
        super(player, bp);
        this.columns = new ArrayList<>(tops);
        this.removed = new int[tops.size()];
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (ticks % TICKS_PER_BLOCK != 0) return true;
        boolean any = false;
        for (int i = 0; i < columns.size(); i++) {
            if (removed[i] >= Scaling.of("Height", HEIGHT)) continue;
            BlockPos p = columns.get(i).below(removed[i]);
            BlockState s = level.getBlockState(p);
            if (!Util.isEarth(s)) {
                removed[i] = Scaling.of("Height", HEIGHT);
                continue;
            }
            boolean ok = TempBlocks.revert(level, p)
                    || TempBlocks.place(level, p, Blocks.AIR.defaultBlockState(), REVERT_TIME, player);
            if (!ok) {
                removed[i] = Scaling.of("Height", HEIGHT);
                continue;
            }
            removed[i]++;
            any = true;
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, s), Vec3.atCenterOf(p), 6, 0.4, 0.05);
        }
        if (any && ticks % 6 == 0) Util.sound(level, Vec3.atCenterOf(columns.get(0)), SoundEvents.GRAVEL_BREAK, 0.7f, 0.6f);
        return any;
    }
}
