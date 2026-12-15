package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Raise a boulder, carry it and smash it into enemies. A simplified port of ProjectKorra's EarthSmash:
 * hold sneak 1.5 s while looking at earth (range 12), release to lift a boulder; tap sneak while looking at it
 * to grab it and carry it while you hold sneak; left click to shoot it (range 25, collision radius 2.5,
 * damage 2-5, knockback 3.5). The boulder crumbles after 30 s. Cooldown 3 s.
 * Riding the boulder (PK's flight mode) isn't ported yet.
 */
public class EarthSmash extends ActiveAbility {
    public static final String NAME = "EarthSmash";
    static final double SELECT_RANGE = 12;
    static final long CHARGE_TIME = 1500;
    static final long COOLDOWN = 6000;
    static final long DURATION = 30_000;
    static final double GRAB_RANGE = 16;
    static final double GRAB_DETECTION = 2.5;
    static final double SHOOT_RANGE = 25;
    static final double COLLISION_RADIUS = 2.5;
    static final float MIN_DAMAGE = 5;
    static final float MAX_DAMAGE = 10;
    static final double KNOCKBACK = 3.5;
    static final double KNOCKUP = 0.15;
    static final double SHOOT_SPEED = 1.5;   // blocks per tick
    static final double CARRY_DISTANCE = 4;

    enum State { FLOATING, GRABBED, SHOT }

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Your hardest hit: lift a huge boulder and smash it into enemies. Slow to set up, long cooldown.",
                    "Hold sneak while looking at earth until the dust rises, then release to lift a boulder. Tap sneak while looking at your boulder to grab it, and hold sneak to carry it. Left click to launch it.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            // Grab an existing boulder if you're looking at it.
            for (EarthSmash smash : AbilityManager.getAll(player, EarthSmash.class)) {
                if (smash.state == State.FLOATING && smash.isLookedAt()) {
                    smash.state = State.GRABBED;
                    return;
                }
            }
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Charging.class)) return;
            AbilityManager.start(new Charging(player, bp));
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            for (EarthSmash smash : AbilityManager.getAll(player, EarthSmash.class)) {
                if (smash.state != State.SHOT) {
                    smash.shoot();
                    return;
                }
            }
        }
    }

    /** Holding sneak to gather the boulder. */
    public static class Charging extends ActiveAbility {
        Charging(ServerPlayer player, BendingPlayer bp) {
            super(player, bp);
        }

        @Override
        public String name() { return NAME; }

        @Override
        public boolean tick() {
            if (!stillBound(NAME)) return false;
            boolean charged = elapsed() >= Scaling.of("ChargeTime", CHARGE_TIME);
            if (!player.isShiftKeyDown()) {
                if (charged) lift();
                return false;
            }
            if (charged && ticks % 5 == 0) {
                Util.particles(level, ParticleTypes.POOF, player.getEyePosition().add(player.getLookAngle().scale(1.2)), 3, 0.2, 0.0);
            }
            return true;
        }

        private void tell(String msg) {
            player.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.GRAY), true);
        }

        private void lift() {
            BlockHitResult hit = Util.clip(player, SELECT_RANGE, ClipContext.Fluid.NONE);
            BlockPos ground = hit.getType() == HitResult.Type.MISS ? null : hit.getBlockPos();
            // Looking at the side of a block or a thin layer on top (snow): use the earth under it.
            if (ground != null && !Util.isEarth(level.getBlockState(ground)) && Util.isEarth(level.getBlockState(ground.below()))) {
                ground = ground.below();
            }
            if (ground == null || !Util.isEarth(level.getBlockState(ground))) {
                tell("Look at earth within " + (int) SELECT_RANGE + " blocks to lift a boulder.");
                return;
            }
            BlockState earth = level.getBlockState(ground);
            EarthSmash smash = new EarthSmash(player, bp, Vec3.atCenterOf(ground).add(0, 2, 0), earth);
            if (!smash.place()) {
                tell("There's no room for a boulder there.");
                return;
            }
            AbilityManager.start(smash);
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(level, Vec3.atCenterOf(ground), SoundEvents.GRAVEL_BREAK, 1.0f, 0.5f);
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), Vec3.atCenterOf(ground).add(0, 1, 0), 30, 1.0, 0.1);
        }
    }

    private final BlockState earth;
    private Vec3 center;
    private State state = State.FLOATING;
    private final List<BlockPos> placed = new ArrayList<>();
    private Vec3 shotOrigin;
    private Vec3 shotDir;

    public EarthSmash(ServerPlayer player, BendingPlayer bp, Vec3 center, BlockState earth) {
        super(player, bp);
        this.center = center;
        this.earth = earth;
    }

    @Override
    public String name() { return NAME; }

    /** The 19 blocks of a 3x3x3 cube without its corners, around the given center. */
    private List<BlockPos> shape(Vec3 c) {
        BlockPos mid = BlockPos.containing(c);
        List<BlockPos> out = new ArrayList<>();
        for (int x = -1; x <= 1; x++)
            for (int y = -1; y <= 1; y++)
                for (int z = -1; z <= 1; z++)
                    if (Math.abs(x) + Math.abs(y) + Math.abs(z) < 3) out.add(mid.offset(x, y, z));
        return out;
    }

    /** Draw the boulder at its center. Returns false if it doesn't fit there. */
    private boolean place() {
        List<BlockPos> next = shape(center);
        for (BlockPos p : next) {
            if (!placed.contains(p) && !level.getBlockState(p).canBeReplaced()) return false;
        }
        for (BlockPos p : placed) if (!next.contains(p)) TempBlocks.revert(level, p);
        placed.clear();
        for (BlockPos p : next) {
            if (TempBlocks.place(level, p, earth, Scaling.of("Duration", DURATION), player)) placed.add(p);
        }
        return !placed.isEmpty();
    }

    private void crumble() {
        for (BlockPos p : placed) TempBlocks.revert(level, p);
        placed.clear();
        Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), center, 50, 1.2, 0.15);
        Util.sound(level, center, SoundEvents.STONE_BREAK, 1.0f, 0.6f);
    }

    boolean isLookedAt() {
        Vec3 eye = player.getEyePosition();
        double d = eye.distanceTo(center);
        if (d > GRAB_RANGE) return false;
        return eye.add(player.getLookAngle().scale(d)).distanceTo(center) <= GRAB_DETECTION;
    }

    void shoot() {
        state = State.SHOT;
        shotOrigin = center;
        Vec3 target = Util.targetPoint(player, SHOOT_RANGE + 10);
        shotDir = target.subtract(center).normalize();
        Util.sound(level, center, SoundEvents.GENERIC_EXPLODE, 0.6f, 1.5f);
    }

    @Override
    public boolean tick() {
        if (elapsed() > Scaling.of("Duration", DURATION)) return false;
        switch (state) {
            case FLOATING -> { return true; }
            case GRABBED -> {
                if (!player.isShiftKeyDown() || !stillBound(NAME)) {
                    state = State.FLOATING;
                    return true;
                }
                Vec3 want = player.getEyePosition().add(player.getLookAngle().scale(CARRY_DISTANCE));
                Vec3 step = want.subtract(center);
                if (step.length() > 1.0) step = step.normalize();
                Vec3 old = center;
                center = center.add(step);
                if (!BlockPos.containing(old).equals(BlockPos.containing(center)) && !place()) center = old;
                return true;
            }
            case SHOT -> {
                for (double moved = 0; moved < SHOOT_SPEED; moved += 0.5) {
                    Vec3 old = center;
                    center = center.add(shotDir.scale(0.5));
                    if (center.distanceTo(shotOrigin) > SHOOT_RANGE) return false;
                    List<LivingEntity> hit = Util.livingAround(level, center, COLLISION_RADIUS - 0.5, player);
                    if (!hit.isEmpty()) {
                        for (LivingEntity e : hit) {
                            double d = e.getBoundingBox().getCenter().distanceTo(center);
                            float dmg = (float) Math.max(MIN_DAMAGE, MAX_DAMAGE * (1 - d / (COLLISION_RADIUS + 1)));
                            Util.damage(e, player, dmg);
                            Util.setVelocity(e, shotDir.scale(Scaling.of("Knockback", KNOCKBACK)).add(0, KNOCKUP, 0));
                        }
                        return false;
                    }
                    if (!BlockPos.containing(old).equals(BlockPos.containing(center)) && !place()) return false;
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public void onRemove() {
        crumble();
    }
}
