package com.avatarawakens.korraforge.mob;

import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Root Elder (2.10.0): the mini boss of the Underground Grove. Hurls stone shards, snares you in roots (they slow you,
 * then bite), and cracks the ground in a ring. Calm until hit, but always hostile as the guard of its arena. Heavy:
 * most knockback does nothing.
 */
public class RootElder extends BenderMob {
    public RootElder(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 130).add(Attributes.ARMOR, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
    }

    @Override
    protected boolean hostile() {
        return false;
    }

    @Override
    protected void addMoves() {
        // Stone Shard: a heavy shard that knocks you back.
        addMove("StoneShard", 3, 16, 2000, t -> {
            Vec3 from = hands();
            Vec3 dir = aimAt(t, from);
            addSpell(new MobSpell.Bolt(this, from, dir, 1.4, 16 * rankRange(), 6, 0.6, 1.0,
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), 4));
            playBendingSound(from, SoundEvents.STONE_BREAK, 1.0f, 0.7f);
        });
        // Root Snare: roots grab your feet (slow), then tighten.
        addMove("RootSnare", 4, 14, 9000, 16, t -> {
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 3));
            if (level() instanceof ServerLevel sl) {
                Util.particles(sl, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MANGROVE_ROOTS.defaultBlockState()), t.position().add(0, 0.3, 0), 30, 0.6, 0.05);
                addSpell(new MobSpell.Later(this, 30, () -> {
                    if (t.isAlive() && t.distanceTo(this) < 20) t.hurt(damageSources().mobAttack(this), 5.0f);
                }));
            }
            playBendingSound(t.position(), SoundEvents.ROOTED_DIRT_BREAK, 1.2f, 0.6f);
        });
        // Quake: the ground cracks outward in a ring.
        addMove("Quake", 0, 7, 7000, 12, t -> {
            addSpell(new MobSpell.Ring(this, position(), 7 * rankRange(), 6, 5, 1.5, 0.8,
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState())));
            playBendingSound(position(), SoundEvents.GENERIC_EXPLODE, 0.8f, 0.5f);
        });
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean isPreventingPlayerRest(Player player) {
        return getTarget() != null;
    }

    @Override protected ParticleOptions castParticle() { return ParticleTypes.SPORE_BLOSSOM_AIR; }
    @Override protected SoundEvent castSound() { return SoundEvents.ROOTED_DIRT_PLACE; }
    @Override protected double keepMin() { return 4; }
    @Override protected double keepMax() { return 10; }
    @Override protected Item essence() { return MobRegistry.EARTH_ESSENCE.get(); }

    @Override
    protected void dropExtras() {
        dropSome(Items.PACKED_MUD, 2, 5);
        dropChance(Items.AMETHYST_SHARD, 0.6f);
        dropChance(Items.DIAMOND, 0.25f);
    }
}
