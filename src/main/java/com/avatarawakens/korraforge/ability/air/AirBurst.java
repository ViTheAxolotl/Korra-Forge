package com.avatarawakens.korraforge.ability.air;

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
 * Charge up air, then release it in every direction (stop sneaking) or in a cone (left click).
 * Ported from ProjectKorra's AirBurst: 1750 ms charge, push factor 2.8, 50% particles, 10° spacing.
 */
public class AirBurst extends ActiveAbility {
    public static final String NAME = "AirBurst";
    static final long CHARGE_TIME = 1750;
    static final double PUSH = 2.8;
    static final double PARTICLE_CHANCE = 0.5;
    static final double BURST_RANGE = 12;
    // PK uses 10° (about 600 gusts). 20° (about 150) looks the same in game and is far lighter on a busy server.
    static final int ANGLE_STEP = 20;
    static final double CONE_ANGLE = Math.toRadians(30);
    static final long COOLDOWN = 5000;
    /** Damage of each gust (most creatures are only hurt by the first one that reaches them). */
    static final float DAMAGE = 2;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Area burst: gather air, then throw everything around you back, hurting each enemy a little.",
                    "Hold sneak until air swirls around you. Release sneak to burst in every direction, or left click to burst in a cone in front of you.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, AirBurst.class)) return;
            AbilityManager.start(new AirBurst(player, bp));
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            AirBurst burst = AbilityManager.get(player, AirBurst.class);
            if (burst != null && burst.charged) {
                burst.release(true);
                AbilityManager.remove(burst);
            }
        }
    }

    private boolean charged;

    public AirBurst(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        // Cancel if the player swaps off the ability.
        var bound = bp.getBoundAbility(player);
        if (bound == null || !NAME.equals(bound.name)) return false;

        if (!player.isShiftKeyDown()) {
            if (charged) release(false);
            return false;
        }
        if (!charged && elapsed() >= Scaling.of("ChargeTime", CHARGE_TIME)) {
            charged = true;
            Util.sound(level, player.position(), SoundEvents.ENDER_DRAGON_FLAP, 0.4f, 1.8f);
        }
        if (charged) {
            Vec3 c = player.position().add(0, 1, 0);
            double a = Math.toRadians(ticks * 20 % 360);
            Util.particles(level, ParticleTypes.CLOUD, c.add(Math.cos(a) * 1.2, 0, Math.sin(a) * 1.2), 2, 0.05, 0.0);
            Util.particles(level, ParticleTypes.CLOUD, c.add(-Math.cos(a) * 1.2, 0, -Math.sin(a) * 1.2), 2, 0.05, 0.0);
        }
        return true;
    }

    private void release(boolean cone) {
        Vec3 origin = player.position().add(0, 1, 0);
        Vec3 look = player.getLookAngle();
        int count = 0;
        for (int theta = ANGLE_STEP; theta < 180; theta += ANGLE_STEP) {
            for (int phi = 0; phi < 360; phi += ANGLE_STEP) {
                double t = Math.toRadians(theta), p = Math.toRadians(phi);
                Vec3 dir = new Vec3(Math.sin(t) * Math.cos(p), Math.cos(t), Math.sin(t) * Math.sin(p));
                if (cone && Util.angleBetween(dir, look) > CONE_ANGLE) continue;
                AbilityManager.start(new AirBlast(player, bp, origin, dir, PUSH, BURST_RANGE, PARTICLE_CHANCE * 0.25, DAMAGE));
                count++;
            }
        }
        if (count > 0) {
            Util.sound(level, origin, SoundEvents.ENDER_DRAGON_FLAP, 1.0f, 0.8f);
            bp.addCooldown(NAME, COOLDOWN);
        }
    }
}
