package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.PlacedBlock;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * AirLantern (Avatar Awakens utility, unlocks at level 8): hang a shimmering pocket of light in the air where you're
 * looking. No visible block, just light and a faint sparkle. Up to 8 at once (the oldest goes out), each lasting
 * 5 minutes. Range 15, cooldown 0.5 s.
 */
public class AirLantern extends Ability {
    public static final String NAME = "AirLantern";
    static final double RANGE = 15;
    static final long DURATION = PlacedBlock.FIVE_MINUTES;
    static final int MAX_LIGHTS = 8;
    static final long COOLDOWN = 500;

    public static class Def extends AirLantern {}

    public AirLantern() {
        super(NAME, Element.AIR, "Utility (light): hang an invisible, shimmering light in the air. Up to 8 at once; each lasts 5 minutes.",
                "Left click to place a light in front of the block you're looking at, or out in the open air.");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        var level = player.serverLevel();
        BlockPos pos = PlacedBlock.aimSpot(player, Scaling.of("Range", RANGE));
        BlockState light = PlacedBlock.lightFor(level, pos);
        if (light == null || !PlacedBlock.place(player, bp, NAME, pos, light, DURATION, MAX_LIGHTS, ParticleTypes.END_ROD, 0)) {
            player.displayClientMessage(Component.literal("There's no open air there for a light.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Util.particles(level, ParticleTypes.END_ROD, Vec3.atCenterOf(pos), 10, 0.2, 0.02);
        Util.sound(level, Vec3.atCenterOf(pos), SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.6f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
