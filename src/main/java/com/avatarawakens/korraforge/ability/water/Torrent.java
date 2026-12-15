package com.avatarawakens.korraforge.ability.water;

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

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

/**
 * Ported from ProjectKorra's Torrent.
 * Left click on water (range 16) to select it, then hold sneak to swirl it around you (radius 3).
 * Left click while it swirls to lash it out as a stream that follows your aim (range 25, damage 3,
 * knockback 1, knockup 0.2, up to 2 hits). Release sneak while it swirls to burst it outward as a wave
 * (radius 12, knockback 1.5).
 */
public class Torrent extends ActiveAbility {
    public static final String NAME = "Torrent";
    static final double SELECT_RANGE = 16;
    static final double RING_RADIUS = 3;
    static final double RANGE = 25;
    static final float DAMAGE = 4;
    static final float WAVE_DAMAGE = 2;
    static final long COOLDOWN = 2000;
    static final double KNOCKBACK = 1;
    static final double KNOCKUP = 0.2;
    static final int MAX_HITS = 3;
    static final double STREAM_SPEED = 1.2;   // blocks per tick
    static final int TRAIL = 6;
    static final double WAVE_RADIUS = 12;
    static final double WAVE_KNOCKBACK = 1.5;
    static final double WAVE_GROW = 0.5;
    static final long SELECT_TIMEOUT = 15_000;

    enum State { SELECTED, RING, STREAM, WAVE }

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, "A steerable whip of water that can hit up to 3 enemies in one lash, or burst outward as a wave that damages and pushes everyone around you.",
                    "Left click on water to select it (or just hold sneak to use a water bottle). Hold sneak to swirl it around you. Left click to lash it out (it follows your aim), or release sneak to burst it outward as a wave.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            Torrent t = AbilityManager.get(player, Torrent.class);
            if (t != null && t.state == State.RING) {
                if (bp.isOnCooldown(NAME)) return;
                t.launchStream();
                bp.addCooldown(NAME, COOLDOWN);
                return;
            }
            if (t != null && t.state != State.SELECTED) return;
            BlockPos source = WaterUtil.selectSource(player, SELECT_RANGE);
            if (source == null) return;
            AbilityManager.removeIf(player, Torrent.class);
            AbilityManager.start(new Torrent(player, bp, source));
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            Torrent t = AbilityManager.get(player, Torrent.class);
            if (t != null && t.state == State.SELECTED) {
                t.state = State.RING;
                Util.sound(player.serverLevel(), player.position(), SoundEvents.PLAYER_SPLASH, 0.6f, 1.2f);
            } else if (t == null && WaterUtil.useWaterBottle(player)) {
                // Bottlebending: no water selected, so swirl the water from a bottle.
                Torrent b = new Torrent(player, bp, null);
                b.state = State.RING;
                AbilityManager.start(b);
                Util.sound(player.serverLevel(), player.position(), SoundEvents.BOTTLE_EMPTY, 0.6f, 1.0f);
            }
        }
    }

    private final BlockPos source;
    private State state = State.SELECTED;
    private Vec3 head;
    private final Deque<BlockPos> trail = new ArrayDeque<>();
    private double travelled;
    private int hits;
    private double waveRadius = 1;
    private Vec3 waveCenter;
    private final Set<Integer> affected = new HashSet<>();

    public Torrent(ServerPlayer player, BendingPlayer bp, BlockPos source) {
        super(player, bp);
        this.source = source;
    }

    @Override
    public String name() { return NAME; }

    private Vec3 ringPoint(double angleDeg) {
        double a = Math.toRadians(angleDeg);
        return player.position().add(Math.cos(a) * RING_RADIUS, 1.2, Math.sin(a) * RING_RADIUS);
    }

    @Override
    public void onRemove() {
        Vec3 from = switch (state) {
            case SELECTED -> null;
            case RING -> ringPoint(ticks * 20);
            case STREAM -> head;
            case WAVE -> waveCenter;
        };
        WaterReturn.start(player, bp, from);
    }

    void launchStream() {
        state = State.STREAM;
        head = ringPoint(ticks * 20);
        Util.sound(level, head, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.8f, 1.2f);
    }

    @Override
    public boolean tick() {
        switch (state) {
            case SELECTED -> {
                if (elapsed() > SELECT_TIMEOUT || !Util.isWaterSource(level, source)) return false;
                if (ticks % 4 == 0) Util.particles(level, ParticleTypes.SPLASH, Vec3.atCenterOf(source).add(0, 0.6, 0), 8, 0.3, 0.0);
                return true;
            }
            case RING -> {
                if (!stillBound(NAME)) return false;
                if (!player.isShiftKeyDown()) {
                    state = State.WAVE;
                    waveCenter = player.position().add(0, 1, 0);
                    return true;
                }
                for (int i = 0; i < 3; i++) {
                    WaterUtil.showWater(level, BlockPos.containing(ringPoint(ticks * 20 + i * 25)), 100, player);
                }
                return true;
            }
            case STREAM -> {
                // The stream bends toward wherever you're aiming.
                Vec3 target = Util.targetPoint(player, Scaling.of("Range", RANGE));
                Vec3 dir = target.subtract(head);
                if (dir.lengthSqr() < 0.25) return false;
                dir = dir.normalize();
                for (double moved = 0; moved < STREAM_SPEED; moved += 0.5) {
                    head = head.add(dir.scale(0.5));
                    travelled += 0.5;
                    if (travelled > Scaling.of("Range", RANGE)) return false;
                    BlockPos p = BlockPos.containing(head);
                    if (Util.isSolid(level, p)) return false;
                    for (LivingEntity e : Util.livingAround(level, head, 0.6, player)) {
                        if (!affected.add(e.getId())) continue;
                        Util.damage(e, player, DAMAGE);
                        Util.setVelocity(e, dir.scale(Scaling.of("Knockback", KNOCKBACK)).add(0, KNOCKUP, 0));
                        e.clearFire();
                        if (++hits >= MAX_HITS) return false;
                    }
                }
                BlockPos p = BlockPos.containing(head);
                if (trail.isEmpty() || !trail.peekLast().equals(p)) {
                    if (WaterUtil.showWater(level, p, 200, player)) trail.addLast(p);
                    while (trail.size() > TRAIL) trail.removeFirst();
                }
                for (BlockPos t : trail) WaterUtil.showWater(level, t, 100, player);
                return true;
            }
            case WAVE -> {
                waveRadius += WAVE_GROW;
                if (waveRadius > WAVE_RADIUS) return false;
                int points = (int) (waveRadius * 5);
                for (int i = 0; i < points; i++) {
                    double a = 2 * Math.PI * i / points;
                    BlockPos p = BlockPos.containing(waveCenter.add(Math.cos(a) * waveRadius, 0, Math.sin(a) * waveRadius));
                    WaterUtil.showWater(level, p, 100, player);
                }
                for (LivingEntity e : Util.livingAround(level, waveCenter, waveRadius + 1, player)) {
                    if (affected.contains(e.getId())) continue;
                    Vec3 d = e.position().subtract(waveCenter);
                    d = new Vec3(d.x, 0, d.z);
                    if (d.length() < waveRadius - 1 || d.lengthSqr() < 1.0e-4) continue;
                    affected.add(e.getId());
                    Util.damage(e, player, WAVE_DAMAGE);
                    Util.setVelocity(e, d.normalize().scale(WAVE_KNOCKBACK).add(0, 0.3, 0));
                    e.clearFire();
                }
                return true;
            }
        }
        return false;
    }
}
