package com.avatarawakens.korraforge.boss;

import com.avatarawakens.korraforge.artifact.ArtifactItems;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.mob.MobRegistry;
import com.avatarawakens.korraforge.mob.MobSpell;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Root King (Grove Dungeon boss): Boulder Toss, Fissure, Seismic Stomp, Stone Armor, Root Grasp. */
public class RootKing extends BossMob {
    private int plates;
    private long lastPlateHit;

    public RootKing(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.ARMOR, 14)
                .add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.ATTACK_DAMAGE, 10).add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override protected BossEvent.BossBarColor barColor() { return BossEvent.BossBarColor.GREEN; }

    @Override protected Element element() { return Element.EARTH; }

    @Override protected Item artifactPiece() { return ArtifactItems.INCOMPLETE.get(Element.EARTH).get(); }

    @Override
    protected int movePhase(String move) {
        return switch (move) {
            case "SeismicStomp", "StoneArmor" -> 2;
            case "RootGrasp" -> 3;
            default -> 1;
        };
    }

    @Override
    protected void onPhase(int phase) {
        if (phase == 2) armorUp();
    }

    private void armorUp() {
        plates = 3;
        Util.particles((ServerLevel) level(), new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                position().add(0, 1.5, 0), 40, 0.8, 0.1);
        playBendingSound(position(), SoundEvents.STONE_PLACE, 1.5f, 0.5f);
    }

    /** Stone Armor: 60% less damage until three good hits break the plates. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (plates > 0 && !level().isClientSide && source.getEntity() instanceof LivingEntity) {
            long now = level().getGameTime();
            if (amount >= 3 && now - lastPlateHit > 10) {
                lastPlateHit = now;
                plates--;
                Util.particles((ServerLevel) level(), new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                        position().add(0, 1.5, 0), 25, 0.6, 0.15);
                playBendingSound(position(), SoundEvents.STONE_BREAK, 1.5f, 0.6f);
                if (plates == 0 && source.getEntity() instanceof Player p) {
                    p.displayClientMessage(Component.literal("The Root King's stone armor shatters!").withStyle(ChatFormatting.GOLD), true);
                }
            }
            amount *= 0.4f;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void addMoves() {
        addMove("BoulderToss", 3, 24, 5000, 16, t -> {
            Vec3 from = position().add(0, 3.2, 0);
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 0.9, 24, 6, 1.3, 1.6,
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), 8));
            playBendingSound(from, SoundEvents.STONE_BREAK, 1.2f, 0.5f);
        });
        addMove("Fissure", 0, 16, 6000, 12, t -> {
            Vec3 dir = new Vec3(t.getX() - getX(), 0, t.getZ() - getZ());
            addSpell(new BossSpells.Line(this, position(), dir, 18, 4));
        });
        addMove("SeismicStomp", 0, 10, 8000, 14, t -> {
            addSpell(new MobSpell.Ring(this, position(), 12, 14, 4, 1.0, 0.7,
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState())).groundOnly());
            playBendingSound(position(), SoundEvents.GENERIC_EXPLODE, 0.8f, 0.5f);
        });
        addMove("StoneArmor", 0, 30, 30000, 20, t -> {
            if (plates == 0) armorUp();
        });
        addMove("RootGrasp", 0, 14, 16000, 16, t -> {
            for (Player p : foes(14)) addSpell(new MobSpell.Grab(this, p, 80));
            summon(MobRegistry.QUARRY_BRUTE.get(), 2);
            playBendingSound(position(), SoundEvents.ROOTED_DIRT_BREAK, 1.5f, 0.5f);
        });
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Plates", plates);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        plates = tag.getInt("Plates");
    }

    @Override protected ParticleOptions castParticle() { return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()); }

    @Override protected SoundEvent castSound() { return SoundEvents.ROOTED_DIRT_BREAK; }

    @Override protected double keepMin() { return 3; }

    @Override protected double keepMax() { return 9; }

    @Override protected Item essence() { return MobRegistry.EARTH_ESSENCE.get(); }
}
