package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * Send a quake through the ground. Ported from ProjectKorra's Shockwave: hold sneak 2.5 s, then release for
 * a ring (range 15) or left click for a 40° cone. Damage 4, knockback 1.1, cooldown 6 s.
 */
public class Shockwave extends ActiveAbility {
    public static final String NAME = "Shockwave";
    static final long CHARGE_TIME = 2500;
    static final long COOLDOWN = 6000;
    static final float DAMAGE = 5;
    static final double KNOCKBACK = 1.1;
    static final double RANGE = 15;
    static final double CONE_ANGLE = Math.toRadians(40);

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Area burst: charge up, then slam the ground to hurt and knock back everything around you.",
                    "Hold sneak for 2.5 seconds, then release sneak for a ring around you, or left click to send it in a cone in front of you.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Charging.class)) return;
            AbilityManager.start(new Charging(player, bp));
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            Charging c = AbilityManager.get(player, Charging.class);
            if (c != null && c.charged()) {
                AbilityManager.remove(c);
                AbilityManager.start(new Shockwave(player, bp, true));
                bp.addCooldown(NAME, COOLDOWN);
            }
        }
    }

    public static class Charging extends ActiveAbility {
        Charging(ServerPlayer player, BendingPlayer bp) {
            super(player, bp);
        }

        boolean charged() { return elapsed() >= Scaling.of("ChargeTime", CHARGE_TIME); }

        @Override
        public String name() { return NAME; }

        @Override
        public boolean tick() {
            if (!stillBound(NAME)) return false;
            if (!player.isShiftKeyDown()) {
                if (charged() && player.onGround()) {
                    AbilityManager.start(new Shockwave(player, bp, false));
                    bp.addCooldown(NAME, COOLDOWN);
                }
                return false;
            }
            if (charged() && ticks % 4 == 0) {
                BlockState under = level.getBlockState(player.blockPosition().below());
                if (!under.isAir()) Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, under), player.position(), 6, 0.6, 0.05);
            }
            return true;
        }
    }

    private final Vec3 origin;
    private final Vec3 look;
    private final boolean cone;
    private double radius = 1;
    private final Set<Integer> affected = new HashSet<>();

    public Shockwave(ServerPlayer player, BendingPlayer bp, boolean cone) {
        super(player, bp);
        this.origin = player.position();
        Vec3 l = player.getLookAngle();
        this.look = new Vec3(l.x, 0, l.z).normalize();
        this.cone = cone;
        Util.sound(level, origin, SoundEvents.GENERIC_EXPLODE, 0.8f, 0.6f);
    }

    @Override
    public String name() { return NAME; }

    private boolean inCone(Vec3 dir) {
        return !cone || Util.angleBetween(dir, look) <= CONE_ANGLE;
    }

    @Override
    public boolean tick() {
        if (radius > Scaling.of("Range", RANGE)) return false;
        // Dust kicked up along the wavefront.
        int points = (int) (radius * 6);
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * i / points;
            Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
            if (!inCone(dir)) continue;
            Vec3 p = origin.add(dir.scale(radius));
            int g = Util.groundBelow(level, BlockPos.containing(p).above(2), 5);
            if (g == Integer.MIN_VALUE) continue;
            BlockState s = level.getBlockState(new BlockPos(BlockPos.containing(p).getX(), g, BlockPos.containing(p).getZ()));
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, s), new Vec3(p.x, g + 1.1, p.z), 3, 0.2, 0.1);
        }
        for (LivingEntity e : Util.livingAround(level, origin, radius + 1, player)) {
            if (affected.contains(e.getId()) || !e.onGround()) continue;
            Vec3 d = e.position().subtract(origin);
            d = new Vec3(d.x, 0, d.z);
            double dist = d.length();
            if (dist < radius - 1.5 || dist > radius + 0.5 || dist < 1.0e-3) continue;
            Vec3 dir = d.normalize();
            if (!inCone(dir)) continue;
            affected.add(e.getId());
            Util.damage(e, player, DAMAGE);
            Util.setVelocity(e, dir.scale(Scaling.of("Knockback", KNOCKBACK)).add(0, 0.5, 0));
        }
        radius += 1.0;
        return true;
    }
}
