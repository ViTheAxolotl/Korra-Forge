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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Mud Sling (Water + Earth, dual): left click to throw a glob of mud. Whatever it hits is hurt and slowed, and the
 * ground where it lands turns to sticky mud for a few seconds that slows everyone standing in it. Cooldown 5 s.
 */
public class MudSling extends ActiveAbility {
    public static final String NAME = "MudSling";
    static final double DAMAGE = 3;
    static final double RANGE = 26;
    static final double SPEED = 1.4;
    static final double RADIUS = 2;
    static final long DURATION = 5000;
    static final long COOLDOWN = 5000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, Element.EARTH, "Mud (Water + Earth): throw a glob of mud that hurts and slows, and leaves a sticky patch.",
                    "Left click. The patch it leaves slows everyone standing in it for 5 seconds.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            AbilityManager.start(new MudSling(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.MUD_PLACE, 1.0f, 0.8f);
        }
    }

    private Vec3 loc;
    private final Vec3 dir;
    private double travelled;
    private final double range;

    public MudSling(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.dir = player.getLookAngle().normalize();
        this.loc = player.getEyePosition().add(dir.scale(0.8));
        this.range = Scaling.of("Range", RANGE);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        double speed = Scaling.of("Speed", SPEED);
        for (int i = 0; i < 2; i++) {
            loc = loc.add(dir.scale(speed / 2));
            travelled += speed / 2;
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MUD.defaultBlockState()), loc, 6, 0.12, 0.01);
            BlockPos at = BlockPos.containing(loc);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(loc, loc).inflate(0.6),
                    t -> t != player && t.isAlive() && !t.isSpectator())) {
                Util.damage(e, player, (float) Scaling.of("Damage", DAMAGE));
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) (Scaling.of("Duration", 80L)), 1, false, true));
                splat(e.blockPosition());
                return false;
            }
            if (Util.isSolid(level, at)) {
                splat(at.above());
                return false;
            }
            if (travelled > range) return false;
        }
        return true;
    }

    /** Turn the ground round a point into mud for a while, and keep it slowing whoever stands in it. */
    private void splat(BlockPos near) {
        double radius = Scaling.of("Radius", RADIUS);
        int r = (int) Math.ceil(radius);
        long duration = Scaling.of("Duration", DURATION);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > (radius + 0.4) * (radius + 0.4)) continue;
                BlockPos s = Dual.surface(level, near.getX() + dx, near.getY(), near.getZ() + dz);
                if (s == null || !Dual.turnable(level.getBlockState(s))) continue;
                TempBlocks.place(level, s, Blocks.MUD.defaultBlockState(), duration, player, 2);
            }
        }
        Util.sound(level, Vec3.atCenterOf(near), SoundEvents.MUD_BREAK, 1.2f, 0.7f);
        AbilityManager.start(new Patch(player, bp, Vec3.atCenterOf(near), radius, duration));
    }

    /** The sticky patch: anyone else on it is slowed. */
    static class Patch extends ActiveAbility {
        private final Vec3 centre;
        private final double radius;
        private final long duration;

        Patch(ServerPlayer player, BendingPlayer bp, Vec3 centre, double radius, long duration) {
            super(player, bp);
            this.centre = centre;
            this.radius = radius;
            this.duration = duration;
        }

        @Override
        public String name() { return NAME; }

        @Override
        public boolean tick() {
            if (elapsed() > duration) return false;
            if (ticks % 4 == 0) Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MUD.defaultBlockState()), centre.add(0, 0.2, 0), 3, radius * 0.5, 0.0);
            for (LivingEntity e : Dual.around(level, player, centre, radius)) {
                if (e.onGround()) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 2, false, false));
            }
            return true;
        }
    }
}
