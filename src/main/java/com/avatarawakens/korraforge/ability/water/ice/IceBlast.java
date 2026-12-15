package com.avatarawakens.korraforge.ability.water.ice;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Shoot a chunk of ice. Ported from ProjectKorra's IceBlast: select range 20, range 20, damage 3,
 * collision radius 1, one block every 20 ms, cooldown 1.5 s, slows the target (once every 5 s).
 * Like ProjectKorra, it only works on ice, not snow or water.
 */
public final class IceBlast {
    public static final String NAME = "IceBlast";
    static final IceProjectile.Stats STATS = new IceProjectile.Stats(NAME, 20, 20, 7, 1.0, 2.5, 1, 70, 5000);
    static final long COOLDOWN = 3000;

    private IceBlast() {}

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.ICE, "Your hardest single hit: break off a chunk of ice and hurl it at an enemy, slowing them. Needs ice and has a longer cooldown.",
                    "Tap sneak while looking at ice to select it, then left click to shoot it where you're looking.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            BlockHitResult hit = Util.clip(player, STATS.selectRange, ClipContext.Fluid.NONE);
            BlockPos pos = hit.getType() == HitResult.Type.MISS ? null : hit.getBlockPos();
            if (pos == null || !IceUtil.isIce(player.serverLevel().getBlockState(pos))) {
                player.displayClientMessage(Component.literal("Look at ice to select it.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            for (IceProjectile old : AbilityManager.getAll(player, IceProjectile.class)) {
                if (!old.isLaunched() && old.name().equals(NAME)) AbilityManager.remove(old);
            }
            AbilityManager.start(new IceProjectile(player, bp, STATS, pos.immutable()));
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            for (IceProjectile p : AbilityManager.getAll(player, IceProjectile.class)) {
                if (!p.isLaunched() && p.name().equals(NAME)) {
                    p.launch();
                    bp.addCooldown(NAME, COOLDOWN);
                    return;
                }
            }
        }
    }
}
