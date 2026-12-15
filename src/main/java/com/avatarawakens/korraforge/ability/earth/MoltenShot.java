package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Shot;
import com.avatarawakens.korraforge.core.SubElement;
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
 * MoltenShot (Avatar Awakens, Lava, unlocks at level 16): standing on earth, left click to melt a little of it and
 * fling a ball of lava. 2.5 hearts and 4 s of burning; where it lands it leaves a small splash of lava for 3 s
 * (it doesn't spread). Range 20, cooldown 1.5 s.
 */
public class MoltenShot extends Ability {
    public static final String NAME = "MoltenShot";
    static final double RANGE = 20;
    static final double SPEED = 30;
    static final float DAMAGE = 5;
    static final long COOLDOWN = 1500;

    public static class Def extends MoltenShot {}

    public MoltenShot() {
        super(NAME, SubElement.LAVA, "Attack: fling a ball of molten rock that burns whoever it hits and splashes lava where it lands.",
                "Stand on earth and left click. Aims at whoever is under your crosshair.");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME) || player.isInWater()) return;
        var level = player.serverLevel();
        if (Util.earthUnder(level, player) == null) {
            player.displayClientMessage(Component.literal("Stand on earth to melt it into lava.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Vec3 from = player.getEyePosition().add(player.getLookAngle().scale(0.8)).add(0, -0.3, 0);
        double range = Scaling.of("Range", RANGE);
        Shot shot = new Shot(player, bp, NAME, from, Shot.aim(player, from, range), Scaling.of("Speed", SPEED) / 20.0, range, DAMAGE, 0.7, 0.2,
                ParticleTypes.LAVA, 1);
        shot.onHit(target -> com.avatarawakens.korraforge.core.Util.ignite(target, 4));
        shot.onEnd(() -> {
            Vec3 at = shot.location();
            Util.particles(level, ParticleTypes.LAVA, at, 8, 0.4, 0.0);
            Util.particles(level, ParticleTypes.FLAME, at, 10, 0.4, 0.05);
            BlockPos p = BlockPos.containing(at);
            for (int i = 0; i < 3 && !level.getBlockState(p).isAir(); i++) p = p.above();
            if (level.getBlockState(p).isAir() && Util.isSolid(level, p.below()) && !TempBlocks.isTemp(level, p)) {
                // Flag 2: no block updates, so the lava stays a puddle and doesn't flow.
                TempBlocks.place(level, p, Blocks.LAVA.defaultBlockState(), 3000, player, 2);
            }
            Util.sound(level, at, SoundEvents.LAVA_POP, 1.0f, 1.0f);
        });
        AbilityManager.start(shot);
        Util.sound(level, from, SoundEvents.BUCKET_FILL_LAVA, 0.8f, 1.2f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
