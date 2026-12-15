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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * StormCall (Avatar Awakens, Lightning, unlocks at level 14): hold sneak to gather a storm (4 s, or 2 s while it's
 * raining on you), then release to call a lightning bolt down where you're looking (range 30). Everyone within
 * 3 blocks takes 5 hearts and is stunned for 1.5 s. The bolt starts no fires. Cooldown 20 s.
 */
public class StormCall extends ActiveAbility {
    public static final String NAME = "StormCall";
    static final double RANGE = 30;
    static final double RADIUS = 3;
    static final float DAMAGE = 10;
    static final long CHARGE_TIME = 4000;
    static final long RAIN_CHARGE_TIME = 2000;
    static final long COOLDOWN = 20_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.LIGHTNING, "Heavy area attack: call a bolt of lightning down from the sky onto your enemies. Charges twice as fast in the rain.",
                    "Hold sneak until sparks crackle around you (4 seconds, 2 in rain), then release sneak while looking at the spot.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, StormCall.class)) return;
            AbilityManager.start(new StormCall(player, bp));
        }
    }

    public StormCall(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!stillBound(NAME)) return false;
        boolean rain = level.isRainingAt(player.blockPosition().above());
        boolean charged = elapsed() >= Scaling.of("ChargeTime", rain ? RAIN_CHARGE_TIME : CHARGE_TIME);
        if (!player.isShiftKeyDown()) {
            if (charged) strike();
            return false;
        }
        Vec3 head = player.getEyePosition().add(0, 0.6, 0);
        if (charged) {
            Util.particles(level, ParticleTypes.ELECTRIC_SPARK, head, 5, 0.6, 0.1);
            if (ticks % 10 == 0) Util.sound(level, head, SoundEvents.BEEHIVE_WORK, 0.4f, 2.0f);
        } else if (ticks % 4 == 0) {
            Util.particles(level, ParticleTypes.CLOUD, head.add(0, 0.6, 0), 2, 0.4, 0.0);
        }
        return true;
    }

    private void strike() {
        Vec3 at = Util.targetPoint(player, Scaling.of("Range", RANGE));
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(at.x, at.y, at.z);
            bolt.setVisualOnly(true); // the look and sound only: no fire, no vanilla damage
            level.addFreshEntity(bolt);
        }
        double r = Scaling.of("Radius", RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r, 3, r),
                e -> e != player && e.isAlive() && !e.isSpectator() && e.position().distanceTo(at) <= r + 0.5)) {
            Util.damage(e, player, DAMAGE);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 127, false, false));
            e.addEffect(new MobEffectInstance(MobEffects.JUMP, 30, 128, false, false));
            Util.particles(level, ParticleTypes.ELECTRIC_SPARK, e.getBoundingBox().getCenter(), 15, 0.3, 0.1);
        }
        bp.addCooldown(NAME, COOLDOWN);
    }
}
