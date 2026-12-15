package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * CloudStep (Avatar Awakens utility, unlocks at level 9): tap sneak in midair to firm the air under your feet into
 * a small cloud (3x3) you can stand on. Clouds fade after 10 s. You get 3 steps, then you have to touch real ground
 * again before you can make more (standing on a cloud doesn't count). Cooldown 0.3 s between steps.
 */
public class CloudStep extends ActiveAbility {
    public static final String NAME = "CloudStep";
    static final int MAX_STEPS = 3;
    static final long DURATION = 10_000;
    static final long COOLDOWN = 300;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Utility (movement): firm the air under you into a cloud you can stand on. Chain up to 3 to cross gaps or climb, then touch the ground to recharge.",
                    "Jump or fall, then tap sneak in midair. Each cloud lasts 10 seconds.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            var level = player.serverLevel();
            if (player.onGround() || player.isInWater() || player.isPassenger()) {
                player.displayClientMessage(Component.literal("Use CloudStep in midair.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            CloudStep tracker = AbilityManager.get(player, CloudStep.class);
            if (tracker == null) {
                tracker = new CloudStep(player, bp);
                AbilityManager.start(tracker);
            }
            if (tracker.steps >= MAX_STEPS) {
                player.displayClientMessage(Component.literal("Touch the ground to make more clouds.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            int y = (int) Math.floor(player.getY() - 0.01) - 1;
            BlockPos centre = BlockPos.containing(player.getX(), y, player.getZ());
            int placed = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = centre.offset(dx, 0, dz);
                    if (level.getBlockState(p).isAir() && TempBlocks.place(level, p, Blocks.WHITE_STAINED_GLASS.defaultBlockState(), DURATION, player)) placed++;
                }
            }
            if (placed == 0) return;
            tracker.steps++;
            Vec3 v = player.getDeltaMovement();
            if (v.y < 0) Util.setVelocity(player, new Vec3(v.x, 0, v.z));
            player.resetFallDistance();
            Util.particles(level, ParticleTypes.CLOUD, Vec3.atCenterOf(centre).add(0, 0.5, 0), 25, 0.8, 0.02);
            Util.sound(level, player.position(), SoundEvents.WOOL_PLACE, 1.0f, 1.4f);
            bp.addCooldown(NAME, COOLDOWN);
            int left = MAX_STEPS - tracker.steps;
            player.displayClientMessage(Component.literal(left + " cloud step" + (left == 1 ? "" : "s") + " left").withStyle(ChatFormatting.WHITE), true);
        }
    }

    int steps;

    public CloudStep(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    /** Counts your steps until you're back on real (not cloud) ground. */
    @Override
    public boolean tick() {
        if (elapsed() > 60_000) return false;
        return !(ticks > 3 && (player.isInWater() || (player.onGround() && !TempBlocks.isTemp(level, player.getOnPos()))));
    }
}
