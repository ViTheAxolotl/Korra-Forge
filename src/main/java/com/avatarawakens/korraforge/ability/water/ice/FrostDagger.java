package com.avatarawakens.korraforge.ability.water.ice;

import com.avatarawakens.korraforge.ability.water.WaterUtil;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;

/**
 * FrostDagger (Avatar Awakens original, Ice): tap sneak to freeze a blade of ice around your fist (needs water
 * within 8 blocks, rain, a water bottle, or ice/snow nearby). Your next 3 punches with FrostDagger selected deal
 * 1.5 extra hearts and slow the target. The blade melts after 15 s. Cooldown 10 s after it's used up or melts.
 */
public class FrostDagger extends ActiveAbility {
    public static final String NAME = "FrostDagger";
    static final int CHARGES = 3;
    static final float DAMAGE = 3;
    static final long DURATION = 15_000;
    static final long COOLDOWN = 10_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.ICE, "Close range: freeze a blade of ice around your fist so your next three punches hit harder and slow.",
                    "Tap sneak to form the blade (needs water nearby, rain, a water bottle, or ice or snow). Then punch with FrostDagger selected.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, FrostDagger.class)) return;
            if (!WaterUtil.hasWaterAccess(player, 8) && !iceNearby(player)) {
                player.displayClientMessage(Component.literal("There's no water or ice nearby to form a blade from.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new FrostDagger(player, bp));
            Util.sound(player.serverLevel(), player.position(), SoundEvents.GLASS_PLACE, 0.8f, 1.6f);
        }

        @Override
        public void onHitEntity(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
            FrostDagger f = AbilityManager.get(player, FrostDagger.class);
            if (f != null) f.strike(target);
        }
    }

    static boolean iceNearby(ServerPlayer player) {
        var c = player.blockPosition();
        for (var p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-4, -3, -4), c.offset(4, 3, 4))) {
            var s = player.serverLevel().getBlockState(p);
            if (IceUtil.isIce(s) || IceUtil.isSnow(s)) return true;
        }
        return false;
    }

    private int charges = CHARGES;

    public FrostDagger(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    void strike(LivingEntity target) {
        if (charges <= 0) return;
        charges--;
        target.invulnerableTime = 0;
        Util.damage(target, player, DAMAGE);
        IceUtil.slow(target, 1, 60, 0);
        Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), target.getBoundingBox().getCenter(), 12, 0.3, 0.1);
        Util.sound(level, target.position(), SoundEvents.GLASS_HIT, 1.0f, 1.4f);
    }

    @Override
    public boolean tick() {
        if (charges <= 0 || elapsed() > Scaling.of("Duration", DURATION)) return false;
        if (ticks % 4 == 0) {
            var hand = player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0, -0.5, 0);
            Util.particles(level, ParticleTypes.SNOWFLAKE, hand, 2, 0.1, 0.0);
        }
        return true;
    }

    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
    }
}
