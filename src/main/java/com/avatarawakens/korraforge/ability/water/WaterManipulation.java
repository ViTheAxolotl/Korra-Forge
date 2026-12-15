package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.FakeBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Pull water from a source and fling it. Ported from ProjectKorra's WaterManipulation:
 * select range 16, range 25, speed 35, damage 3, knockback 0.3, collision radius 1, cooldown 1 s.
 */
public class WaterManipulation extends ActiveAbility {
    public static final String NAME = "WaterManipulation";
    static final double SELECT_RANGE = 16;
    static final double RANGE = 25;
    static final double SPEED = 35;
    static final float DAMAGE = 3;
    static final double KNOCKBACK = 0.3;
    static final double COLLISION_RADIUS = 1.0;
    static final long COOLDOWN = 1000;
    static final long SELECT_TIMEOUT = 15_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, "Your quick, reliable shot: draw water from a source (or a bottle) and whip it at a target. Short cooldown, steady damage.",
                    "Tap sneak while looking at water to select it, then left click to send the water where you're looking. With no water selected, left click pours it from a water bottle; the water comes back to refill your empty bottle.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            BlockHitResult hit = Util.clip(player, SELECT_RANGE, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() == HitResult.Type.MISS) return;
            BlockPos pos = hit.getBlockPos();
            if (!Util.isWaterSource(player.serverLevel(), pos)) return;
            for (WaterManipulation old : AbilityManager.getAll(player, WaterManipulation.class)) if (!old.launched) AbilityManager.remove(old);
            AbilityManager.start(new WaterManipulation(player, bp, pos));
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            WaterManipulation selected = null;
            for (WaterManipulation c : AbilityManager.getAll(player, WaterManipulation.class)) if (!c.launched) selected = c;
            if (selected == null) {
                // Bottlebending: no water selected, so pour it from a water bottle instead.
                BlockPos spot = WaterUtil.bottleSpot(player);
                if (spot == null || !WaterUtil.useWaterBottle(player)) return;
                selected = new WaterManipulation(player, bp, null);
                selected.bottleSpot = spot;
                AbilityManager.start(selected);
            }
            selected.launch();
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    private final BlockPos source;
    private boolean launched;
    private Vec3 location;
    private Vec3 direction;
    private BlockPos lastWater;
    private BlockPos bottleSpot;
    private Vec3 origin;

    public WaterManipulation(ServerPlayer player, BendingPlayer bp, BlockPos source) {
        super(player, bp);
        this.source = source;
    }

    @Override
    public String name() { return NAME; }

    void launch() {
        launched = true;
        location = source != null ? Vec3.atCenterOf(source).add(0, 1, 0) : Vec3.atCenterOf(bottleSpot);
        origin = location;
        Vec3 target = Util.targetPoint(player, Scaling.of("Range", RANGE));
        direction = target.subtract(location).normalize();
        Util.sound(level, location, SoundEvents.PLAYER_SPLASH, 0.6f, 1.2f);
    }

    @Override
    public boolean tick() {
        if (!launched) {
            if (elapsed() > SELECT_TIMEOUT || !Util.isWaterSource(level, source)) return false;
            if (player.position().distanceToSqr(Vec3.atCenterOf(source)) > (SELECT_RANGE + 4) * (SELECT_RANGE + 4)) return false;
            if (ticks % 4 == 0) Util.particles(level, ParticleTypes.SPLASH, Vec3.atCenterOf(source).add(0, 0.6, 0), 8, 0.3, 0.0);
            return true;
        }

        double step = Scaling.of("Speed", SPEED) / 20.0;
        for (double moved = 0; moved < step; moved += 0.5) {
            location = location.add(direction.scale(0.5));
            if (location.distanceToSqr(origin) > Scaling.of("Range", RANGE) * Scaling.of("Range", RANGE)) return false;
            BlockPos pos = BlockPos.containing(location);
            var state = level.getBlockState(pos);
            if (!state.isAir() && !Util.isWaterSource(level, pos)) {
                if (Util.isSolid(level, pos) || !state.canBeReplaced()) {
                    splash();
                    return false;
                }
            }
            List<LivingEntity> hit = Util.livingAround(level, location, COLLISION_RADIUS - 0.5, player);
            if (!hit.isEmpty()) {
                LivingEntity target = hit.get(0);
                Util.damage(target, player, DAMAGE);
                target.push(direction.x * Scaling.of("Knockback", KNOCKBACK), 0.15, direction.z * Scaling.of("Knockback", KNOCKBACK));
                target.hurtMarked = true;
                target.clearFire();
                splash();
                return false;
            }
        }
        // Show the water as a moving block that is cleared again on the next step.
        BlockPos head = BlockPos.containing(location);
        if (!head.equals(lastWater)) {
            if (lastWater != null) FakeBlocks.hide(level, lastWater);
            lastWater = WaterUtil.showWater(level, head, 250, player) ? head : null;
        }
        Util.particles(level, ParticleTypes.SPLASH, location, 6, 0.2, 0.0);
        Util.particles(level, ParticleTypes.BUBBLE, location, 2, 0.2, 0.0);
        return true;
    }

    private void splash() {
        Util.particles(level, ParticleTypes.SPLASH, location, 30, 0.5, 0.1);
        Util.sound(level, location, SoundEvents.GENERIC_SPLASH, 0.8f, 1.0f);
    }

    @Override
    public void onRemove() {
        if (lastWater != null) FakeBlocks.hide(level, lastWater);
        if (launched) WaterReturn.start(player, bp, location);
    }
}
