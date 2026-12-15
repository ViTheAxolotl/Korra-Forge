package com.avatarawakens.korraforge.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * A temporary block a utility move put in the world (a light, a glowstone): it reverts on its own after its time
 * (TempBlocks), mining it just removes it with no drops, and each player can only have so many of each kind at
 * once (the oldest goes out when you place one more).
 */
public class PlacedBlock extends ActiveAbility {
    public static final long FIVE_MINUTES = 300_000;

    private final String key;
    private final BlockPos pos;
    private final BlockState state;
    private final long duration;
    private final ParticleOptions particle;
    private final double revealRadius;
    private boolean evicted;
    /** An optional second block that belongs with this one (Geode's light) and goes away with it. */
    private BlockPos companion;
    private BlockState companionState;
    private boolean mainGone;

    private PlacedBlock(ServerPlayer player, BendingPlayer bp, String key, BlockPos pos, BlockState state, long duration,
                        ParticleOptions particle, double revealRadius) {
        super(player, bp);
        this.key = key;
        this.pos = pos.immutable();
        this.state = state;
        this.duration = duration;
        this.particle = particle;
        this.revealRadius = revealRadius;
    }

    /**
     * Place it. cap = how many of this move's blocks a player may have at once. particle (may be null) sparkles on it
     * now and then; revealRadius &gt; 0 makes creatures that close to it glow (Flare). Returns false if it can't go there.
     */
    public static boolean place(ServerPlayer player, BendingPlayer bp, String key, BlockPos pos, BlockState state, long durationMs,
                                int cap, ParticleOptions particle, double revealRadius) {
        return place(player, bp, key, pos, state, durationMs, cap, particle, revealRadius, null);
    }

    /** As above, plus a light in the open space at lightPos (if it fits) that lasts and goes away with the block. */
    public static boolean place(ServerPlayer player, BendingPlayer bp, String key, BlockPos pos, BlockState state, long durationMs,
                                int cap, ParticleOptions particle, double revealRadius, BlockPos lightPos) {
        ServerLevel level = player.serverLevel();
        if (TempBlocks.isTemp(level, pos)) return false;
        if (!TempBlocks.place(level, pos, state, durationMs, player)) return false;
        List<PlacedBlock> mine = new ArrayList<>();
        for (PlacedBlock b : AbilityManager.getAll(player, PlacedBlock.class)) if (b.key.equals(key)) mine.add(b);
        while (mine.size() >= cap) {
            PlacedBlock oldest = mine.remove(0);
            oldest.evicted = true;
            AbilityManager.remove(oldest);
        }
        PlacedBlock placed = new PlacedBlock(player, bp, key, pos, state, durationMs, particle, revealRadius);
        if (lightPos != null && !TempBlocks.isTemp(level, lightPos)) {
            BlockState light = lightFor(level, lightPos);
            if (light != null && TempBlocks.place(level, lightPos, light, durationMs, player)) {
                placed.companion = lightPos.immutable();
                placed.companionState = light;
            }
        }
        AbilityManager.start(placed);
        return true;
    }

    /** An invisible light block for this spot: dry in air, waterlogged in still water, or null if it can't go there. */
    public static BlockState lightFor(ServerLevel level, BlockPos pos) {
        BlockState here = level.getBlockState(pos);
        BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15);
        if (here.isAir()) return light.setValue(BlockStateProperties.WATERLOGGED, false);
        if (here.is(Blocks.WATER) && level.getFluidState(pos).isSource()) return light.setValue(BlockStateProperties.WATERLOGGED, true);
        return null;
    }

    /** Where a hand-placed light goes: the open space in front of the block you're looking at, or 8 blocks out in the open. */
    public static BlockPos aimSpot(ServerPlayer player, double range) {
        net.minecraft.world.phys.BlockHitResult hit = Util.clip(player, range, net.minecraft.world.level.ClipContext.Fluid.NONE);
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) return hit.getBlockPos().relative(hit.getDirection());
        return BlockPos.containing(player.getEyePosition().add(player.getLookAngle().scale(Math.min(range, 8))));
    }

    @Override
    public String name() { return key; }

    @Override
    public boolean tick() {
        if (elapsed() > duration) return false;
        if (!TempBlocks.isTemp(level, pos) || level.getBlockState(pos) != state) { // mined or replaced
            mainGone = true;
            return false;
        }
        Vec3 c = Vec3.atCenterOf(pos);
        if (particle != null && ticks % 10 == 0) Util.particles(level, particle, c, 1, 0.15, 0.0);
        if (revealRadius > 0 && ticks % 40 == 0) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(revealRadius),
                    e -> e != player && e.isAlive() && !e.isSpectator())) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0, true, false));
            }
        }
        return true;
    }

    @Override
    public void onRemove() {
        // Pushed out by a newer one: put this one out now. Otherwise (time up, or the owner logged off) TempBlocks
        // reverts it when its time runs out.
        if (evicted && TempBlocks.isTemp(level, pos) && level.getBlockState(pos) == state) TempBlocks.revert(level, pos);
        if (companion != null && (evicted || mainGone) && TempBlocks.isTemp(level, companion) && level.getBlockState(companion) == companionState) {
            TempBlocks.revert(level, companion);
        }
    }
}
