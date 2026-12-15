package com.avatarawakens.korraforge.mob;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * Gale Drifter: a pacifist wind-walker of the peaks. It never attacks first; hit it (or one of its group) and it
 * fights back. No fall damage, dodges a quarter of arrows. GaleDarts, AirSwipe, AirBlast, Downdraft.
 */
public class GaleDrifter extends BenderMob {
    public GaleDrifter(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.ARMOR, 1)
                .add(Attributes.MOVEMENT_SPEED, 0.33).add(Attributes.ATTACK_DAMAGE, 2).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected boolean hostile() {
        return false;
    }

    @Override
    protected void addMoves() {
        // GaleDarts: three darts that slow you.
        addMove("GaleDarts", 3, 15, 4000, t -> {
            for (int i = 0; i < 3; i++) {
                addSpell(new MobSpell.Later(this, i * 4 + 1, () -> {
                    Vec3 from = hands();
                    addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.8, 15 * rankRange(), 2, 0.3, 0.1, ParticleTypes.CLOUD, 1)
                            .onHit(e -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0))));
                    playBendingSound(from, SoundEvents.PHANTOM_FLAP, 0.5f, 1.8f);
                }));
            }
        });
        // AirSwipe: a sweeping arc of air.
        addMove("AirSwipe", 2, 14, 1500, t -> {
            Vec3 from = hands();
            Vec3 dir = aimAt(t, from);
            Set<Entity> hit = new HashSet<>();
            for (int i = -2; i <= 2; i++) {
                addSpell(new MobSpell.Bolt(this, from, com.avatarawakens.korraforge.core.Util.rotateY(dir, i * 10), 1.3,
                        14 * rankRange(), 3, 0.5, 0.4, ParticleTypes.SWEEP_ATTACK, 1).sharing(hit));
            }
            playBendingSound(from, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.3f);
        });
        // AirBlast: a strong push, no damage. Watch the cliff edges.
        addMove("AirBlast", 0, 8, 500, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.2, 20 * rankRange(), 0, 0.6, 1.6, ParticleTypes.CLOUD, 4));
            playBendingSound(from, SoundEvents.ENDER_DRAGON_FLAP, 0.6f, 1.6f);
        });
        // Downdraft: slams air down all around it.
        addMove("Downdraft", 0, 4, 6000, t -> {
            addSpell(new MobSpell.Ring(this, position(), 4 * rankRange(), 5, 3, 1.0, -0.2, ParticleTypes.CLOUD));
            playBendingSound(position(), SoundEvents.PHANTOM_SWOOP, 1.0f, 0.8f);
        });
    }

    /** Peaceful mobs stay on peaceful difficulty. */
    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    /** No fall damage. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Dodges a quarter of arrows and other projectiles. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && source.getDirectEntity() instanceof Projectile && random.nextFloat() < 0.25f) {
            com.avatarawakens.korraforge.core.Util.particles((ServerLevel) level(), ParticleTypes.CLOUD, position().add(0, 1, 0), 8, 0.4, 0.05);
            setDeltaMovement(getDeltaMovement().add((random.nextDouble() - 0.5) * 0.8, 0.3, (random.nextDouble() - 0.5) * 0.8));
            return false;
        }
        return super.hurt(source, amount);
    }

    /** Peaceful: it doesn't keep players from sleeping unless it's fighting. */
    @Override
    public boolean isPreventingPlayerRest(Player player) {
        return getTarget() != null;
    }

    @Override
    protected ParticleOptions castParticle() { return ParticleTypes.CLOUD; }

    @Override
    protected SoundEvent castSound() { return SoundEvents.PHANTOM_FLAP; }

    @Override
    protected double keepMin() { return 6; }

    @Override
    protected double keepMax() { return 14; }

    @Override
    protected EntityType<? extends net.minecraft.world.entity.Mob> companionMount() {
        return com.avatarawakens.korraforge.mount.MountRegistry.CLOUD_BISON.get();
    }

    @Override
    protected Item essence() { return MobRegistry.AIR_ESSENCE.get(); }

    @Override
    protected void dropExtras() {
        dropSome(Items.FEATHER, 1, 3);
        dropChance(Items.PHANTOM_MEMBRANE, 0.10f);
    }
}
