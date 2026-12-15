package com.avatarawakens.korraforge.ability.dual;

import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Small helpers shared by the dual moves (Mud, Steam, Weather, Clay, Sound and Smoke). */
final class Dual {
    private Dual() {}

    /** Everything living within a radius of a point except the caster (and spectators). */
    static List<LivingEntity> around(ServerLevel level, ServerPlayer caster, Vec3 centre, double radius) {
        AABB box = new AABB(centre, centre).inflate(radius, Math.max(2.0, radius), radius);
        return level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != caster && e.isAlive() && !e.isSpectator() && e.position().distanceToSqr(centre) <= (radius + 0.6) * (radius + 0.6));
    }

    /** Everything living in a cone in front of the caster: within range and within the half angle (degrees). */
    static List<LivingEntity> cone(ServerLevel level, ServerPlayer caster, double range, double halfAngleDeg) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        double cos = Math.cos(Math.toRadians(halfAngleDeg));
        AABB box = new AABB(eye, eye).inflate(range);
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> {
            if (e == caster || !e.isAlive() || e.isSpectator()) return false;
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double d = to.length();
            return d <= range && d > 0.01 && to.normalize().dot(look) >= cos;
        });
    }

    /** Ground that a mud or clay move can turn: dirt, sand, grass, gravel, stone and the like. */
    static boolean turnable(BlockState s) {
        return Util.isEarthGround(s) || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY);
    }

    /** The top solid block at or just under a column's height near {@code y}, or null if there is none within a few blocks. */
    static BlockPos surface(ServerLevel level, int x, int y, int z) {
        for (int dy = 2; dy >= -3; dy--) {
            BlockPos p = new BlockPos(x, y + dy, z);
            BlockState s = level.getBlockState(p);
            if (!s.getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) return p;
        }
        return null;
    }
}
