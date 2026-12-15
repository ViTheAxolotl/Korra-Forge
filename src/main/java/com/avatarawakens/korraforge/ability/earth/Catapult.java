package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Launch yourself off the ground. Ported from ProjectKorra's Catapult: hold sneak on earth to charge up to
 * 4 stages (stage time multiplier 2), release to launch; aiming more than 45° from straight up launches you up.
 */
public class Catapult extends ActiveAbility {
    public static final String NAME = "Catapult";
    static final long COOLDOWN = 7000;
    static final double STAGE_TIME_MULT = 2.0;
    static final double MAX_ANGLE = Math.toRadians(45);
    static final int MAX_STAGE = 4;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Mobility: fling yourself into the air with the earth beneath you.",
                    "Stand on earth and hold sneak to build power (watch the dust bursts), then release sneak to launch where you're looking.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Catapult.class)) return;
            if (Util.earthUnder(player.serverLevel(), player) == null) return;
            AbilityManager.start(new Catapult(player, bp));
        }
    }

    private int stage = 1;
    private long stageStart = System.currentTimeMillis();

    public Catapult(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        var bound = bp.getBoundAbility(player);
        if (bound == null || !NAME.equals(bound.name)) return false;
        BlockState ground = Util.earthUnder(level, player);
        if (ground == null) return false;

        if (player.isShiftKeyDown()) {
            if (stage < MAX_STAGE && System.currentTimeMillis() - stageStart >= Math.max(0, STAGE_TIME_MULT * (stage - 1)) * 1000) {
                stage++;
                stageStart = System.currentTimeMillis();
                var dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
                Util.particles(level, dust, player.position(), 15, 0.5, 0.05);
                Util.particles(level, dust, player.position().add(0, 0.5, 0), 10, 0.5, 0.05);
                Util.sound(level, player.position(), SoundEvents.GHAST_SHOOT, 0.4f, 0.6f);
            }
            return true;
        }

        // Released: launch.
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 dir = player.getLookAngle().normalize();
        if (Util.angleBetween(up, dir) > MAX_ANGLE) dir = up;
        Util.setVelocity(player, dir.scale(stage + 0.5));
        player.resetFallDistance();
        bp.addCooldown(NAME, COOLDOWN);
        Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), player.position(), 30, 0.6, 0.1);
        Util.sound(level, player.position(), SoundEvents.GENERIC_EXPLODE, 0.4f, 1.4f);
        return false;
    }
}
