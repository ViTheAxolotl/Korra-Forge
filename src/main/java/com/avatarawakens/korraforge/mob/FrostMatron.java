package com.avatarawakens.korraforge.mob;

import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Frost Matron (2.9.0): the mini boss of the Icy Ruins. Throws slowing ice lances, cages you in pillars of packed ice
 * for a few seconds, and sends out a freezing ring. Calm until hit, but always hostile as the guard of its arena.
 */
public class FrostMatron extends BenderMob {
    public FrostMatron(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.ARMOR, 5)
                .add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    protected boolean hostile() {
        return false;
    }

    @Override
    protected void addMoves() {
        // Ice Lance: a fast shard that slows what it hits.
        addMove("IceLance", 3, 18, 1800, t -> {
            Vec3 from = hands();
            Vec3 dir = aimAt(t, from);
            addSpell(new MobSpell.Bolt(this, from, dir, 1.7, 18 * rankRange(), 5, 0.6, 0.4, ParticleTypes.SNOWFLAKE, 3)
                    .onHit(e -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1))));
            playBendingSound(from, SoundEvents.GLASS_BREAK, 1.0f, 1.5f);
        });
        // Frost Cage: pillars of packed ice close in around you, then melt away.
        addMove("FrostCage", 4, 14, 11000, 20, t -> {
            if (!(level() instanceof ServerLevel sl)) return;
            BlockPos c = t.blockPosition();
            List<BlockPos> placed = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * 2 * i / 8;
                for (int h = 0; h < 3; h++) {
                    BlockPos p = c.offset((int) Math.round(Math.cos(a) * 2), h, (int) Math.round(Math.sin(a) * 2));
                    if (sl.getBlockState(p).isAir()) {
                        sl.setBlock(p, Blocks.PACKED_ICE.defaultBlockState(), 3);
                        placed.add(p);
                    }
                }
            }
            Util.particles(sl, ParticleTypes.SNOWFLAKE, t.position().add(0, 1, 0), 40, 1.5, 0.05);
            playBendingSound(t.position(), SoundEvents.GLASS_PLACE, 1.2f, 0.6f);
            addSpell(new MobSpell.Later(this, 160, () -> {
                for (BlockPos p : placed) if (sl.getBlockState(p).is(Blocks.PACKED_ICE)) sl.removeBlock(p, false);
            }));
        });
        // Blizzard Ring: a freezing ring of snow that shoves you back.
        addMove("BlizzardRing", 0, 6, 7000, 12, t -> {
            addSpell(new MobSpell.Ring(this, position(), 6 * rankRange(), 6, 4, 1.3, 0.5, ParticleTypes.SNOWFLAKE));
            for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(6))) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
                p.setTicksFrozen(Math.min(p.getTicksRequiredToFreeze() + 40, p.getTicksFrozen() + 80));
            }
            playBendingSound(position(), SoundEvents.POWDER_SNOW_BREAK, 1.2f, 0.6f);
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

    @Override public boolean canFreeze() { return false; }
    @Override protected ParticleOptions castParticle() { return ParticleTypes.SNOWFLAKE; }
    @Override protected SoundEvent castSound() { return SoundEvents.GLASS_BREAK; }
    @Override protected double keepMin() { return 5; }
    @Override protected double keepMax() { return 12; }
    @Override protected Item essence() { return MobRegistry.WATER_ESSENCE.get(); }

    @Override
    protected void dropExtras() {
        dropSome(Items.PACKED_ICE, 2, 5);
        dropChance(Items.PRISMARINE_CRYSTALS, 0.5f);
        dropChance(Items.DIAMOND, 0.25f);
    }
}
