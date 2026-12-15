package com.avatarawakens.korraforge.ability.dual;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Mire (Water + Earth, dual): left click to turn the ground all round you (radius 5) into deep mud for 8 seconds.
 * Everyone else standing in it sinks: they barely move and can't jump. You aren't affected. Cooldown 18 s.
 */
public class Mire extends ActiveAbility {
    public static final String NAME = "Mire";
    static final double RADIUS = 5;
    static final long DURATION = 8000;
    static final long COOLDOWN = 18_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, Element.EARTH, "Mud (Water + Earth): turn the ground around you into deep mud that traps everyone else in it.",
                    "Left click on the ground. Foes in the mud barely move and can't jump. It lasts 8 seconds and doesn't slow you.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            if (!player.onGround()) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal("Stand on the ground to raise a mire.").withStyle(net.minecraft.ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new Mire(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    private final Vec3 centre;
    private final double radius;
    private final long duration;

    public Mire(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.centre = player.position();
        this.radius = Scaling.of("Radius", RADIUS);
        this.duration = Scaling.of("Duration", DURATION);
        int r = (int) Math.ceil(radius);
        BlockPos here = player.blockPosition();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > (radius + 0.3) * (radius + 0.3)) continue;
                BlockPos s = Dual.surface(level, here.getX() + dx, here.getY(), here.getZ() + dz);
                if (s == null || !Dual.turnable(level.getBlockState(s))) continue;
                TempBlocks.place(level, s, Blocks.MUD.defaultBlockState(), duration, player, 2);
            }
        }
        Util.sound(level, centre, SoundEvents.MUD_BREAK, 1.4f, 0.6f);
    }

    /** 2.18.4: when the mud turns back, lift anyone standing in it onto the (taller) dirt, so nobody is left stuck in it. */
    @Override
    public void onRemove() {
        for (LivingEntity e : Dual.around(level, player, centre, radius)) {
            BlockPos below = BlockPos.containing(e.getX(), e.getY() - 0.01, e.getZ());
            if (level.getBlockState(below).is(Blocks.MUD) || level.getBlockState(e.blockPosition()).is(Blocks.MUD)) {
                double top = Math.floor(e.getY()) + 1.0;
                if (e.getY() < top && e.getY() > top - 0.2) {
                    e.teleportTo(e.getX(), top + 0.01, e.getZ());
                    e.fallDistance = 0;
                }
            }
        }
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > duration) return false;
        if (ticks % 3 == 0) Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MUD.defaultBlockState()), centre.add(0, 0.2, 0), 5, radius * 0.6, 0.0);
        for (LivingEntity e : Dual.around(level, player, centre, radius)) {
            if (!e.onGround()) continue;
            Vec3 v = e.getDeltaMovement();
            Util.setVelocity(e, new Vec3(v.x * 0.2, Math.min(v.y, 0), v.z * 0.2));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 4, false, false));
            e.addEffect(new MobEffectInstance(MobEffects.JUMP, 10, 128, false, false));
        }
        if (ticks % 12 == 0) Util.sound(level, centre, SoundEvents.MUD_STEP, 0.8f, 0.7f);
        return true;
    }
}
