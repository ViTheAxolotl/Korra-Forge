package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * Flamethrower (Avatar Awakens original): hold sneak to pour a stream of fire where you're looking, for up to 3 s.
 * Range 6. Everyone in the stream takes half a heart every quarter second and keeps burning. Cooldown 6 s,
 * starting when you stop. Doesn't work in water.
 */
public class Flamethrower extends ActiveAbility {
    public static final String NAME = "Flamethrower";
    static final double RANGE = 6;
    static final float DAMAGE = 1;
    static final long DURATION = 3000;
    static final long COOLDOWN = 6000;
    static final int BURN_SECONDS = 3;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, "Sustained damage: hold a stream of fire on enemies that hurts them several times a second and sets them alight.",
                    "Hold sneak to pour fire where you're looking, for up to 3 seconds. Release sneak to stop.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || player.isInWater() || AbilityManager.has(player, Flamethrower.class)) return;
            AbilityManager.start(new Flamethrower(player, bp));
        }
    }

    public Flamethrower(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME) || player.isInWater()) return false;
        if (elapsed() > Scaling.of("Duration", DURATION)) return false;
        Vec3 eye = player.getEyePosition().add(0, -0.25, 0);
        Vec3 look = player.getLookAngle();
        double range = Scaling.of("Range", RANGE);
        boolean hitTick = ticks % 5 == 0;
        Set<LivingEntity> hit = new HashSet<>();
        for (double d = 0.8; d <= range; d += 0.5) {
            Vec3 p = eye.add(look.scale(d));
            if (Util.isSolid(level, BlockPos.containing(p))) break;
            Util.particles(level, ParticleTypes.FLAME, p, 2, 0.05 + d * 0.05, 0.02);
            if (hitTick) hit.addAll(Util.livingAround(level, p, 0.6 + d * 0.08, player));
        }
        for (LivingEntity e : hit) {
            e.invulnerableTime = 0;
            Util.damage(e, player, DAMAGE);
            com.avatarawakens.korraforge.core.Util.ignite(e, BURN_SECONDS);
        }
        if (ticks % 4 == 0) Util.sound(level, eye, SoundEvents.BLAZE_BURN, 0.6f, 1.2f);
        return true;
    }

    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
    }
}
