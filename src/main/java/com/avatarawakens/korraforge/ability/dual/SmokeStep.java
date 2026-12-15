package com.avatarawakens.korraforge.ability.dual;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Smoke Step (Fire + Air, dual): left click to vanish in smoke and reappear where you are looking, up to 30 blocks
 * away. A wall in the way doesn't stop it: you come out right beside it. You stay invisible for 5 seconds afterward.
 * Cooldown 12 s.
 */
public final class SmokeStep {
    public static final String NAME = "SmokeStep";
    static final double RANGE = 30;
    static final long COOLDOWN = 12_000;
    /** Invisible for 5 seconds after the step (ticks). */
    static final int INVISIBLE_TICKS = 100;

    private SmokeStep() {}

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, Element.AIR, "Smoke (Fire + Air): vanish in smoke and step out where you are looking, up to 30 blocks away, invisible for 5 seconds.",
                    "Left click. Looking at a wall puts you right beside it. If there is no room to stand, it fails.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            ServerLevel level = player.serverLevel();
            double range = Scaling.of("Range", RANGE);
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();
            BlockHitResult hit = Util.clip(player, range, ClipContext.Fluid.NONE);
            // How far we can look before something solid: the whole way, or up to the wall.
            double reach = hit.getType() == HitResult.Type.MISS ? range : eye.distanceTo(hit.getLocation());
            Vec3 dest = null;
            // Walk back from the furthest point along the line of sight until there is room for a person to stand.
            for (double d = Math.max(0, reach - 0.4); d >= 1.0; d -= 0.25) {
                Vec3 p = eye.add(look.scale(d));
                Vec3 feet = findFeet(level, player, p);
                if (feet != null) {
                    dest = feet;
                    break;
                }
            }
            if (dest == null) {
                player.displayClientMessage(Component.literal("There's no room to step out there.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            Vec3 from = player.position();
            Util.particles(level, ParticleTypes.LARGE_SMOKE, from.add(0, 1, 0), 30, 0.4, 0.05);
            player.teleportTo(dest.x, dest.y, dest.z);
            player.resetFallDistance();
            Util.particles(level, ParticleTypes.LARGE_SMOKE, dest.add(0, 1, 0), 30, 0.4, 0.05);
            Util.sound(level, from, SoundEvents.FIRECHARGE_USE, 0.8f, 1.4f);
            Util.sound(level, dest, SoundEvents.FIRECHARGE_USE, 0.8f, 1.4f);
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, (int) Scaling.of("Duration", (long) INVISIBLE_TICKS), 0, false, false));
            bp.addCooldown(NAME, COOLDOWN);
        }

        /** Feet position for a person whose eyes would be at p (and nearby: up to a block lower), or null if it's all solid. */
        private static Vec3 findFeet(ServerLevel level, ServerPlayer player, Vec3 eyeAt) {
            for (double drop = 1.62; drop <= 2.62; drop += 0.5) {
                Vec3 feet = eyeAt.subtract(0, drop, 0);
                BlockPos fp = BlockPos.containing(feet);
                if (!level.getBlockState(fp).getCollisionShape(level, fp).isEmpty()) continue;
                BlockPos hp = fp.above();
                if (!level.getBlockState(hp).getCollisionShape(level, hp).isEmpty()) continue;
                if (!level.getFluidState(fp).isEmpty() && level.getFluidState(fp).is(net.minecraft.tags.FluidTags.LAVA)) continue;
                // Land on the middle of the block: no half-in-the-wall spots.
                Vec3 c = new Vec3(fp.getX() + 0.5, feet.y, fp.getZ() + 0.5);
                if (player.level().noCollision(player, player.getBoundingBox().move(c.subtract(player.position())))) return c;
            }
            return null;
        }
    }
}
