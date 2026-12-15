package com.avatarawakens.korraforge.ability.water.ice;

import com.avatarawakens.korraforge.core.Scaling;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Breathe out a freezing cone of frost. Ported from ProjectKorra's FrostBreath: hold sneak for up to 4 s,
 * range 8, frost damage 0.5 (slowing), freezes water it touches (3 s), lays snow on the ground (4 s), and
 * encases anything caught in the breath for 1.5 s in ice for 3 s. Cooldown 14 s.
 * It doesn't work in hot, dry biomes (deserts, badlands, savannas, the Nether).
 */
public class FrostBreath extends ActiveAbility {
    public static final String NAME = "FrostBreath";
    static final long DURATION = 4000;
    static final long COOLDOWN = 14_000;
    static final double RANGE = 8;
    static final double EXPANSION = 1.5;
    static final float FROST_DAMAGE = 0.5f;
    static final long SNOW_DURATION = 4000;
    static final long ICE_DURATION = 3000;
    static final long FREEZE_TIME = 1500;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.ICE, "Breathe out a freezing mist that slows enemies, lays snow and can trap them in ice.",
                    "Hold sneak to breathe frost where you're looking. Anyone caught in it long enough is frozen in ice.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, FrostBreath.class)) return;
            float temp = player.serverLevel().getBiome(player.blockPosition()).value().getBaseTemperature();
            if (temp > 1.0f) {
                player.displayClientMessage(Component.literal("It's too hot and dry here to breathe frost.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new FrostBreath(player, bp));
        }
    }

    private final Map<Integer, Long> exposedSince = new HashMap<>();
    private final Set<Integer> frozen = new HashSet<>();

    public FrostBreath(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > Scaling.of("Duration", DURATION) || !player.isShiftKeyDown() || !stillBound(NAME)) return false;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Set<Integer> inBreath = new HashSet<>();
        long now = System.currentTimeMillis();
        for (double d = 1; d <= Scaling.of("Range", RANGE); d += 1) {
            Vec3 p = eye.add(look.scale(d));
            BlockPos pos = BlockPos.containing(p);
            if (Util.isSolid(level, pos) && !level.getBlockState(pos).is(Blocks.SNOW)) {
                coverInSnow(pos.above());
                break;
            }
            double r = 0.3 + EXPANSION * d / Scaling.of("Range", RANGE);
            Util.particles(level, ParticleTypes.SNOWFLAKE, p, 3, r * 0.5, 0.01);
            if (ticks % 2 == 0) Util.particles(level, ParticleTypes.CLOUD, p, 1, r * 0.4, 0.0);
            if (Util.isWaterSource(level, pos) && level.getBlockState(pos).is(Blocks.WATER)) {
                TempBlocks.place(level, pos, Blocks.ICE.defaultBlockState(), ICE_DURATION, player);
            }
            // Snow on the ground under the breath.
            int ground = Util.groundBelow(level, pos, 2);
            if (ground != Integer.MIN_VALUE) coverInSnow(new BlockPos(pos.getX(), ground + 1, pos.getZ()));
            for (LivingEntity e : Util.livingAround(level, p, r, player)) {
                if (!inBreath.add(e.getId())) continue;
                Util.damage(e, player, FROST_DAMAGE);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 1));
                e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 20, e.getTicksFrozen() + 6));
                e.clearFire();
                long since = exposedSince.computeIfAbsent(e.getId(), k -> now);
                if (now - since >= FREEZE_TIME && frozen.add(e.getId())) encase(e);
            }
        }
        exposedSince.keySet().retainAll(inBreath);
        if (ticks % 10 == 0) Util.sound(level, eye, SoundEvents.POWDER_SNOW_STEP, 0.6f, 0.6f);
        return true;
    }

    private void coverInSnow(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.isAir()) return;
        BlockPos below = pos.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return;
        TempBlocks.place(level, pos, Blocks.SNOW.defaultBlockState(), SNOW_DURATION, player);
    }

    /** Build a shell of ice around the entity (never inside it, so it can't suffocate). */
    private void encase(LivingEntity e) {
        BlockPos feet = e.blockPosition();
        int h = (int) Math.ceil(e.getBbHeight());
        for (int y = 0; y < h; y++) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos p = feet.above(y).relative(dir);
                if (level.getBlockState(p).canBeReplaced()) TempBlocks.place(level, p, Blocks.ICE.defaultBlockState(), ICE_DURATION, player);
            }
        }
        BlockPos top = feet.above(h);
        if (level.getBlockState(top).canBeReplaced()) TempBlocks.place(level, top, Blocks.ICE.defaultBlockState(), ICE_DURATION, player);
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) (ICE_DURATION / 50), 4));
        Util.setVelocity(e, Vec3.ZERO);
        Util.sound(level, e.position(), SoundEvents.GLASS_PLACE, 1.0f, 0.7f);
    }

    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
    }
}
