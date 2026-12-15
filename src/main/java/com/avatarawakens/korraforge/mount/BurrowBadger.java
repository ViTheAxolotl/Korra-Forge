package com.avatarawakens.korraforge.mount;

import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Burrow Badger (earth): mines a 3x3 tunnel as you ride forward (look down to dig downward, up to dig upward). Ores
 * drop; every other block it digs is deleted. It only digs natural ground (stone, dirt, sand, ores...), never builds.
 * Ores near its rider glow (client). No fall damage. Earth Ripple: a ring that knocks back everything around it.
 * Armor: immune to knockback, digs 30% faster.
 */
public class BurrowBadger extends BendingMount {
    public BurrowBadger(EntityType<? extends AbstractChestedHorse> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return AbstractHorse.createBaseHorseAttributes().add(Attributes.MAX_HEALTH, 52).add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.JUMP_STRENGTH, 0.4).add(Attributes.ARMOR, 4).add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    @Override public Item food() { return Items.GLOW_BERRIES; }

    @Override public Item armorItem() { return MountRegistry.BURROW_BADGER_ARMOR.get(); }

    @Override public String abilityName() { return "Mining"; }

    @Override protected int moveCooldown() { return 160; }

    @Override protected double moveRange() { return 4.5; }

    @Override protected Attribute armorBoostAttribute() { return Attributes.KNOCKBACK_RESISTANCE; }

    @Override protected double armorBoostAmount() { return 1.0; }

    /** Earth Ripple: slams the ground, knocking back everything within 5 blocks. */
    @Override
    protected void defenseMove(Vec3 at, LivingEntity target) {
        Vec3 c = position();
        double radius = 5 * stat("Range");
        for (var e : level().getEntities(this, getBoundingBox().inflate(radius, 2, radius), this::hittable)) {
            Vec3 d = e.position().subtract(c);
            if (d.horizontalDistance() > radius) continue;
            hit((LivingEntity) e, 4);
            Vec3 away = d.horizontalDistance() < 0.01 ? Vec3.ZERO : new Vec3(d.x, 0, d.z).normalize();
            Util.setVelocity(e, e.getDeltaMovement().add(away.scale(1.0 * stat("Knockback"))).add(0, 0.5, 0));
        }
        var dirt = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState());
        for (int i = 0; i < 32; i++) {
            double a = Math.PI * 2 * i / 32;
            for (double r = 1.5; r <= radius; r += 1.75) Util.particles(serverLevel(), dirt, c.add(Math.cos(a) * r, 0.2, Math.sin(a) * r), 2, 0.1, 0.05);
        }
        sound(SoundEvents.GENERIC_EXPLODE, 0.6f, 0.6f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || isBaby() || !abilityOn()) return;
        if (!(getControllingPassenger() instanceof Player rider)) return;
        clearHeadroom(rider);
        if (rider.zza <= 0) return;
        int every = hasArmor() ? 6 : 8;
        if (tickCount % every == 0) mineAhead(rider);
    }

    /** Clear a 3x3 in front: ores drop, everything else it digs is deleted. */
    private void mineAhead(Player rider) {
        float yaw = getYRot() * ((float) Math.PI / 180f);
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 side = new Vec3(fwd.z, 0, -fwd.x);
        float pitch = rider.getXRot();
        int dy = pitch > 35 ? -1 : pitch < -35 ? 1 : 0;
        Vec3 front = position().add(fwd.scale(getBbWidth() / 2 + 0.6));
        boolean any = false;
        // A tunnel the badger and its rider fit through: as wide as the badger, as tall as the badger plus rider
        // (a little taller when going down or up, so the rider's head always has room).
        int half = (int) Math.ceil(getBbWidth() / 2), top = (int) Math.ceil(getPassengersRidingOffset() + 1.9) - 1;
        for (int a = -half; a <= half; a++) {
            for (int h = Math.min(0, dy); h <= top + Math.max(0, dy); h++) {
                BlockPos pos = BlockPos.containing(front.add(side.scale(a)).add(0, h + 0.5, 0));
                any |= dig(pos, rider);
            }
        }
        if (any) sound(SoundEvents.GRAVEL_BREAK, 0.8f, 0.8f);
    }

    /** Ores drop, other natural ground is deleted, builds and bedrock are left alone. True if it dug. */
    private boolean dig(BlockPos pos, Player rider) {
        BlockState s = level().getBlockState(pos);
        if (s.isAir() || s.getDestroySpeed(level(), pos) < 0) return false;
        boolean ore = Util.isOre(s);
        if (!ore && !Util.isEarth(s)) return false;   // never dig through builds
        level().destroyBlock(pos, ore, rider);
        return true;
    }

    /** Clears any dirt or stone the rider's body is in (turning, stepping down into a hole...), so they never suffocate. */
    private void clearHeadroom(Player rider) {
        var box = rider.getBoundingBox().deflate(0.05);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            dig(pos.immutable(), rider);
        }
    }

    /** Riders of a mining badger don't take suffocation damage (from blocks it can't dig, like builds). Called from BendingEvents. */
    public static boolean protectsRider(LivingEntity victim, DamageSource source) {
        return source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) && victim.getVehicle() instanceof BurrowBadger b
                && !b.isBaby() && b.abilityOn();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public double getPassengersRidingOffset() {
        return 0.95 * 2;
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.PANDA_AMBIENT; }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PANDA_HURT; }

    @Override protected SoundEvent getDeathSound() { return SoundEvents.PANDA_DEATH; }

    @Override public float getVoicePitch() { return 0.7f; }
}
