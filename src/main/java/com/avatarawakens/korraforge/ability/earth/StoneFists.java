package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * StoneFists (Avatar Awakens original): tap sneak while standing on earth to coat your fists in rock for 15 s.
 * Punching with StoneFists selected deals 1.5 extra hearts with heavy knockback, but you swing a little slower
 * (Mining Fatigue I). Cooldown 20 s from when you form them.
 */
public class StoneFists extends ActiveAbility {
    public static final String NAME = "StoneFists";
    static final float DAMAGE = 3;
    static final double KNOCKBACK = 1.0;
    static final long DURATION = 15_000;
    static final long COOLDOWN = 20_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Close range: coat your fists in rock so your punches hit much harder and knock enemies back, at the cost of swinging a little slower.",
                    "Stand on earth and tap sneak to form them. Punch with StoneFists selected. They last 15 seconds.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, StoneFists.class)) return;
            BlockState ground = Util.earthUnder(player.serverLevel(), player);
            if (ground == null) {
                player.displayClientMessage(Component.literal("Stand on earth to coat your fists in rock.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new StoneFists(player, bp, ground));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.STONE_PLACE, 1.0f, 0.6f);
        }

        @Override
        public void onHitEntity(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
            StoneFists s = AbilityManager.get(player, StoneFists.class);
            if (s != null) s.punch(target);
        }
    }

    private final BlockState stone;

    public StoneFists(ServerPlayer player, BendingPlayer bp, BlockState stone) {
        super(player, bp);
        this.stone = stone;
    }

    @Override
    public String name() { return NAME; }

    void punch(LivingEntity target) {
        target.invulnerableTime = 0;
        Util.damage(target, player, DAMAGE);
        Vec3 d = target.position().subtract(player.position());
        d = new Vec3(d.x, 0, d.z);
        if (d.lengthSqr() > 1.0e-4) Util.setVelocity(target, d.normalize().scale(Scaling.of("Knockback", KNOCKBACK)).add(0, 0.3, 0));
        Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, stone), target.getBoundingBox().getCenter(), 12, 0.3, 0.1);
        Util.sound(level, target.position(), SoundEvents.STONE_BREAK, 1.0f, 0.8f);
    }

    @Override
    public boolean tick() {
        if (elapsed() > Scaling.of("Duration", DURATION)) return false;
        if (ticks % 20 == 0) player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 30, 0, true, false));
        if (ticks % 6 == 0) {
            Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0, -0.5, 0);
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, stone), hand, 2, 0.1, 0.0);
        }
        return true;
    }

    @Override
    public void onRemove() {
        player.removeEffect(MobEffects.DIG_SLOWDOWN);
    }
}
