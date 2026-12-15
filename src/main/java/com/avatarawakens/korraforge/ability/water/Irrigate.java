package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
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
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Irrigate (Avatar Awakens utility, unlocks at level 11): works like a watering can. Hold sneak and aim at the
 * ground: a rain of water pours on a small patch where you look (radius 2, up to 6 blocks away). Farmland under it is
 * kept soaked, and every crop in the patch grows steadily while the water falls, so you water a field row by row.
 * Needs water access. Pours for up to 20 seconds at a time, then a short rest.
 */
public class Irrigate extends Ability {
    public static final String NAME = "Irrigate";
    static final double RADIUS = 2;
    static final double RANGE = 6;
    static final long DURATION = 20_000;
    static final long COOLDOWN = 5_000;
    /** Every this many ticks each crop in the patch gets a growth tick, like a burst of random ticks. */
    static final int GROW_EVERY = 5;

    public static class Def extends Irrigate {}

    public Irrigate() {
        super(NAME, Element.WATER, "Utility (farming): like a watering can. Hold sneak and aim at your field: water pours where you look, soaking the farmland and making the crops under it grow.",
                "Hold sneak and aim at the ground within 6 blocks. Sweep across your field to water it. Needs water nearby, rain, or a water bottle.");
    }

    @Override
    public void onSneak(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Watering.class)) return;
        if (!WaterUtil.hasWaterAccess(player, 8)) {
            player.displayClientMessage(Component.literal("You need water nearby, rain, or a water bottle.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        AbilityManager.start(new Watering(player, bp));
    }

    /** The held pour. */
    public static class Watering extends ActiveAbility {
        private final int maxTicks;
        private int grown;

        public Watering(ServerPlayer player, BendingPlayer bp) {
            super(player, bp);
            this.maxTicks = (int) (Math.min(Scaling.of("Duration", DURATION), DURATION * 3) / 50);
        }

        @Override
        public String name() { return NAME; }

        @Override
        public boolean tick() {
            if (!player.isShiftKeyDown() || !stillBound(NAME) || ticks >= maxTicks) return false;
            Vec3 aim = Util.targetPoint(player, Scaling.of("Range", RANGE));
            int r = (int) Math.round(Scaling.of("Radius", RADIUS));
            BlockPos centre = BlockPos.containing(aim);

            // The falling water: a spout from your hands to the patch, then rain on the patch.
            Vec3 from = player.getEyePosition().add(player.getLookAngle().scale(0.8)).add(0, -0.4, 0);
            Vec3 to = aim.add(0, 1.2, 0);
            for (int i = 0; i < 4; i++) {
                double t = (ticks * 0.15 + i * 0.25) % 1.0;
                Util.particles(level, ParticleTypes.FALLING_WATER, from.lerp(to, t), 1, 0.05, 0.0);
            }
            Util.particles(level, ParticleTypes.FALLING_WATER, aim.add(0, 1.4, 0), 6, r * 0.6, 0.0);
            Util.particles(level, ParticleTypes.SPLASH, aim.add(0, 0.2, 0), 4, r * 0.6, 0.05);
            if (ticks % 10 == 0) Util.sound(level, aim, SoundEvents.WEATHER_RAIN, 0.4f, 1.3f);

            if (ticks % GROW_EVERY != 0) return true;
            for (BlockPos p : BlockPos.betweenClosed(centre.offset(-r, -2, -r), centre.offset(r, 1, r))) {
                if (p.distToCenterSqr(aim.x, p.getY() + 0.5, aim.z) > (r + 0.5) * (r + 0.5)) continue;
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof FarmBlock) {
                    if (s.getValue(FarmBlock.MOISTURE) < 7) level.setBlock(p, s.setValue(FarmBlock.MOISTURE, 7), 2);
                    continue;
                }
                // Anything that grows on a random tick (wheat, carrots, stems, berries, cocoa, modded crops) is helped along.
                if (!s.isRandomlyTicking() || !isGrowing(s)) continue;
                BlockState before = s;
                s.randomTick(level, p.immutable(), level.random);
                if (level.getBlockState(p) != before) {
                    grown++;
                    Util.particles(level, ParticleTypes.HAPPY_VILLAGER, Vec3.atCenterOf(p), 2, 0.3, 0.0);
                }
            }
            return true;
        }

        /** Crops and the like, but not leaves, grass, fire or other things that also tick randomly. */
        private static boolean isGrowing(BlockState s) {
            var b = s.getBlock();
            return b instanceof net.minecraft.world.level.block.BonemealableBlock && !(b instanceof net.minecraft.world.level.block.GrassBlock)
                    && !(b instanceof net.minecraft.world.level.block.SaplingBlock) && !(b instanceof net.minecraft.world.level.block.MushroomBlock)
                    || b instanceof net.minecraft.world.level.block.CocoaBlock || b instanceof net.minecraft.world.level.block.SweetBerryBushBlock;
        }

        @Override
        public void onRemove() {
            if (grown > 0) {
                player.displayClientMessage(Component.literal("The crops drink it up.").withStyle(ChatFormatting.AQUA), true);
            }
            bp.addCooldown(NAME, COOLDOWN);
        }
    }
}
