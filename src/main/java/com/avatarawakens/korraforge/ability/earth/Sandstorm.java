package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Sandstorm (Avatar Awakens, Sand, unlocks at level 16): hold sneak while standing on sand (or red sand, sandstone,
 * suspicious sand) to raise a whirling sandstorm around you (radius 4), for up to 5 s. Everyone in it is blinded and
 * takes half a heart every second. Cooldown 12 s after it ends.
 */
public class Sandstorm extends ActiveAbility {
    public static final String NAME = "Sandstorm";
    static final double RADIUS = 4;
    static final float DAMAGE = 1;
    static final long DURATION = 5000;
    static final long COOLDOWN = 12_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.SAND, "Area attack: whip the sand into a storm around you that blinds and grinds everyone caught in it.",
                    "Stand on sand and hold sneak, for up to 5 seconds.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Sandstorm.class)) return;
            BlockState sand = sandUnder(player);
            if (sand == null) {
                player.displayClientMessage(Component.literal("Stand on sand to raise a sandstorm.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new Sandstorm(player, bp, sand));
            Util.sound(player.serverLevel(), player.position(), SoundEvents.SAND_BREAK, 1.0f, 0.5f);
        }
    }

    static BlockState sandUnder(ServerPlayer player) {
        BlockState s = Util.earthUnder(player.serverLevel(), player);
        return s != null && (s.is(BlockTags.SAND) || s.is(net.minecraftforge.common.Tags.Blocks.SAND) || s.is(net.minecraftforge.common.Tags.Blocks.SANDSTONE)) ? s : null;
    }

    private final BlockState sand;

    public Sandstorm(ServerPlayer player, BendingPlayer bp, BlockState sand) {
        super(player, bp);
        this.sand = sand;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME) || elapsed() > Scaling.of("Duration", DURATION)) return false;
        double radius = Scaling.of("Radius", RADIUS);
        var dust = new BlockParticleOption(ParticleTypes.BLOCK, sand);
        for (int i = 0; i < 14; i++) {
            double a = ticks * 0.4 + i * Math.PI / 7;
            double r = 0.8 + (i % 4) * (radius - 0.8) / 3;
            Vec3 p = player.position().add(Math.cos(a) * r, (i % 5) * 0.5, Math.sin(a) * r);
            Util.particles(level, dust, p, 2, 0.1, 0.0);
        }
        if (ticks % 20 == 0) {
            for (LivingEntity e : Util.livingAround(level, player.position().add(0, 1, 0), radius, player)) {
                e.invulnerableTime = 0;
                Util.damage(e, player, DAMAGE);
                e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
            }
            Util.sound(level, player.position(), SoundEvents.SAND_FALL, 1.0f, 0.6f);
        }
        return true;
    }

    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
    }
}
