package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * EmberTrap (Avatar Awakens original): left click a block within 6 blocks to plant a glowing ember on it. After 1 s
 * it's armed; when an enemy walks within about a block, it bursts for 2 hearts in a 2.5 block radius and sets
 * everyone caught alight. Up to 3 embers at once (a 4th replaces the oldest), each lasting 60 s. Cooldown 4 s.
 */
public class EmberTrap extends ActiveAbility {
    public static final String NAME = "EmberTrap";
    static final double RANGE = 6;
    static final float DAMAGE = 4;
    static final double RADIUS = 2.5;
    static final double TRIGGER_RADIUS = 1.2;
    static final long ARM_TIME = 1000;
    static final long DURATION = 60_000;
    static final long COOLDOWN = 4000;
    static final int MAX_TRAPS = 3;
    static final int BURN_SECONDS = 3;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, "Area control: plant hidden embers on the ground that explode in fire when an enemy steps near them.",
                    "Left click a block to plant an ember on it. It arms after a second. Up to 3 at once; they last a minute.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || player.isInWater()) return;
            BlockHitResult hit = com.avatarawakens.korraforge.core.Util.clip(player, Scaling.of("Range", RANGE), ClipContext.Fluid.ANY);
            if (hit.getType() == HitResult.Type.MISS) return;
            BlockPos pos = hit.getBlockPos();
            if (!player.serverLevel().getFluidState(pos).isEmpty()) return;
            Direction face = hit.getDirection();
            Vec3 spot = Vec3.atCenterOf(pos).add(face.getStepX() * 0.55, face.getStepY() * 0.55, face.getStepZ() * 0.55);
            List<EmberTrap> traps = AbilityManager.getAll(player, EmberTrap.class);
            if (traps.size() >= MAX_TRAPS) AbilityManager.remove(traps.get(0));
            AbilityManager.start(new EmberTrap(player, bp, spot));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), spot, SoundEvents.FIRECHARGE_USE, 0.5f, 1.5f);
        }
    }

    private final Vec3 spot;

    public EmberTrap(ServerPlayer player, BendingPlayer bp, Vec3 spot) {
        super(player, bp);
        this.spot = spot;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > DURATION || !player.isAlive() || player.level() != level) return false;
        if (!level.getFluidState(BlockPos.containing(spot)).isEmpty()) return false;
        boolean armed = elapsed() >= ARM_TIME;
        if (ticks % (armed ? 10 : 3) == 0) Util.particles(level, armed ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME, spot, 1, 0.05, 0.0);
        if (!armed) return true;
        if (!Util.livingAround(level, spot, TRIGGER_RADIUS, player).isEmpty()) {
            explode();
            return false;
        }
        return true;
    }

    private void explode() {
        double r = Scaling.of("Radius", RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(spot, spot).inflate(r),
                e -> e != player && e.isAlive() && !e.isSpectator() && e.getBoundingBox().getCenter().distanceTo(spot) <= r + 0.5)) {
            Util.damage(e, player, DAMAGE);
            com.avatarawakens.korraforge.core.Util.ignite(e, BURN_SECONDS);
            Vec3 push = e.position().subtract(spot);
            push = new Vec3(push.x, 0, push.z);
            if (push.lengthSqr() > 1.0e-4) Util.setVelocity(e, push.normalize().scale(0.4).add(0, 0.35, 0));
        }
        Util.particles(level, ParticleTypes.FLAME, spot, 40, r * 0.4, 0.08);
        Util.particles(level, ParticleTypes.LAVA, spot, 6, 0.4, 0.0);
        Util.sound(level, spot, SoundEvents.GENERIC_EXPLODE, 0.8f, 1.4f);
    }
}
