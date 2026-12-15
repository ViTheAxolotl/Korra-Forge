package com.avatarawakens.korraforge.ability.dual;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Earthen Scream (Earth + Air, dual): left click to pour a scream into the ground. It runs along the earth to the
 * creature (or spot) you are looking at, up to 30 blocks away, and bursts up from under it, hurting and launching
 * everything there. Cooldown 12 s.
 */
public class EarthenScream extends ActiveAbility {
    public static final String NAME = "EarthenScream";
    static final double DAMAGE = 8;
    static final double RANGE = 30;
    static final double SPEED = 1.3;
    static final double RADIUS = 2.5;
    static final long COOLDOWN = 12_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, Element.AIR, "Sound (Earth + Air): send a scream through the ground that bursts up under the target, launching and hurting it.",
                    "Left click toward a creature or a spot, up to 30 blocks away. You must stand on earthbendable ground, not in the air or water. You can see the earth shake as it travels.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            // The scream runs through the earth, so you have to be standing on it: not in the air or the water.
            if (!player.onGround() || player.isInWater() || Util.earthUnder(player.serverLevel(), player) == null) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal("Stand on earth to send the scream through it.").withStyle(net.minecraft.ChatFormatting.GRAY), true);
                return;
            }
            Vec3 at = Util.targetPoint(player, Scaling.of("Range", RANGE));
            AbilityManager.start(new EarthenScream(player, bp, at));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.WARDEN_SONIC_CHARGE, 1.0f, 1.2f);
        }
    }

    private final Vec3 start;
    private final Vec3 end;
    private double travelled;
    private final double length;

    public EarthenScream(ServerPlayer player, BendingPlayer bp, Vec3 target) {
        super(player, bp);
        this.start = player.position();
        this.end = target;
        this.length = Math.max(1.0, start.distanceTo(end));
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        double speed = Scaling.of("Speed", SPEED);
        Vec3 dir = end.subtract(start).normalize();
        for (int i = 0; i < 2; i++) {
            travelled += speed / 2;
            Vec3 p = start.add(dir.scale(Math.min(travelled, length)));
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(net.minecraft.core.BlockPos.containing(p.x, p.y - 0.5, p.z)).isAir() ? Blocks.DIRT.defaultBlockState() : level.getBlockState(net.minecraft.core.BlockPos.containing(p.x, p.y - 0.5, p.z))), p.add(0, 0.2, 0), 8, 0.35, 0.05);
            if (travelled >= length) {
                burst(end);
                return false;
            }
        }
        if (ticks % 3 == 0) Util.sound(level, start.add(dir.scale(Math.min(travelled, length))), SoundEvents.WARDEN_STEP, 0.8f, 0.6f);
        return true;
    }

    private void burst(Vec3 at) {
        double radius = Scaling.of("Radius", RADIUS);
        Util.particles(level, ParticleTypes.SONIC_BOOM, at.add(0, 1, 0), 1, 0.0, 0.0);
        Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), at, 40, radius * 0.4, 0.2);
        Util.sound(level, at, SoundEvents.WARDEN_SONIC_BOOM, 1.4f, 1.1f);
        for (LivingEntity e : Dual.around(level, player, at, radius)) {
            Util.damage(e, player, (float) Scaling.of("Damage", DAMAGE));
            Vec3 v = e.getDeltaMovement();
            Util.setVelocity(e, new Vec3(v.x * 0.3, 1.2, v.z * 0.3));
        }
    }
}
