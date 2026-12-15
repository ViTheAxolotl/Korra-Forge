package com.avatarawakens.korraforge.boss;

import com.avatarawakens.korraforge.artifact.ArtifactItems;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.mob.MobRegistry;
import com.avatarawakens.korraforge.mob.MobSpell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** The Storm Abbot (Air Temple boss): floats above the ground; Tornado, Blade Gale, Gale Dive, Suffocate, Eye of the Storm. */
public class StormAbbot extends BossMob {
    private int diving;

    public StormAbbot(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.ARMOR, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override protected BossEvent.BossBarColor barColor() { return BossEvent.BossBarColor.WHITE; }

    @Override protected Element element() { return Element.AIR; }

    @Override protected Item artifactPiece() { return ArtifactItems.INCOMPLETE.get(Element.AIR).get(); }

    @Override
    protected int movePhase(String move) {
        return switch (move) {
            case "GaleDive", "Suffocate" -> 2;
            case "EyeOfTheStorm" -> 3;
            default -> 1;
        };
    }

    @Override
    protected void addMoves() {
        addMove("Tornado", 0, 18, 9000, 14, t -> {
            addSpell(new BossSpells.Tornado(this, position().add(getLookAngle().multiply(2, 0, 2)), t, 120, 2));
            playBendingSound(position(), SoundEvents.ELYTRA_FLYING, 1.0f, 0.6f);
        });
        addMove("BladeGale", 2, 16, 3000, t -> {
            for (int wave = 0; wave < 3; wave++) {
                addSpell(new MobSpell.Later(this, wave * 8 + 1, () -> {
                    Vec3 from = hands();
                    Vec3 dir = aimAt(t, from);
                    Set<Entity> hit = new HashSet<>();
                    for (int i = -2; i <= 2; i++) {
                        addSpell(new MobSpell.Bolt(this, from, Util.rotateY(dir, i * 12), 1.4, 16, 3, 0.5, 0.5,
                                ParticleTypes.SWEEP_ATTACK, 1).sharing(hit));
                    }
                    playBendingSound(from, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 1.2f);
                }));
            }
        });
        addMove("GaleDive", 0, 20, 12000, t -> {
            diving = 60;
            setDeltaMovement(0, 1.4, 0);
            hurtMarked = true;
            playBendingSound(position(), SoundEvents.ENDER_DRAGON_FLAP, 1.2f, 1.2f);
            addSpell(new MobSpell.Later(this, 25, () -> {
                if (!t.isAlive()) return;
                teleportTo(t.getX(), t.getY() + 7, t.getZ());
                setDeltaMovement(0, -2.0, 0);
                hurtMarked = true;
                addSpell(new MobSpell.Later(this, 8, () -> {
                    addSpell(new MobSpell.Ring(this, position(), 6, 6, 5, 1.2, 0.6, ParticleTypes.CLOUD));
                    playBendingSound(position(), SoundEvents.GENERIC_EXPLODE, 0.8f, 1.4f);
                }));
            }));
        });
        addMove("Suffocate", 0, 14, 15000, 16, t -> {
            addSpell(new BossSpells.Hold(this, t, 80, 2.5f, ParticleTypes.CLOUD));
            t.setAirSupply(Math.min(t.getAirSupply(), 60));
            playBendingSound(t.position(), SoundEvents.PLAYER_BREATH, 1.0f, 0.6f);
        });
        addMove("EyeOfTheStorm", 0, 30, 20000, 20, t -> {
            addSpell(new MobSpell.Ring(this, position(), 14, 16, 2, 2.0, 0.3, ParticleTypes.CLOUD));
            summon(MobRegistry.GALE_DRIFTER.get(), 2);
            playBendingSound(position(), SoundEvents.ENDER_DRAGON_GROWL, 0.6f, 1.6f);
        });
    }

    /** Hovers about 2.5 blocks over the ground. */
    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (diving > 0) { diving--; return; }
        int ground = Util.groundBelow((ServerLevel) level(), blockPosition(), 10);
        Vec3 v = getDeltaMovement();
        double want = ground == Integer.MIN_VALUE ? getY() : ground + 3.5;
        double dy = Math.max(-0.15, Math.min(0.15, (want - getY()) * 0.15));
        setDeltaMovement(v.x, dy, v.z);
        if (tickCount % 4 == 0) Util.particles((ServerLevel) level(), ParticleTypes.CLOUD, position(), 2, 0.3, 0.01);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override protected ParticleOptions castParticle() { return ParticleTypes.CLOUD; }

    @Override protected SoundEvent castSound() { return SoundEvents.PHANTOM_FLAP; }

    @Override protected double keepMin() { return 6; }

    @Override protected double keepMax() { return 12; }

    @Override protected Item essence() { return MobRegistry.AIR_ESSENCE.get(); }
}
