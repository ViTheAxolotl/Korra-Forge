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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Whip up a tornado that sweeps up anything it touches. Ported from ProjectKorra's Tornado:
 * radius 10, height 20, range 25, active while sneaking. It moves toward where you look.
 * Step inside it yourself to be carried up.
 */
public class Tornado extends ActiveAbility {
    public static final String NAME = "Tornado";
    static final double RADIUS = 10;
    static final double HEIGHT = 20;
    static final double RANGE = 25;
    static final double SPEED = 1.0;   // blocks per tick
    static final double PUSH = 1.0;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Control: a towering tornado that lifts and flings anything caught in it.",
                    "Hold sneak to create a tornado where you're looking. It follows your aim. Release sneak to stop.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (!AbilityManager.has(player, Tornado.class)) AbilityManager.start(new Tornado(player, bp));
        }
    }

    private Vec3 base;
    private double height = 2;

    public Tornado(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.base = groundAt(Util.targetPoint(player, Scaling.of("Range", RANGE)));
    }

    @Override
    public String name() { return NAME; }

    private Vec3 groundAt(Vec3 p) {
        int g = Util.groundBelow(level, BlockPos.containing(p), 30);
        return g == Integer.MIN_VALUE ? p : new Vec3(p.x, g + 1, p.z);
    }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME)) return false;
        height = Math.min(Scaling.of("Height", HEIGHT), height + 0.5);

        // Drift toward the aim point.
        Vec3 target = groundAt(Util.targetPoint(player, Scaling.of("Range", RANGE)));
        Vec3 move = new Vec3(target.x - base.x, 0, target.z - base.z);
        if (move.length() > Scaling.of("Speed", SPEED)) move = move.normalize().scale(Scaling.of("Speed", SPEED));
        base = groundAt(base.add(move).add(0, 2, 0));

        AABB box = new AABB(base.x - Scaling.of("Radius", RADIUS), base.y, base.z - Scaling.of("Radius", RADIUS), base.x + Scaling.of("Radius", RADIUS), base.y + height, base.z + Scaling.of("Radius", RADIUS));
        for (Entity e : level.getEntities((Entity) null, box, en -> !en.isSpectator())) {
            double dy = e.getY() - base.y;
            if (dy < 0 || dy > height) continue;
            double r = Scaling.of("Radius", RADIUS) * (dy / Scaling.of("Height", HEIGHT)) + 1.0; // funnel: narrow at the bottom, wide at the top
            double dx = e.getX() - base.x, dz = e.getZ() - base.z;
            if (dx * dx + dz * dz > r * r) continue;
            // Spin around the funnel while rising.
            Vec3 tangent = new Vec3(-dz, 0, dx);
            tangent = tangent.lengthSqr() < 1.0e-4 ? Vec3.ZERO : tangent.normalize().scale(0.4 * PUSH);
            double up = dy < height - 1 ? 0.35 * PUSH : 0.0;
            Util.setVelocity(e, new Vec3(tangent.x + move.x * 0.5, up, tangent.z + move.z * 0.5));
            e.resetFallDistance();
        }

        // Draw the funnel.
        for (double y = 0; y < height; y += 1.5) {
            double r = Scaling.of("Radius", RADIUS) * (y / Scaling.of("Height", HEIGHT)) + 0.5;
            double a = Math.toRadians((ticks * 30 + y * 25) % 360);
            Util.particles(level, ParticleTypes.CLOUD, base.add(Math.cos(a) * r, y, Math.sin(a) * r), 1, 0.1, 0.0);
            Util.particles(level, ParticleTypes.CLOUD, base.add(-Math.cos(a) * r, y, -Math.sin(a) * r), 1, 0.1, 0.0);
        }
        return true;
    }
}
