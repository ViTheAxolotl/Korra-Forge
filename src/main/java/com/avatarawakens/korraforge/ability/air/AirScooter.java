package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.ability.water.WaterSpout;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Ride a ball of air. Ported from ProjectKorra's AirScooter: speed 0.675, stays within 7 blocks of the ground,
 * 7 s cooldown after it ends.
 */
public class AirScooter extends ActiveAbility {
    public static final String NAME = "AirScooter";
    static final double SPEED = 0.675;
    static final int MAX_HEIGHT = 7;
    static final double HOVER = 1.5;
    static final long COOLDOWN = 7000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Mobility: ride a spinning ball of air to travel quickly.",
                    "Left click to hop on and steer by looking. Left click again or sneak to get off.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            AirScooter existing = AbilityManager.get(player, AirScooter.class);
            if (existing != null) {
                AbilityManager.remove(existing);
                return;
            }
            if (bp.isOnCooldown(NAME) || player.isInWater()) return;
            AbilityManager.removeIf(player, AirSpout.class);
            AbilityManager.removeIf(player, WaterSpout.class);
            AbilityManager.start(new AirScooter(player, bp));
        }
    }

    public AirScooter(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (player.isInWater() || player.isShiftKeyDown()) return false;
        int ground = Util.groundBelow(level, player.blockPosition(), MAX_HEIGHT);
        if (ground == Integer.MIN_VALUE) return false;
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1.0e-4) flat = new Vec3(0, 0, 0);
        else flat = flat.normalize().scale(Scaling.of("Speed", SPEED));
        // Ease toward hovering height above the ground.
        double targetY = ground + 1 + HOVER;
        double vy = Math.max(-0.3, Math.min(0.3, (targetY - player.getY()) * 0.5));
        Util.setVelocity(player, new Vec3(flat.x, vy, flat.z));
        player.resetFallDistance();
        Vec3 ball = player.position().add(0, -0.4, 0);
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians((ticks * 45 + i * 90) % 360);
            Util.particles(level, ParticleTypes.CLOUD, ball.add(Math.cos(a) * 0.5, Math.sin(a) * 0.3, Math.sin(a) * 0.5), 1, 0.02, 0.0);
        }
        return true;
    }

    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
        player.resetFallDistance();
    }
}
