package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingAttackEvent;

/**
 * StaticCharge (Avatar Awakens, Lightning, unlocks at level 15): tap sneak to charge your body with static for 8 s.
 * Anyone who hits you in melee is shocked for 2 hearts and briefly stunned, and your own punches (with anything in
 * hand) add 1 heart of shock. Cooldown 15 s.
 */
public class StaticCharge extends ActiveAbility {
    public static final String NAME = "StaticCharge";
    static final long DURATION = 8000;
    static final float DAMAGE = 4;
    static final float PUNCH_DAMAGE = 2;
    static final long COOLDOWN = 15_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.LIGHTNING, "Defence: charge yourself with static so anyone who hits you gets shocked, and your punches crackle with extra damage.",
                    "Tap sneak. The charge lasts 8 seconds.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, StaticCharge.class)) return;
            AbilityManager.start(new StaticCharge(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.BEEHIVE_WORK, 0.8f, 2.0f);
        }
    }

    public StaticCharge(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > Scaling.of("Duration", DURATION)) return false;
        if (ticks % 3 == 0) Util.particles(level, ParticleTypes.ELECTRIC_SPARK, player.position().add(0, 1, 0), 3, 0.4, 0.05);
        return true;
    }

    private static void shock(ServerPlayer source, LivingEntity target, float amount) {
        target.invulnerableTime = 0;
        Util.damage(target, source, amount);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 127, false, false));
        Util.particles(source.serverLevel(), ParticleTypes.ELECTRIC_SPARK, target.getBoundingBox().getCenter(), 12, 0.3, 0.1);
        Util.sound(source.serverLevel(), target.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 0.3f, 2.0f);
    }

    /** A charged player was hit in melee: shock the attacker. */
    public static void onAttacked(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !AbilityManager.has(player, StaticCharge.class)) return;
        var src = event.getSource();
        if (src.getDirectEntity() instanceof LivingEntity attacker && attacker == src.getEntity() && attacker != player && attacker.isAlive()) {
            shock(player, attacker, DAMAGE);
        }
    }

    /** A charged player punched something: add a jolt. */
    public static void onPunch(ServerPlayer player, LivingEntity target) {
        if (AbilityManager.has(player, StaticCharge.class)) shock(player, target, PUNCH_DAMAGE);
    }
}
