package com.avatarawakens.korraforge.ability.water;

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
 * Glowwater (Avatar Awakens utility, unlocks at level 8): stir glowing water into a softly shining orb and set it
 * where you're looking: in the air, or underwater. Needs water access (water nearby, rain, or a water bottle,
 * which isn't used up). Up to 8 at once, each lasting 5 minutes. Range 15, cooldown 0.5 s.
 */
public class Glowwater extends Ability {
    public static final String NAME = "Glowwater";
    static final double RANGE = 15;
    static final long DURATION = PlacedBlock.FIVE_MINUTES;
    static final int MAX_LIGHTS = 8;
    static final long COOLDOWN = 500;

    public static class Def extends Glowwater {}

    public Glowwater() {
        super(NAME, Element.WATER, "Utility (light): set a softly glowing orb of water as a light, in the air or underwater. Up to 8 at once; each lasts 5 minutes.",
                "Left click where you want the light. Needs water nearby, rain, or a water bottle (not used up).");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        if (!WaterUtil.hasWaterAccess(player, 8)) {
            player.displayClientMessage(Component.literal("You need water nearby, rain, or a water bottle.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        var level = player.serverLevel();
        BlockPos pos = PlacedBlock.aimSpot(player, Scaling.of("Range", RANGE));
        BlockState light = PlacedBlock.lightFor(level, pos);
        if (light == null || !PlacedBlock.place(player, bp, NAME, pos, light, DURATION, MAX_LIGHTS, ParticleTypes.GLOW, 0)) {
            player.displayClientMessage(Component.literal("There's no room there for a light.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Util.particles(level, ParticleTypes.GLOW, Vec3.atCenterOf(pos), 12, 0.25, 0.02);
        Util.particles(level, ParticleTypes.SPLASH, Vec3.atCenterOf(pos), 8, 0.25, 0.02);
        Util.sound(level, Vec3.atCenterOf(pos), SoundEvents.GLOW_INK_SAC_USE, 0.8f, 1.2f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
