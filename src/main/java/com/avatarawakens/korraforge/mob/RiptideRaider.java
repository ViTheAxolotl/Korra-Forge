package com.avatarawakens.korraforge.mob;

import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Riptide Raider: a rogue waterbender of the beaches and rivers. Heals in water and swims fast; carries a water pouch,
 * so it can bend anywhere. WaterLash, WaterManipulation, Undertow, FrostDagger.
 */
public class RiptideRaider extends BenderMob {
    public RiptideRaider(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 32).add(Attributes.ARMOR, 3)
                .add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void addMoves() {
        // WaterLash: a short whip that knocks you back.
        addMove("WaterLash", 0, 6, 800, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.5, 6 * rankRange(), 3, 0.6, 0.6, ParticleTypes.SPLASH, 6));
            playBendingSound(from, SoundEvents.PLAYER_SPLASH, 0.6f, 1.4f);
        });
        // WaterManipulation: a long-range water shot.
        addMove("WaterManipulation", 5, 25, 1000, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.2, 25 * rankRange(), 3, 0.5, 0.3, ParticleTypes.SPLASH, 8));
            playBendingSound(from, SoundEvents.GENERIC_SPLASH, 0.7f, 1.2f);
        });
        // Undertow: drags you toward it (and into the water).
        addMove("Undertow", 3, 12, 8000, t -> {
            Vec3 pull = position().subtract(t.position());
            Vec3 dir = pull.lengthSqr() < 1.0e-4 ? Vec3.ZERO : pull.normalize();
            hitWithBending(t, 4);
            Util.setVelocity(t, dir.scale(1.1 * rankRange()).add(0, 0.25, 0));
            ServerLevel sl = (ServerLevel) level();
            for (double s = 0; s < t.distanceTo(this); s += 0.7) {
                Util.particles(sl, ParticleTypes.BUBBLE_POP, t.position().add(dir.scale(s)).add(0, 0.5, 0), 2, 0.2, 0.0);
            }
            playBendingSound(t.position(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1.0f, 1.0f);
        });
        // FrostDagger: three ice daggers that slow you.
        addMove("FrostDagger", 4, 20, 10_000, t -> {
            for (int i = 0; i < 3; i++) {
                addSpell(new MobSpell.Later(this, i * 6 + 1, () -> {
                    Vec3 from = hands();
                    addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.4, 20 * rankRange(), 3, 0.4, 0.1, ParticleTypes.SNOWFLAKE, 3)
                            .onHit(e -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1))));
                    playBendingSound(from, SoundEvents.GLASS_HIT, 0.6f, 1.6f);
                }));
            }
        });
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // Heals 1 heart every 2 s while standing in water.
        if (!level().isClientSide && isInWater() && tickCount % 40 == 0 && getHealth() < getMaxHealth()) heal(2);
    }

    /** A strong swimmer. */
    @Override
    protected float getWaterSlowDown() {
        return 0.96f;
    }

    @Override
    protected ParticleOptions castParticle() { return ParticleTypes.SPLASH; }

    @Override
    protected SoundEvent castSound() { return SoundEvents.WATER_AMBIENT; }

    @Override
    protected double keepMin() { return 5; }

    @Override
    protected double keepMax() { return 14; }

    @Override
    protected EntityType<? extends net.minecraft.world.entity.Mob> companionMount() {
        return com.avatarawakens.korraforge.mount.MountRegistry.TUNDRA_HOUND.get();
    }

    @Override
    protected Item essence() { return MobRegistry.WATER_ESSENCE.get(); }

    @Override
    protected void dropExtras() {
        dropSome(Items.PRISMARINE_SHARD, 0, 2);
        dropSome(Items.COD, 0, 1);
    }
}
