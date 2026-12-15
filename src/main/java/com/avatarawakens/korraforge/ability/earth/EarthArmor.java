package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Wrap yourself in earth. Ported from ProjectKorra's EarthArmor: select range 10, 4 gold hearts,
 * lasts up to 17.5 s, cooldown 7.5 s. PK swaps in earth armor pieces; this version gives the gold hearts
 * (absorption) plus Resistance I so nobody's real armor is ever touched.
 */
public class EarthArmor extends ActiveAbility {
    public static final String NAME = "EarthArmor";
    static final double SELECT_RANGE = 10;
    static final float GOLD_HEARTS = 4;
    static final long MAX_DURATION = 17_500;
    static final long COOLDOWN = 7500;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Defense: pull earth onto your body as armor that soaks up damage.",
                    "Tap sneak while looking at earth to pull it onto yourself as armor.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, EarthArmor.class)) return;
            BlockHitResult hit = Util.clip(player, SELECT_RANGE, ClipContext.Fluid.NONE);
            if (hit.getType() == HitResult.Type.MISS) return;
            BlockPos pos = hit.getBlockPos();
            BlockState state = player.serverLevel().getBlockState(pos);
            if (!Util.isEarth(state)) return;
            AbilityManager.start(new EarthArmor(player, bp, pos, state));
        }
    }

    private final BlockState earth;
    private Vec3 location;
    private boolean armored;
    private long armorStart;

    public EarthArmor(ServerPlayer player, BendingPlayer bp, BlockPos source, BlockState earth) {
        super(player, bp);
        this.earth = earth;
        this.location = Vec3.atCenterOf(source);
        TempBlocks.place(level, source, Blocks.AIR.defaultBlockState(), 30_000, player);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!armored) {
            // The earth flies to you.
            Vec3 to = player.position().add(0, 1, 0).subtract(location);
            if (to.length() < 1.0) {
                armored = true;
                armorStart = System.currentTimeMillis();
                player.setAbsorptionAmount(Math.max(player.getAbsorptionAmount(), GOLD_HEARTS * 2));
                Util.sound(level, player.position(), SoundEvents.STONE_PLACE, 1.0f, 0.8f);
                return true;
            }
            location = location.add(to.normalize().scale(Math.min(1.0, to.length())));
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), location, 10, 0.3, 0.05);
            return elapsed() < 5000;
        }
        if (System.currentTimeMillis() - armorStart > MAX_DURATION || player.getAbsorptionAmount() <= 0) return false;
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 30, 0, false, false));
        if (ticks % 10 == 0) {
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), player.position().add(0, 1, 0), 4, 0.3, 0.0);
        }
        return true;
    }

    @Override
    public void onRemove() {
        if (armored) {
            player.setAbsorptionAmount(0);
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), player.position().add(0, 1, 0), 20, 0.4, 0.1);
        }
        bp.addCooldown(NAME, COOLDOWN);
    }
}
