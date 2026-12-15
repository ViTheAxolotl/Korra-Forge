package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A sweeping arc of cutting air. Ported from ProjectKorra's AirSwipe: arc 16°, step 4°, range 14, speed 25,
 * damage 2, push 0.5, cooldown 1.5 s. Holding sneak charges it up to 3x damage and push over 2.5 s.
 */
public class AirSwipe extends ActiveAbility {
    public static final String NAME = "AirSwipe";
    static final double ARC = 16;
    static final double STEP = 4;
    static final double RANGE = 14;
    static final double SPEED = 25;
    static final float DAMAGE = 3;
    static final double PUSH = 0.5;
    static final long COOLDOWN = 1500;
    static final double CHARGE_FACTOR = 3;
    static final long MAX_CHARGE_TIME = 2500;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Airbending's main damage: slash a wide arc of air. Hold sneak to charge it for up to triple damage.",
                    "Left click to swipe. Hold sneak to charge a stronger swipe, then release sneak to let it go.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            AbilityManager.start(new AirSwipe(player, bp, 1.0));
            bp.addCooldown(NAME, COOLDOWN);
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Charging.class)) return;
            AbilityManager.start(new Charging(player, bp));
        }
    }

    /** Holding sneak to build up a stronger swipe. */
    public static class Charging extends ActiveAbility {
        Charging(ServerPlayer player, BendingPlayer bp) {
            super(player, bp);
        }

        @Override
        public String name() { return NAME; }

        @Override
        public boolean tick() {
            if (!stillBound(NAME)) return false;
            double fraction = Math.min(1.0, elapsed() / (double) MAX_CHARGE_TIME);
            if (!player.isShiftKeyDown()) {
                AbilityManager.start(new AirSwipe(player, bp, 1.0 + (CHARGE_FACTOR - 1.0) * fraction));
                bp.addCooldown(NAME, COOLDOWN);
                return false;
            }
            Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(1.0));
            Util.particles(level, ParticleTypes.CLOUD, hand, 1 + (int) (fraction * 4), 0.15 + fraction * 0.2, 0.0);
            return true;
        }
    }

    private final List<Vec3> streams = new ArrayList<>();
    private final List<Vec3> directions = new ArrayList<>();
    private final Set<Integer> affected = new HashSet<>();
    private final Vec3 origin;
    private final double factor;

    public AirSwipe(ServerPlayer player, BendingPlayer bp, double factor) {
        super(player, bp);
        this.factor = factor;
        this.origin = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        for (double a = -ARC; a <= ARC; a += STEP) {
            streams.add(origin);
            directions.add(Util.rotateY(look, a).normalize());
        }
        Util.sound(level, origin, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.4f);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        boolean any = false;
        for (int i = 0; i < streams.size(); i++) {
            Vec3 loc = streams.get(i);
            if (loc == null) continue;
            Vec3 dir = directions.get(i);
            for (double moved = 0; moved < Scaling.of("Speed", SPEED) / 20.0 && loc != null; moved += 0.5) {
                loc = loc.add(dir.scale(0.5));
                if (loc.distanceToSqr(origin) > Scaling.of("Range", RANGE) * Scaling.of("Range", RANGE) || Util.isSolid(level, BlockPos.containing(loc))) {
                    loc = null;
                    break;
                }
                for (LivingEntity e : Util.livingAround(level, loc, 0.5, player)) {
                    if (!affected.add(e.getId())) continue;
                    Util.damage(e, player, (float) (DAMAGE * factor));
                    Util.setVelocity(e, e.getDeltaMovement().add(dir.scale(PUSH * factor)).add(0, 0.1, 0));
                }
            }
            streams.set(i, loc);
            if (loc != null) {
                any = true;
                Util.particles(level, ParticleTypes.CLOUD, loc, 2, 0.1, 0.0);
            }
        }
        return any;
    }
}
