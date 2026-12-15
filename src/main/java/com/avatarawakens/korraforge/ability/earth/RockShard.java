package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Shot;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * RockShard (Avatar Awakens original, level 1 starter): kick a small stone up from the earth under your feet and flick
 * it where you're looking. No block to select. Range 15, damage 1.5 hearts, cooldown 0.7 s. Aims at whoever is under
 * your crosshair. Nothing is taken out of the ground.
 */
public class RockShard extends Ability {
    public static final String NAME = "RockShard";
    static final double RANGE = 15;
    static final double SPEED = 40;
    static final float DAMAGE = 3;
    static final double KNOCKBACK = 0.3;
    static final long COOLDOWN = 700;

    public static class Def extends RockShard {}

    public RockShard() {
        super(NAME, Element.EARTH, "Starter attack: kick a small stone up from under your feet and flick it at an enemy. Fast and easy, no block to select.",
                "Stand on earth and left click. The stone flies where you're looking, or straight at whoever is under your crosshair.");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        BlockState ground = Util.earthUnder(player.serverLevel(), player);
        if (ground == null) {
            player.displayClientMessage(Component.literal("Stand on earth to kick up a stone.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Vec3 from = player.position().add(0, 1.2, 0).add(player.getLookAngle().scale(0.6));
        double range = Scaling.of("Range", RANGE);
        AbilityManager.start(new Shot(player, bp, NAME, from, Shot.aim(player, from, range), Scaling.of("Speed", SPEED) / 20.0,
                range, DAMAGE, 0.7, KNOCKBACK, new BlockParticleOption(ParticleTypes.BLOCK, ground), 3));
        Util.particles(player.serverLevel(), new BlockParticleOption(ParticleTypes.BLOCK, ground), player.position(), 8, 0.3, 0.1);
        Util.sound(player.serverLevel(), player.position(), SoundEvents.STONE_HIT, 1.0f, 1.2f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
