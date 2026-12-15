package com.avatarawakens.korraforge.mob;

import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Quarry Brute: a heavy earthbender of the plains. Slow, armoured, resists knockback, and (like players) has to stand
 * on earth to bend. RockShard, EarthBlast, EarthGrab, Shockwave.
 */
public class QuarryBrute extends BenderMob {
    private static final ParticleOptions STONE = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());
    private static final ParticleOptions DIRT = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState());

    public QuarryBrute(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 44).add(Attributes.ARMOR, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 24)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    protected void addMoves() {
        // RockShard: a quick stone flick.
        addMove("RockShard", 2, 15, 700, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.6, 15 * rankRange(), 3, 0.4, 0.3, STONE, 3));
            playBendingSound(from, SoundEvents.STONE_HIT, 0.8f, 1.3f);
        });
        // EarthBlast: a heavy boulder.
        addMove("EarthBlast", 5, 30, 1500, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.0, 30 * rankRange(), 6, 0.8, 0.6, DIRT, 10));
            playBendingSound(from, SoundEvents.GRAVEL_BREAK, 1.0f, 0.8f);
        });
        // EarthGrab: traps you in earth for up to 5 s; three swings break out.
        addMove("EarthGrab", 3, 14, 5000, t -> {
            addSpell(new MobSpell.Grab(this, t, (int) (100 * rankRange())));
            Util.particles((ServerLevel) level(), DIRT, t.position(), 20, 0.4, 0.1);
            playBendingSound(t.position(), SoundEvents.ROOTED_DIRT_BREAK, 1.0f, 0.7f);
        });
        // Shockwave: a charged slam that ripples out all around it.
        addMove("Shockwave", 0, 7, 6000, 25, t -> {
            addSpell(new MobSpell.Ring(this, position(), 8 * rankRange(), 12, 5, 0.6, 0.55, DIRT));
            playBendingSound(position(), SoundEvents.GENERIC_EXPLODE, 0.8f, 0.6f);
        });
    }

    /** Like players, it has to stand on earth to bend. */
    @Override
    protected boolean canBendHere() {
        return level() instanceof ServerLevel sl && Util.footingUnder(sl, this) != null;
    }

    @Override
    protected ParticleOptions castParticle() { return DIRT; }

    @Override
    protected SoundEvent castSound() { return SoundEvents.GRAVEL_STEP; }

    @Override
    protected double keepMin() { return 3; }

    @Override
    protected double keepMax() { return 10; }

    @Override
    protected EntityType<? extends net.minecraft.world.entity.Mob> companionMount() {
        return com.avatarawakens.korraforge.mount.MountRegistry.BURROW_BADGER.get();
    }

    @Override
    protected Item essence() { return MobRegistry.EARTH_ESSENCE.get(); }

    @Override
    protected void dropExtras() {
        dropSome(random.nextBoolean() ? Items.RAW_IRON : Items.RAW_COPPER, 1, 2);
        dropChance(Items.EMERALD, 0.05f);
    }
}
