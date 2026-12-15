package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.mob.BenderMob;
import com.avatarawakens.korraforge.mob.MobRegistry;
import com.avatarawakens.korraforge.mob.MobSpell;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Mirror Bender (2.1.0): a faceless spirit that bends back whatever it's struck with. It starts with only its fists;
 * the first bender to hit it gives it their element, and it changes again whenever a bender of another element hits
 * it. It drops Bending Essence of the element it's mirroring when it falls (nothing if it never mirrored one).
 */
public class MirrorBender extends BenderMob {
    @Nullable
    private Element mirrored;
    /** The mirrored element's ordinal, or -1 for none: synced so the client can draw the matching skin. */
    private static final EntityDataAccessor<Integer> MIRROR = SynchedEntityData.defineId(MirrorBender.class, EntityDataSerializers.INT);

    public MirrorBender(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MIRROR, -1);
    }

    private void setMirrored(@Nullable Element e) {
        mirrored = e;
        entityData.set(MIRROR, e == null ? -1 : e.ordinal());
    }

    /** Texture name suffix for the element it is mirroring ("_water"...), empty before it has copied anyone. */
    public String skinSuffix() {
        int i = entityData.get(MIRROR);
        Element[] all = Element.values();
        if (i < 0 || i >= all.length) return "";
        return switch (all[i]) {
            case WATER -> "_water";
            case FIRE -> "_fire";
            case EARTH -> "_earth";
            case AIR -> "_air";
            default -> "";
        };
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 34).add(Attributes.ARMOR, 2)
                .add(Attributes.MOVEMENT_SPEED, 0.31).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 28);
    }

    @Override
    protected void addMoves() {
        addMove("MirrorWATER", 2, 14, 2500, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.5, 14 * rankRange(), 4, 0.4, 0.3, ParticleTypes.SPLASH, 6)
                    .onHit(e -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0))));
            playBendingSound(from, SoundEvents.GENERIC_SPLASH, 0.8f, 1.2f);
        });
        addMove("MirrorFIRE", 2, 14, 2500, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.4, 14 * rankRange(), 4, 0.4, 0.2, ParticleTypes.FLAME, 4)
                    .onHit(e -> e.setSecondsOnFire(3)));
            playBendingSound(from, SoundEvents.BLAZE_SHOOT, 0.7f, 1.2f);
        });
        addMove("MirrorEARTH", 2, 12, 3000, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.2, 12 * rankRange(), 5, 0.5, 0.8,
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), 5));
            playBendingSound(from, SoundEvents.STONE_BREAK, 1.0f, 0.7f);
        });
        addMove("MirrorAIR", 0, 12, 2000, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.7, 14 * rankRange(), 2, 0.5, 1.4, ParticleTypes.CLOUD, 3));
            playBendingSound(from, SoundEvents.PHANTOM_FLAP, 0.7f, 1.5f);
        });
    }

    /** Only the mirrored element's move works; with none mirrored yet, it only has its fists. */
    @Override
    protected boolean moveAllowed(String move) {
        return mirrored != null && move.equals("Mirror" + mirrored.name());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && source.getEntity() instanceof ServerPlayer player) {
            BendingPlayer bp = BendingData.get(player);
            // It mirrors the element of the move that struck it (a punch counts as the last element they bent).
            Element theirs = bp.lastElement();
            if (theirs != null && theirs != Element.CHI && theirs != mirrored) {
                setMirrored(theirs);
                Util.particles((ServerLevel) level(), castParticle(), position().add(0, 1.2, 0), 30, 0.5, 0.1);
                playBendingSound(position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0f, 1.0f);
            }
        }
        return hurt;
    }

    @Override
    protected int essenceDrop() {
        return mirrored == null ? 0 : super.essenceDrop();
    }

    @Override
    protected Item essence() {
        if (mirrored == Element.WATER) return MobRegistry.WATER_ESSENCE.get();
        if (mirrored == Element.FIRE) return MobRegistry.FIRE_ESSENCE.get();
        if (mirrored == Element.EARTH) return MobRegistry.EARTH_ESSENCE.get();
        return MobRegistry.AIR_ESSENCE.get();
    }

    @Override
    protected ParticleOptions castParticle() {
        if (mirrored == Element.WATER) return ParticleTypes.SPLASH;
        if (mirrored == Element.FIRE) return ParticleTypes.FLAME;
        if (mirrored == Element.EARTH) return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());
        if (mirrored == Element.AIR) return ParticleTypes.CLOUD;
        return ParticleTypes.END_ROD;
    }

    @Override
    protected SoundEvent castSound() { return SoundEvents.ILLUSIONER_CAST_SPELL; }

    @Override
    protected double keepMin() { return 4; }

    @Override
    protected double keepMax() { return 10; }

    @Override
    protected void dropExtras() {
        dropSome(Items.AMETHYST_SHARD, 0, 2);
        dropChance(Items.ENDER_PEARL, 0.15f);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (mirrored != null) tag.putString("Mirrored", mirrored.name());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setMirrored(tag.contains("Mirrored") ? Element.fromName(tag.getString("Mirrored")) : null);
    }
}
