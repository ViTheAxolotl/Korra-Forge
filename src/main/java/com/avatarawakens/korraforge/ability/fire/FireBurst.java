package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Charge up fire, then release it in every direction (stop sneaking) or in a cone (left click).
 * Ported from ProjectKorra's FireBurst: 3.5 s charge, damage 2, range 14, ignites targets.
 */
public class FireBurst extends ActiveAbility {
    public static final String NAME = "FireBurst";
    static final long CHARGE_TIME = 3500;
    static final float DAMAGE = 3;
    static final long COOLDOWN = 6000;
    static final double RANGE = 14;
    // PK uses 10° spacing (about 600 fireballs); 20° (about 150) keeps the server light.
    static final int ANGLE_STEP = 20;
    static final double PARTICLE_CHANCE = 0.25;
    static final double CONE_ANGLE = Math.toRadians(30);
    static final int BURN_SECONDS = 2;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, "Area burst: gather fire and release it in every direction (or a cone), setting everything around you alight.",
                    "Hold sneak until flames swirl around you. Release sneak to burst in every direction, or left click to burst in a cone in front of you.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (player.isInWater() || bp.isOnCooldown(NAME) || AbilityManager.has(player, FireBurst.class)) return;
            AbilityManager.start(new FireBurst(player, bp));
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            FireBurst burst = AbilityManager.get(player, FireBurst.class);
            if (burst != null && burst.charged) {
                burst.release(true);
                AbilityManager.remove(burst);
            }
        }
    }

    private boolean charged;

    public FireBurst(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!stillBound(NAME) || player.isInWater()) return false;
        if (!player.isShiftKeyDown()) {
            if (charged) release(false);
            return false;
        }
        if (!charged && elapsed() >= Scaling.of("ChargeTime", CHARGE_TIME)) {
            charged = true;
            Util.sound(level, player.position(), SoundEvents.FIRECHARGE_USE, 0.6f, 0.7f);
        }
        Vec3 c = player.position().add(0, 1, 0);
        double a = Math.toRadians(ticks * 20 % 360);
        int n = charged ? 3 : 1;
        Util.particles(level, ParticleTypes.FLAME, c.add(Math.cos(a) * 1.2, 0, Math.sin(a) * 1.2), n, 0.05, 0.0);
        Util.particles(level, ParticleTypes.FLAME, c.add(-Math.cos(a) * 1.2, 0, -Math.sin(a) * 1.2), n, 0.05, 0.0);
        return true;
    }

    private void release(boolean cone) {
        Vec3 origin = player.position().add(0, 1, 0);
        Vec3 look = player.getLookAngle();
        for (int theta = ANGLE_STEP; theta < 180; theta += ANGLE_STEP) {
            for (int phi = 0; phi < 360; phi += ANGLE_STEP) {
                double t = Math.toRadians(theta), p = Math.toRadians(phi);
                Vec3 dir = new Vec3(Math.sin(t) * Math.cos(p), Math.cos(t), Math.sin(t) * Math.sin(p));
                if (cone && Util.angleBetween(dir, look) > CONE_ANGLE) continue;
                AbilityManager.start(new FireBlast(player, bp, origin, dir, Scaling.of("Range", RANGE), DAMAGE, PARTICLE_CHANCE, BURN_SECONDS));
            }
        }
        Util.sound(level, origin, SoundEvents.GENERIC_EXPLODE, 0.6f, 1.2f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
