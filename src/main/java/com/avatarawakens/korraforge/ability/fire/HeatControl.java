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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Control heat. Ported from ProjectKorra's HeatControl:
 * left click puts out fires around you (radius 6) and melts ice and snow where you aim (range 15, radius 5);
 * hold sneak to cook the food in your hand (one item per second), or, holding no food, to cool lava where
 * you aim into stone (range 7, radius growing to 10, reverts after 2 minutes).
 */
public class HeatControl extends ActiveAbility {
    public static final String NAME = "HeatControl";
    static final int EXTINGUISH_RADIUS = 6;
    static final double MELT_RANGE = 15;
    static final int MELT_RADIUS = 5;
    static final long COOK_INTERVAL = 1000;
    static final double SOLIDIFY_RANGE = 7;
    static final int SOLIDIFY_MAX_RADIUS = 10;
    static final long SOLIDIFY_REVERT = 120_000;
    static final long MELT_REVERT = 60_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, "Utility: put out fires, melt ice, cook food and cool lava.",
                    "Left click to put out nearby fires and melt ice or snow where you look. Hold sneak while holding food to cook it, or while looking at lava to cool it into stone.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            ServerLevel level = player.serverLevel();
            BlockPos me = player.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(me.offset(-EXTINGUISH_RADIUS, -EXTINGUISH_RADIUS, -EXTINGUISH_RADIUS),
                    me.offset(EXTINGUISH_RADIUS, EXTINGUISH_RADIUS, EXTINGUISH_RADIUS))) {
                if (pos.distSqr(me) > EXTINGUISH_RADIUS * EXTINGUISH_RADIUS) continue;
                if (level.getBlockState(pos).getBlock() instanceof BaseFireBlock) {
                    BlockPos p = pos.immutable();
                    if (!TempBlocks.revert(level, p) && level.mayInteract(player, p)) level.removeBlock(p, false);
                    Util.particles(level, ParticleTypes.SMOKE, Vec3.atCenterOf(p), 3, 0.2, 0.0);
                }
            }
            player.clearFire();

            BlockHitResult hit = Util.clip(player, MELT_RANGE, ClipContext.Fluid.NONE);
            if (hit.getType() == HitResult.Type.MISS) return;
            BlockPos center = hit.getBlockPos();
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-MELT_RADIUS, -MELT_RADIUS, -MELT_RADIUS),
                    center.offset(MELT_RADIUS, MELT_RADIUS, MELT_RADIUS))) {
                if (pos.distSqr(center) > MELT_RADIUS * MELT_RADIUS) continue;
                BlockPos p = pos.immutable();
                BlockState s = level.getBlockState(p);
                if (s.is(Blocks.ICE) || s.is(Blocks.FROSTED_ICE)) {
                    if (!TempBlocks.revert(level, p)) TempBlocks.place(level, p, Blocks.WATER.defaultBlockState(), MELT_REVERT, player);
                } else if (s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) {
                    TempBlocks.place(level, p, Blocks.AIR.defaultBlockState(), MELT_REVERT, player);
                }
            }
            Util.sound(level, Vec3.atCenterOf(center), SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.4f);
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (!AbilityManager.has(player, HeatControl.class)) AbilityManager.start(new HeatControl(player, bp));
        }
    }

    private long lastCook = System.currentTimeMillis();
    private int solidifyRadius = 1;

    public HeatControl(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME)) return false;
        ItemStack held = player.getMainHandItem();
        if (held.isEdible()) {
            cook(held);
        } else {
            solidify();
        }
        return true;
    }

    private void cook(ItemStack held) {
        Util.particles(level, ParticleTypes.FLAME, player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0, -0.4, 0), 1, 0.1, 0.0);
        if (System.currentTimeMillis() - lastCook < COOK_INTERVAL) return;
        lastCook = System.currentTimeMillis();
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SimpleContainer(held.copyWithCount(1)), level);
        if (recipe.isEmpty()) return;
        ItemStack result = recipe.get().getResultItem(level.registryAccess()).copy();
        if (result.isEmpty()) return;
        held.shrink(1);
        if (held.isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, result);
        else if (!player.getInventory().add(result)) player.drop(result, false);
        Util.sound(level, player.position(), SoundEvents.FURNACE_FIRE_CRACKLE, 0.6f, 1.0f);
    }

    private void solidify() {
        BlockHitResult hit = Util.clip(player, SOLIDIFY_RANGE, ClipContext.Fluid.ANY);
        if (hit.getType() == HitResult.Type.MISS) return;
        BlockPos center = hit.getBlockPos();
        if (ticks % 4 == 0 && solidifyRadius < SOLIDIFY_MAX_RADIUS) solidifyRadius++;
        int r = solidifyRadius;
        boolean any = false;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -1, -r), center.offset(r, 1, r))) {
            if (pos.distSqr(center) > r * r) continue;
            var fluid = level.getFluidState(pos);
            if (!fluid.is(FluidTags.LAVA)) continue;
            BlockPos p = pos.immutable();
            BlockState stone = fluid.isSource() ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
            if (TempBlocks.place(level, p, stone, SOLIDIFY_REVERT, player)) any = true;
        }
        if (any) {
            Util.particles(level, ParticleTypes.LARGE_SMOKE, Vec3.atCenterOf(center).add(0, 1, 0), 4, r * 0.4, 0.01);
            if (ticks % 10 == 0) Util.sound(level, Vec3.atCenterOf(center), SoundEvents.LAVA_EXTINGUISH, 0.5f, 1.0f);
        }
    }
}
