package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Spread a line of fire along the ground. Ported from ProjectKorra's Blaze:
 * left click sends an arc (±14°, range 7, speed 15, cooldown 0.5 s);
 * tapping sneak rings you in fire (every 10°, range 7, cooldown 1 s). The fire burns out after a few seconds.
 */
public class Blaze extends ActiveAbility {
    public static final String NAME = "Blaze";
    static final double ARC = 14;
    static final double RANGE = 7;
    static final double SPEED = 15;
    static final long COOLDOWN = 500;
    static final double RING_ANGLE = 10;
    static final long RING_COOLDOWN = 1000;
    static final String RING_COOLDOWN_KEY = NAME + ".Ring";
    static final long FIRE_DURATION = 6000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, "Zone control: send a wave of fire racing across the ground.",
                    "Left click to spread fire in an arc in front of you. Tap sneak to surround yourself with a ring of fire.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || player.isInWater()) return;
            List<Vec3> dirs = new ArrayList<>();
            Vec3 look = player.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
            for (double a = -ARC; a <= ARC; a += 2) dirs.add(Util.rotateY(flat, a));
            AbilityManager.start(new Blaze(player, bp, dirs));
            bp.addCooldown(NAME, COOLDOWN);
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(RING_COOLDOWN_KEY) || player.isInWater()) return;
            List<Vec3> dirs = new ArrayList<>();
            for (double a = 0; a < 360; a += RING_ANGLE) dirs.add(Util.rotateY(new Vec3(1, 0, 0), a));
            AbilityManager.start(new Blaze(player, bp, dirs));
            bp.addCooldown(RING_COOLDOWN_KEY, RING_COOLDOWN);
        }
    }

    private final List<Vec3> dirs;
    private final Vec3 origin;
    private double distance = 1;

    public Blaze(ServerPlayer player, BendingPlayer bp, List<Vec3> dirs) {
        super(player, bp);
        this.dirs = dirs;
        this.origin = player.position();
        Util.sound(level, origin, SoundEvents.BLAZE_SHOOT, 0.6f, 0.8f);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        double next = Math.min(Scaling.of("Range", RANGE), distance + Scaling.of("Speed", SPEED) / 20.0);
        for (; distance <= next; distance += 1.0) {
            for (Vec3 d : dirs) {
                Vec3 p = origin.add(d.scale(distance));
                FireUtil.placeFire(level, BlockPos.containing(p), player, FIRE_DURATION);
            }
        }
        return distance < Scaling.of("Range", RANGE);
    }
}
