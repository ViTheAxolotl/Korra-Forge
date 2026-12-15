package com.avatarawakens.korraforge.ability.water.plant;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;

/**
 * BrambleField (Avatar Awakens, Plant, unlocks at level 15): tap sneak while standing on grass or dirt to sprout
 * thorny bushes on the ground around you (radius 4) for 10 s. Anyone walking through them is slowed and pricked.
 * Your own brambles don't hurt you. The bushes give no berries and vanish on their own. Cooldown 15 s.
 */
public class BrambleField extends ActiveAbility {
    public static final String NAME = "BrambleField";
    static final double RADIUS = 4;
    static final long DURATION = 10_000;
    static final long COOLDOWN = 15_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.PLANT, "Area control: sprout thorny bushes all around you that slow and prick anyone who walks through them.",
                    "Stand on grass or dirt and tap sneak. The brambles last 10 seconds and don't hurt you.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            var level = player.serverLevel();
            if (!PlantUtil.isSoil(level.getBlockState(player.getOnPos()))) {
                player.displayClientMessage(Component.literal("Stand on grass or dirt to grow brambles.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            BrambleField field = new BrambleField(player, bp);
            if (field.grow(Scaling.of("Radius", RADIUS)) == 0) {
                player.displayClientMessage(Component.literal("There's no open ground here for brambles.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(field);
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(level, player.position(), SoundEvents.SWEET_BERRY_BUSH_PLACE, 1.0f, 0.7f);
        }
    }

    public BrambleField(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    int grow(double radius) {
        int r = (int) Math.ceil(radius);
        BlockPos c = player.blockPosition();
        BlockState bush = Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 1);
        int grown = 0;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -2, -r), c.offset(r, 2, r))) {
            double dx = p.getX() + 0.5 - player.getX(), dz = p.getZ() + 0.5 - player.getZ();
            double d2 = dx * dx + dz * dz;
            if (d2 > radius * radius || d2 < 2.25) continue; // keep the space right around you clear
            if (level.random.nextFloat() > 0.6f) continue;
            BlockState here = level.getBlockState(p);
            if (!(here.isAir() || (here.canBeReplaced() && level.getFluidState(p).isEmpty()))) continue;
            if (!PlantUtil.isSoil(level.getBlockState(p.below())) || TempBlocks.isTemp(level, p)) continue;
            if (TempBlocks.place(level, p.immutable(), bush, DURATION, player)) {
                grown++;
                Util.particles(level, ParticleTypes.COMPOSTER, Vec3.atCenterOf(p), 3, 0.3, 0.0);
            }
        }
        return grown;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        return elapsed() < DURATION;
    }

    /** Your own brambles don't prick you. */
    public static boolean protects(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return false;
        if (!event.getSource().is(DamageTypes.SWEET_BERRY_BUSH) || !AbilityManager.has(player, BrambleField.class)) return false;
        event.setCanceled(true);
        return true;
    }
}
