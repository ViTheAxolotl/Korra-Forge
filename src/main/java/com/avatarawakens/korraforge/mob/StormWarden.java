package com.avatarawakens.korraforge.mob;

import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.dungeon.CloudStepBlock;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * Storm Warden (2.8.0): the mini boss of the Floating Air Temple. It keeps the pit-arena's floor of clouds, and blows
 * it away under your feet. Calm like the other air spirits until it is hit, but always hostile as the guard of its
 * arena. No fall damage; it shrugs off most of any knockback.
 */
public class StormWarden extends BenderMob {
    public StormWarden(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 110).add(Attributes.ARMOR, 4)
                .add(Attributes.MOVEMENT_SPEED, 0.30).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7);
    }

    @Override
    protected boolean hostile() {
        return false;
    }

    @Override
    protected void addMoves() {
        // Gale Fan: a wide fan of cutting wind.
        addMove("GaleFan", 3, 16, 2600, t -> {
            Vec3 from = hands();
            Vec3 dir = aimAt(t, from);
            Set<Entity> hit = new HashSet<>();
            for (int i = -3; i <= 3; i++) {
                addSpell(new MobSpell.Bolt(this, from, Util.rotateY(dir, i * 9), 1.5, 16 * rankRange(), 4, 0.5, 0.5, ParticleTypes.SWEEP_ATTACK, 1).sharing(hit));
            }
            playBendingSound(from, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 1.2f);
        });
        // Tempest Ring: slams a ring of wind out around it and throws you up.
        addMove("TempestRing", 0, 7, 6500, 12, t -> {
            addSpell(new MobSpell.Ring(this, position(), 7 * rankRange(), 6, 5, 1.6, 0.9, ParticleTypes.CLOUD));
            playBendingSound(position(), SoundEvents.PHANTOM_SWOOP, 1.2f, 0.7f);
        });
        // Rend the Clouds: the cloud floor round you thins away for a few seconds.
        addMove("RendTheClouds", 0, 16, 9000, 24, t -> {
            if (level() instanceof ServerLevel sl) {
                CloudStepBlock.fadeAround(sl, t.position(), 8);
                CloudStepBlock.fadeAround(sl, position(), 3);
                Util.particles(sl, ParticleTypes.CLOUD, t.position().add(0, 0.3, 0), 40, 3.0, 0.05);
            }
            t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0));
            playBendingSound(t.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.2f, 0.6f);
        });
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    /** No fall damage. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPreventingPlayerRest(Player player) {
        return getTarget() != null;
    }

    @Override protected ParticleOptions castParticle() { return ParticleTypes.CLOUD; }
    @Override protected SoundEvent castSound() { return SoundEvents.PHANTOM_FLAP; }
    @Override protected double keepMin() { return 5; }
    @Override protected double keepMax() { return 13; }
    @Override protected Item essence() { return MobRegistry.AIR_ESSENCE.get(); }

    @Override
    protected void dropExtras() {
        dropSome(Items.FEATHER, 2, 5);
        dropChance(Items.PHANTOM_MEMBRANE, 0.4f);
        dropChance(Items.DIAMOND, 0.25f);
    }
}
