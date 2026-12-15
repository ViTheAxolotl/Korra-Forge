package com.avatarawakens.korraforge.ability.water;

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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Ported from ProjectKorra's Surge.
 * Wave: tap sneak on water (range 12) to select it, then left click to send a wave (radius 3, range 20,
 * knockback 1, knockup 0.2, cooldown 0.5 s).
 * Wall: after selecting, hold sneak to raise a wall of water in front of you (5 blocks away, radius 2) that
 * blocks arrows and pushes things back; left click while holding it to freeze it into ice, again to thaw.
 */
public class Surge extends ActiveAbility {
    public static final String NAME = "Surge";
    static final double SELECT_RANGE = 12;
    static final double WAVE_RADIUS = 3;
    static final double WAVE_RANGE = 20;
    static final double WAVE_KNOCKBACK = 1;
    static final float WAVE_DAMAGE = 2;
    static final double WAVE_KNOCKUP = 0.2;
    static final double WAVE_SPEED = 1.5;  // blocks per tick
    static final long WAVE_COOLDOWN = 500;
    static final double WALL_DISTANCE = 5;
    static final double WALL_RADIUS = 2;
    static final long SELECT_TIMEOUT = 15_000;

    enum State { SELECTED, WAVE, WALL }

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, "Crowd control: send a crashing wave that knocks back and lightly hurts everything it hits, or raise a wall of water (or ice) to block attacks.",
                    "Tap sneak on water to select it (with no water in sight, holding sneak raises a wall from a water bottle). Then left click to send a wave, or hold sneak to raise a wall in front of you. Left click while holding the wall to freeze it.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            Surge s = AbilityManager.get(player, Surge.class);
            if (s != null && s.state == State.SELECTED) {
                s.state = State.WALL;
                return;
            }
            if (s != null && s.state == State.WALL) return;
            BlockPos source = WaterUtil.selectSource(player, SELECT_RANGE);
            if (source == null) {
                // Bottlebending: no water in sight, so raise the wall from a water bottle.
                if (s == null && WaterUtil.useWaterBottle(player)) {
                    Surge b = new Surge(player, bp, null);
                    b.state = State.WALL;
                    AbilityManager.start(b);
                    Util.sound(player.serverLevel(), player.position(), SoundEvents.BOTTLE_EMPTY, 0.6f, 1.0f);
                }
                return;
            }
            AbilityManager.removeIf(player, Surge.class);
            AbilityManager.start(new Surge(player, bp, source));
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            Surge s = AbilityManager.get(player, Surge.class);
            if (s == null) return;
            if (s.state == State.SELECTED && !bp.isOnCooldown(NAME)) {
                s.launchWave();
                bp.addCooldown(NAME, WAVE_COOLDOWN);
            } else if (s.state == State.WALL) {
                s.frozen = !s.frozen;
                Util.sound(s.level, s.wallCenter(), s.frozen ? SoundEvents.GLASS_PLACE : SoundEvents.GLASS_BREAK, 0.8f, 1.2f);
            }
        }
    }

    private final BlockPos source;
    private State state = State.SELECTED;
    private Vec3 location;
    private Vec3 direction;
    private double radius = 1;
    private boolean frozen;
    private final Set<Integer> affected = new HashSet<>();

    public Surge(ServerPlayer player, BendingPlayer bp, BlockPos source) {
        super(player, bp);
        this.source = source;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public void onRemove() {
        if (state == State.WALL) WaterReturn.start(player, bp, wallCenter());
        else if (state == State.WAVE && location != null) WaterReturn.start(player, bp, location);
    }

    void launchWave() {
        state = State.WAVE;
        location = Vec3.atCenterOf(source).add(0, 1, 0);
        direction = Util.targetPoint(player, WAVE_RANGE).subtract(location).normalize();
        Util.sound(level, location, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.8f, 1.0f);
    }

    Vec3 wallCenter() {
        return player.getEyePosition().add(player.getLookAngle().scale(WALL_DISTANCE));
    }

    /** Positions of a flat disc of the given radius facing the given direction. */
    private List<BlockPos> disc(Vec3 center, Vec3 facing, double r) {
        Vec3 f = facing.normalize();
        Vec3 side = f.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1.0e-4) side = new Vec3(1, 0, 0);
        side = side.normalize();
        Vec3 up = side.cross(f).normalize();
        List<BlockPos> out = new ArrayList<>();
        for (double a = -r; a <= r; a += 0.7) {
            for (double b = -r; b <= r; b += 0.7) {
                if (a * a + b * b > r * r) continue;
                BlockPos p = BlockPos.containing(center.add(side.scale(a)).add(up.scale(b)));
                if (!out.contains(p)) out.add(p);
            }
        }
        return out;
    }

    @Override
    public boolean tick() {
        switch (state) {
            case SELECTED -> {
                if (elapsed() > SELECT_TIMEOUT || !Util.isWaterSource(level, source)) return false;
                if (ticks % 4 == 0) Util.particles(level, ParticleTypes.SPLASH, Vec3.atCenterOf(source).add(0, 0.6, 0), 8, 0.3, 0.0);
                return true;
            }
            case WAVE -> {
                radius = Math.min(WAVE_RADIUS, radius + 0.25);
                location = location.add(direction.scale(WAVE_SPEED));
                if (location.distanceTo(Vec3.atCenterOf(source)) > WAVE_RANGE) return false;
                if (Util.isSolid(level, BlockPos.containing(location))) return false;
                for (BlockPos p : disc(location, direction, radius)) WaterUtil.showWater(level, p, 150, player);
                for (LivingEntity e : Util.livingAround(level, location, radius, player)) {
                    if (!affected.add(e.getId())) continue;
                    Util.damage(e, player, WAVE_DAMAGE);
                    Util.setVelocity(e, direction.scale(WAVE_KNOCKBACK).add(0, WAVE_KNOCKUP, 0));
                    e.clearFire();
                }
                return true;
            }
            case WALL -> {
                if (!player.isShiftKeyDown() || !stillBound(NAME)) return false;
                Vec3 center = wallCenter();
                Vec3 look = player.getLookAngle();
                BlockState block = frozen ? Blocks.ICE.defaultBlockState() : Blocks.WATER.defaultBlockState();
                for (BlockPos p : disc(center, look, WALL_RADIUS)) WaterUtil.show(level, p, block, 150);
                for (Entity e : level.getEntities(player, new AABB(center, center).inflate(WALL_RADIUS + 0.5))) {
                    if (e instanceof Projectile) e.discard();
                    else if (e instanceof LivingEntity) Util.setVelocity(e, look.normalize().scale(0.4).add(0, 0.1, 0));
                }
                return true;
            }
        }
        return false;
    }
}
