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

/** Propel yourself with fire. Ported from ProjectKorra's FireJet: speed 0.8, 2 s, 7 s cooldown, click again to stop. */
public class FireJet extends ActiveAbility {
    public static final String NAME = "FireJet";
    static final double SPEED = 0.8;
    static final long DURATION = 2000;
    static final long COOLDOWN = 7000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, "Mobility: blast fire behind you to fly where you're looking.",
                    "Left click to jet forward. Left click again to stop early.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            FireJet existing = AbilityManager.get(player, FireJet.class);
            if (existing != null) {
                AbilityManager.remove(existing);
                return;
            }
            if (bp.isOnCooldown(NAME) || player.isInWater()) return;
            AbilityManager.start(new FireJet(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.FIRECHARGE_USE, 0.8f, 1.0f);
        }
    }

    private double speed = SPEED;
    private long duration = DURATION;

    public FireJet(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    /** JetBlast / JetBlaze: make this jet faster and last longer (time counts from the start of the jet). */
    public void boost(double newSpeed, long newDuration) {
        this.speed = newSpeed;
        this.duration = newDuration;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (player.isInWater() || elapsed() > Scaling.of("Duration", duration)) return false;
        double timeFactor = 1 - elapsed() / (2.0 * Scaling.of("Duration", duration));
        Vec3 velocity = player.getLookAngle().normalize().scale(Scaling.of("Speed", speed) * timeFactor);
        Util.setVelocity(player, velocity);
        player.resetFallDistance();
        Util.particles(level, ParticleTypes.FLAME, player.position(), 10, 0.3, 0.01);
        if (level.random.nextInt(2) == 0) Util.sound(level, player.position(), SoundEvents.FIRE_AMBIENT, 0.6f, 1.0f);
        return true;
    }
}
