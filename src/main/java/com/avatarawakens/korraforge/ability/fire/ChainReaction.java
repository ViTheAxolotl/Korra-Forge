package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * ChainReaction (Avatar Awakens, Combustion, unlocks at level 14): left click to throw a combustion charge. Where
 * it lands (or after 1.5 s) it blows up, then sets off four more blasts around it, one after another. Each blast
 * deals 2 hearts within 2 blocks. Blocks are never broken. Cooldown 10 s.
 */
public class ChainReaction extends ActiveAbility {
    public static final String NAME = "ChainReaction";
    static final double SPEED = 24;
    static final double RADIUS = 2;
    static final float DAMAGE = 4;
    static final long COOLDOWN = 10_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.COMBUSTION, "Area attack: throw a charge that sets off a chain of five explosions, covering a wide area.",
                    "Left click to throw. It explodes where it lands, then four more blasts go off around it.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || player.isInWater()) return;
            AbilityManager.start(new ChainReaction(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.FIRECHARGE_USE, 1.0f, 0.7f);
        }
    }

    private Vec3 location;
    private Vec3 velocity;
    private boolean landed;
    private final List<Vec3> blasts = new ArrayList<>();
    private int nextBlast;
    private int landTick;

    public ChainReaction(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.location = player.getEyePosition().add(player.getLookAngle().scale(0.6));
        this.velocity = player.getLookAngle().scale(Scaling.of("Speed", SPEED) / 20.0);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!landed) {
            for (int i = 0; i < 4 && !landed; i++) {
                Vec3 next = location.add(velocity.scale(0.25));
                if (Util.isSolid(level, BlockPos.containing(next)) || !Util.livingAround(level, next, 0.5, player).isEmpty() || ticks > 30) {
                    land();
                } else {
                    location = next;
                }
            }
            velocity = velocity.add(0, -0.04, 0);
            Util.particles(level, ParticleTypes.FIREWORK, location, 2, 0.05, 0.0);
            Util.particles(level, ParticleTypes.SMOKE, location, 1, 0.05, 0.0);
            return true;
        }
        if ((ticks - landTick) % 4 == 0 && nextBlast < blasts.size()) blast(blasts.get(nextBlast++));
        return nextBlast < blasts.size();
    }

    private void land() {
        landed = true;
        landTick = ticks;
        blasts.add(location);
        double step = 2.5;
        Vec3 flat = new Vec3(velocity.x, 0, velocity.z);
        flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : flat.normalize();
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        for (Vec3 d : new Vec3[]{flat, side, flat.scale(-1), side.scale(-1)}) {
            Vec3 p = location.add(d.scale(step)).add(0, 0.5, 0);
            if (Util.isSolid(level, BlockPos.containing(p))) p = p.add(0, 1, 0);
            blasts.add(p);
        }
    }

    private void blast(Vec3 at) {
        double r = Scaling.of("Radius", RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r + 1),
                e -> e != player && e.isAlive() && !e.isSpectator() && e.getBoundingBox().getCenter().distanceTo(at) <= r + 0.6)) {
            e.invulnerableTime = 0;
            Util.damage(e, player, DAMAGE);
            Vec3 push = e.position().subtract(at);
            if (push.lengthSqr() > 1.0e-4) Util.setVelocity(e, push.normalize().scale(0.5).add(0, 0.3, 0));
        }
        Util.particles(level, ParticleTypes.EXPLOSION, at, 1, 0.0, 0.0);
        Util.particles(level, ParticleTypes.FLAME, at, 12, 0.6, 0.08);
        Util.sound(level, at, SoundEvents.GENERIC_EXPLODE, 0.7f, 1.3f);
    }
}
