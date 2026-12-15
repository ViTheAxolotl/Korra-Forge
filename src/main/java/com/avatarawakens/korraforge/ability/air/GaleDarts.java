package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Shot;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * GaleDarts (Avatar Awakens original): hold sneak to spin up to 3 small blades of air around you (one every 0.4 s).
 * Each left click fires one, fast and straight, up to 15 blocks: 1 heart each. Unfired darts fade after 10 s.
 * Cooldown 4 s once they're all gone.
 */
public class GaleDarts extends ActiveAbility {
    public static final String NAME = "GaleDarts";
    static final int MAX_DARTS = 3;
    static final long SPIN_UP = 400;
    static final double RANGE = 15;
    static final double SPEED = 30;
    static final float DAMAGE = 2;
    static final long DURATION = 10_000;
    static final long COOLDOWN = 4000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Spin up to three blades of air around you and fire them one at a time.",
                    "Hold sneak to spin up blades of air (up to 3). Left click to fire one where you're looking. They fade after 10 seconds.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            GaleDarts g = AbilityManager.get(player, GaleDarts.class);
            if (g == null) AbilityManager.start(new GaleDarts(player, bp));
            else g.lastSpin = System.currentTimeMillis();
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            GaleDarts g = AbilityManager.get(player, GaleDarts.class);
            if (g != null) g.fire();
        }
    }

    private int darts;
    private int fired;
    private long lastSpin;

    public GaleDarts(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        lastSpin = System.currentTimeMillis() - SPIN_UP;
    }

    @Override
    public String name() { return NAME; }

    void fire() {
        if (darts <= 0) return;
        darts--;
        fired++;
        Vec3 from = player.getEyePosition().add(player.getLookAngle().scale(0.8));
        AbilityManager.start(new Shot(player, bp, NAME, from, Shot.aim(player, from, Scaling.of("Range", RANGE)),
                Scaling.of("Speed", SPEED) / 20.0, Scaling.of("Range", RANGE), DAMAGE, 0.6, 0.3, ParticleTypes.SWEEP_ATTACK, 1));
        Util.sound(level, from, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 1.8f);
    }

    @Override
    public boolean tick() {
        if (!stillBound(NAME) || elapsed() > DURATION) return false;
        if (player.isShiftKeyDown() && darts + fired < MAX_DARTS && System.currentTimeMillis() - lastSpin >= SPIN_UP) {
            darts++;
            lastSpin = System.currentTimeMillis();
            Util.sound(level, player.position(), SoundEvents.PHANTOM_FLAP, 0.4f, 2.0f);
        }
        // The darts circle your shoulders.
        for (int i = 0; i < darts; i++) {
            double a = Math.toRadians(ticks * 18 + i * 120);
            Util.particles(level, ParticleTypes.CLOUD, player.position().add(Math.cos(a) * 0.9, 1.4, Math.sin(a) * 0.9), 1, 0.0, 0.0);
        }
        return !(fired >= MAX_DARTS || (darts == 0 && fired > 0 && !player.isShiftKeyDown()));
    }

    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
    }
}
