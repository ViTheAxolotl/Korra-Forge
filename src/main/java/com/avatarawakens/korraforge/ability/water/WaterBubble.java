package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.FakeBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Push water away to make an air pocket around you. Ported from ProjectKorra's WaterBubble:
 * radius 4, grows at speed 0.5; held with sneak, or 2 s with a left click.
 * The water around you is hidden from view (never actually removed, so it can't flow or flicker),
 * and you can breathe inside the bubble: your air refills while you're in it.
 */
public class WaterBubble extends ActiveAbility {
    public static final String NAME = "WaterBubble";
    static final double RADIUS = 4;
    static final double GROW_SPEED = 0.5;
    static final long CLICK_DURATION = 2000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, "Push the water away from you to make a pocket of air underwater.",
                    "Hold sneak to keep a bubble of air around you, or left click for a short bubble.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            AbilityManager.removeIf(player, WaterBubble.class);
            AbilityManager.start(new WaterBubble(player, bp, false));
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (AbilityManager.has(player, WaterBubble.class)) return;
            AbilityManager.start(new WaterBubble(player, bp, true));
        }
    }

    private final boolean timed;
    private double radius;

    public WaterBubble(ServerPlayer player, BendingPlayer bp, boolean timed) {
        super(player, bp);
        this.timed = timed;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (timed) {
            if (elapsed() > CLICK_DURATION) return false;
        } else if (!player.isShiftKeyDown() || !stillBound(NAME)) {
            return false;
        }
        radius = Math.min(Scaling.of("Radius", RADIUS), radius + GROW_SPEED);
        Vec3 center = player.position().add(0, 1, 0);
        BlockPos c = BlockPos.containing(center);
        int r = (int) Math.ceil(radius);
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
            if (Vec3.atCenterOf(pos).distanceTo(center) > radius) continue;
            if (level.getBlockState(pos).is(Blocks.WATER) && level.getFluidState(pos).is(FluidTags.WATER)) {
                // Kept up while the bubble covers it; shows as water again shortly after you move away.
                FakeBlocks.show(level, pos.immutable(), Blocks.AIR.defaultBlockState(), 400);
            }
        }
        // The water is only hidden, so the server still counts you as underwater. Fill your lungs every tick, as if
        // you were breathing the real air pocket; when the bubble ends you start with a full air bar.
        player.setAirSupply(player.getMaxAirSupply());
        if (ticks % 4 == 0) Util.particles(level, ParticleTypes.BUBBLE, center, 6, radius * 0.6, 0.0);
        return true;
    }
}
