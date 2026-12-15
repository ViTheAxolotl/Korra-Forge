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
import net.minecraft.world.phys.Vec3;

/**
 * Smoke Bomb (Fire + Air, dual): left click to burst a thick cloud of smoke where you stand (radius 4) that lasts 10
 * seconds. You are invisible for as long as you are inside it, and the effect fades a moment after you step out.
 * Cooldown 20 s.
 */
public class SmokeBomb extends ActiveAbility {
    public static final String NAME = "SmokeBomb";
    static final double RADIUS = 4;
    static final long DURATION = 10_000;
    static final long COOLDOWN = 20_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, Element.AIR, "Smoke (Fire + Air): burst a cloud of smoke that makes you invisible while you stand inside it.",
                    "Left click. The cloud stays where it bursts for 10 seconds; step out and you can be seen again.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            AbilityManager.start(new SmokeBomb(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.FIRECHARGE_USE, 1.0f, 0.6f);
        }
    }

    private final Vec3 centre;
    private final double radius;
    private final int maxTicks;
    private boolean hid;

    public SmokeBomb(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.centre = player.position().add(0, 0.9, 0);
        this.radius = Scaling.of("Radius", RADIUS);
        // Counted in ticks and capped, so scaling can never make the cloud stay.
        this.maxTicks = (int) (Math.min(Scaling.of("Duration", DURATION), DURATION * 3) / 50);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (ticks >= maxTicks) return false;
        Util.particles(level, ParticleTypes.LARGE_SMOKE, centre, 14, radius * 0.5, 0.005);
        if (ticks % 4 == 0) Util.particles(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, centre.add(0, 0.5, 0), 2, radius * 0.4, 0.02);
        if (player.position().add(0, 0.9, 0).distanceToSqr(centre) <= radius * radius) {
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 12, 0, false, false));
            hid = true;
        }
        return true;
    }

    /** The cloud is gone: so is the invisibility it gave. */
    @Override
    public void onRemove() {
        if (!hid) return;
        MobEffectInstance cur = player.getEffect(MobEffects.INVISIBILITY);
        if (cur != null && cur.getDuration() <= 12) player.removeEffect(MobEffects.INVISIBILITY);
    }
}
