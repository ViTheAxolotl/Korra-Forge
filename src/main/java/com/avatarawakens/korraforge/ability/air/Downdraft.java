package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Downdraft (Avatar Awakens original): while in the air, tap sneak to slam down on a column of wind. Everything
 * within 4 blocks of where you land takes 1.5 hearts and is thrown outward. Cooldown 6 s.
 */
public class Downdraft extends ActiveAbility {
    public static final String NAME = "Downdraft";
    static final double RADIUS = 4;
    static final float DAMAGE = 3;
    static final double KNOCKBACK = 1.2;
    static final long COOLDOWN = 6000;
    static final long MAX_FALL_TIME = 3000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Area burst: slam down from the air on a column of wind, throwing back everything where you land.",
                    "While jumping or falling, tap sneak to slam down.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || player.onGround() || player.isInWater() || AbilityManager.has(player, Downdraft.class)) return;
            AbilityManager.start(new Downdraft(player, bp));
            Util.sound(player.serverLevel(), player.position(), SoundEvents.PHANTOM_SWOOP, 0.8f, 1.2f);
        }
    }

    public Downdraft(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > MAX_FALL_TIME) return false;
        if (player.onGround() || player.isInWater()) {
            slam();
            return false;
        }
        Util.setVelocity(player, new Vec3(player.getDeltaMovement().x * 0.5, -1.6, player.getDeltaMovement().z * 0.5));
        player.resetFallDistance();
        Util.particles(level, ParticleTypes.CLOUD, player.position().add(0, 1.5, 0), 4, 0.3, 0.02);
        return true;
    }

    private void slam() {
        player.resetFallDistance();
        Vec3 c = player.position();
        double radius = Scaling.of("Radius", RADIUS);
        for (LivingEntity e : Util.livingAround(level, c, radius, player)) {
            if (e.distanceTo(player) > radius) continue;
            Util.damage(e, player, DAMAGE);
            Vec3 d = e.position().subtract(c);
            d = new Vec3(d.x, 0, d.z);
            Vec3 push = d.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 0) : d.normalize().scale(Scaling.of("Knockback", KNOCKBACK));
            Util.setVelocity(e, push.add(0, 0.45, 0));
        }
        for (int a = 0; a < 360; a += 20) {
            double r = Math.toRadians(a);
            Util.particles(level, ParticleTypes.CLOUD, c.add(Math.cos(r) * radius * 0.6, 0.2, Math.sin(r) * radius * 0.6), 2, 0.2, 0.05);
        }
        Util.particles(level, ParticleTypes.EXPLOSION, c, 1, 0.0, 0.0);
        Util.sound(level, c, SoundEvents.GENERIC_EXPLODE, 0.6f, 1.6f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
