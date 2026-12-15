package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.FakeBlocks;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Rip a chunk of earth out of the ground, hold it in front of you, and throw it. Based on ProjectKorra's EarthBlast
 * (select range 10, range 30, speed 35, push, collision radius 1.5), reworked for Avatar Awakens:
 * the block rises out of the ground and floats in front of you, following your aim, until you throw it, so it
 * never smashes into the ground it came from. If someone is under your crosshair when you throw, it flies straight
 * at them. Damage 3 hearts, cooldown 1.5 s.
 */
public class EarthBlast extends ActiveAbility {
    public static final String NAME = "EarthBlast";
    static final double SELECT_RANGE = 10;
    static final double RANGE = 30;
    static final double SPEED = 35;
    static final float DAMAGE = 6;
    static final double PUSH = 0.6;
    static final double COLLISION_RADIUS = 1.5;
    static final long COOLDOWN = 1500;
    /** How long you can hold the block before it crumbles. */
    static final long HOLD_TIME = 15_000;
    static final long SOURCE_REVERT = 30_000;
    /** How far in front of your eyes the block floats. */
    static final double HOLD_DISTANCE = 3;
    /** Blocks per tick the block moves while rising and following your aim. */
    static final double FOLLOW_SPEED = 1.0;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Earthbending's main shot: rip a block of earth out of the ground, hold it floating in front of you, and hurl it. Hits harder than water or air, but slower.",
                    "Tap sneak while looking at earth: the block rises and floats in front of you, following your aim. Left click to throw it. If someone is under your crosshair, it flies straight at them.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            BlockHitResult hit = Util.clip(player, SELECT_RANGE, ClipContext.Fluid.NONE);
            if (hit.getType() == HitResult.Type.MISS) return;
            BlockPos pos = hit.getBlockPos();
            BlockState state = player.serverLevel().getBlockState(pos);
            if (!Util.isEarth(state) || TempBlocks.isTemp(player.serverLevel(), pos)) return;
            // Only one block in your hands at a time: a new one replaces the old.
            for (EarthBlast old : AbilityManager.getAll(player, EarthBlast.class)) if (!old.launched) AbilityManager.remove(old);
            if (!TempBlocks.place(player.serverLevel(), pos, Blocks.AIR.defaultBlockState(), SOURCE_REVERT, player)) return;
            AbilityManager.start(new EarthBlast(player, bp, pos, state));
            Util.sound(player.serverLevel(), Vec3.atCenterOf(pos), SoundEvents.STONE_BREAK, 1.0f, 0.7f);
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            EarthBlast held = null;
            for (EarthBlast c : AbilityManager.getAll(player, EarthBlast.class)) if (!c.launched) held = c;
            if (held == null) return;
            held.launch();
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    private final BlockState earth;
    private boolean launched;
    private Vec3 location;
    private Vec3 origin;
    private Vec3 direction;
    private BlockPos shown;

    public EarthBlast(ServerPlayer player, BendingPlayer bp, BlockPos source, BlockState earth) {
        super(player, bp);
        this.earth = earth;
        this.location = Vec3.atCenterOf(source);
    }

    @Override
    public String name() { return NAME; }

    void launch() {
        launched = true;
        origin = location;
        double range = Scaling.of("Range", RANGE);
        // Aim assist: if someone is under the crosshair, throw it right at them.
        LivingEntity target = Util.targetEntity(player, range);
        Vec3 aim = target != null ? target.getBoundingBox().getCenter() : Util.targetPoint(player, range);
        direction = aim.subtract(location);
        if (direction.lengthSqr() < 1.0e-4) direction = player.getLookAngle();
        direction = direction.normalize();
        Util.sound(level, location, SoundEvents.STONE_BREAK, 1.0f, 1.0f);
    }

    /** Where the block floats while you hold it: in front of your eyes, pulled back if that spot is inside a wall. */
    private Vec3 holdPoint() {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (double d = HOLD_DISTANCE; d >= 1.5; d -= 0.5) {
            Vec3 p = eye.add(look.scale(d));
            if (!Util.isSolid(level, BlockPos.containing(p))) return p;
        }
        return eye.add(look.scale(1.5));
    }

    @Override
    public boolean tick() {
        if (!launched) {
            if (elapsed() > HOLD_TIME || !stillBound(NAME)) return false;
            Vec3 want = holdPoint();
            Vec3 d = want.subtract(location);
            location = d.length() <= FOLLOW_SPEED ? want : location.add(d.normalize().scale(FOLLOW_SPEED));
            draw();
            if (ticks % 5 == 0) Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), location, 3, 0.3, 0.0);
            return true;
        }
        for (double moved = 0; moved < Scaling.of("Speed", SPEED) / 20.0; moved += 0.5) {
            location = location.add(direction.scale(0.5));
            double range = Scaling.of("Range", RANGE);
            if (location.distanceToSqr(origin) > range * range) {
                crumble();
                return false;
            }
            BlockPos pos = BlockPos.containing(location);
            if (Util.isSolid(level, pos)) {
                crumble();
                return false;
            }
            List<LivingEntity> hit = Util.livingAround(level, location, COLLISION_RADIUS - 0.5, player);
            if (!hit.isEmpty()) {
                LivingEntity target = hit.get(0);
                Util.damage(target, player, DAMAGE);
                Util.setVelocity(target, target.getDeltaMovement().add(direction.scale(Scaling.of("Knockback", PUSH))).add(0, 0.2, 0));
                crumble();
                Util.sound(level, location, SoundEvents.STONE_BREAK, 1.0f, 1.0f);
                return false;
            }
        }
        draw();
        return true;
    }

    /** Show the block where it is (only to players' eyes: it's never a real block, so it can't be mined or get stuck). */
    private void draw() {
        BlockPos head = BlockPos.containing(location);
        if (head.equals(shown)) {
            FakeBlocks.show(level, head, earth, 300); // keep it up while it hovers in place
            return;
        }
        if (shown != null) FakeBlocks.hide(level, shown);
        shown = null;
        if (level.getBlockState(head).isAir()) {
            FakeBlocks.show(level, head, earth, 300);
            shown = head;
        }
    }

    private void crumble() {
        Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), location, 20, 0.4, 0.1);
    }

    @Override
    public void onRemove() {
        if (shown != null) FakeBlocks.hide(level, shown);
        if (!launched) crumble();
    }
}
