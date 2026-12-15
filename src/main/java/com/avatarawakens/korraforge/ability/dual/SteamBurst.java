package com.avatarawakens.korraforge.ability.dual;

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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Steam Burst (Water + Fire, dual): hold sneak to blast a cone of scalding steam 8 blocks ahead, aimed where you look.
 * It scalds and blinds everything in it every half second, for up to 5 seconds or until you let go. The cooldown (8 s)
 * starts when it stops.
 */
public class SteamBurst extends ActiveAbility {
    public static final String NAME = "SteamBurst";
    static final double DAMAGE = 1;
    static final double RANGE = 8;
    static final long DURATION = 5000;
    static final long COOLDOWN = 8000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, Element.FIRE, "Steam (Water + Fire): a cone of scalding steam that hurts and blinds.",
                    "Hold sneak. A cone of steam keeps pouring out where you look (up to 5 seconds), scalding and blinding everything in it.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, SteamBurst.class)) return;
            AbilityManager.start(new SteamBurst(player, bp));
            Util.sound(player.serverLevel(), player.position(), SoundEvents.FIRE_EXTINGUISH, 1.2f, 0.6f);
        }
    }

    private final int maxTicks;

    public SteamBurst(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.maxTicks = (int) (Math.min(Scaling.of("Duration", DURATION), DURATION * 3) / 50);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME) || ticks >= maxTicks) return false;
        double range = Scaling.of("Range", RANGE);
        Vec3 eye = player.getEyePosition().subtract(0, 0.3, 0);
        Vec3 look = player.getLookAngle();
        for (int i = 0; i < 4; i++) {
            double d = 0.8 + player.getRandom().nextDouble() * (range - 0.8);
            double spread = d * 0.3;
            Vec3 p = eye.add(look.scale(d)).add((player.getRandom().nextDouble() - 0.5) * spread, (player.getRandom().nextDouble() - 0.5) * spread, (player.getRandom().nextDouble() - 0.5) * spread);
            Util.particles(level, ticks % 2 == 0 ? ParticleTypes.CLOUD : ParticleTypes.WHITE_ASH, p, 2, 0.1, 0.02);
        }
        if (ticks % 10 == 0) {
            for (LivingEntity e : Dual.cone(level, player, range, 28)) {
                Util.damage(e, player, (float) Scaling.of("Damage", DAMAGE));
                e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, true));
            }
        }
        return true;
    }

    /** The cooldown starts when the steam stops. */
    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
    }
}
