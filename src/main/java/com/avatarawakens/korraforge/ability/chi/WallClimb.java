package com.avatarawakens.korraforge.ability.chi;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Passives;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * WallClimb (Avatar Awakens utility, unlocks at level 10): face a wall and hold sneak to climb straight up it, for up
 * to 4 s. At the top you pull yourself over the edge. Cooldown 6 s after you stop.
 */
public class WallClimb extends ActiveAbility {
    public static final String NAME = "WallClimb";
    static final double SPEED = 0.28;
    static final long DURATION = 4000;
    static final long COOLDOWN = 6000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.CHI, "Utility (climbing): scale a wall with your bare hands, a few seconds at a time.",
                    "Face a wall and hold sneak. You climb for up to 4 seconds and pull yourself over the top.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, WallClimb.class)) return;
            if (!wallAhead(player)) {
                player.displayClientMessage(Component.literal("Face a wall to climb it.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new WallClimb(player, bp));
        }
    }

    static Vec3 flatLook(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        return flat.lengthSqr() < 1.0e-4 ? Vec3.ZERO : flat.normalize();
    }

    static boolean wallAhead(ServerPlayer player) {
        Vec3 ahead = player.position().add(flatLook(player).scale(0.7));
        var level = player.serverLevel();
        return Util.isSolid(level, BlockPos.containing(ahead.add(0, 0.2, 0))) || Util.isSolid(level, BlockPos.containing(ahead.add(0, 1.2, 0)));
    }

    public WallClimb(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME) || elapsed() > Scaling.of("Duration", DURATION)) return false;
        Vec3 flat = flatLook(player);
        if (!wallAhead(player)) {
            // Over the top: pull yourself onto the ledge.
            Util.setVelocity(player, flat.scale(0.35).add(0, 0.42, 0));
            return false;
        }
        Util.setVelocity(player, flat.scale(0.05).add(0, Scaling.of("Speed", SPEED), 0));
        player.resetFallDistance();
        if (ticks % 6 == 0) Util.sound(level, player.position(), SoundEvents.LADDER_STEP, 0.6f, 1.0f);
        return true;
    }

    @Override
    public void onRemove() {
        Passives.safeLanding(player, 2000);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
