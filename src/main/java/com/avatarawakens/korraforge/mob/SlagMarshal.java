package com.avatarawakens.korraforge.mob;

import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Slag Marshal (2.11.0): the mini boss of the Nether Magma Dungeon. Throws bolts of molten slag that set you alight,
 * calls a rain of embers down on where you stand, and rolls a ring of fire out from itself. Calm until hit, but always
 * hostile as the guard of its arena. Immune to fire; most knockback does nothing.
 */
public class SlagMarshal extends BenderMob {
    public SlagMarshal(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 125).add(Attributes.ARMOR, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }

    @Override
    protected boolean hostile() {
        return false;
    }

    @Override
    protected void addMoves() {
        // Slag Bolt: a glob of molten rock that sets you alight.
        addMove("SlagBolt", 3, 18, 2000, t -> {
            Vec3 from = hands();
            Vec3 dir = aimAt(t, from);
            addSpell(new MobSpell.Bolt(this, from, dir, 1.5, 18 * rankRange(), 5, 0.6, 0.5, ParticleTypes.FLAME, 3)
                    .onHit(e -> e.setSecondsOnFire(4)));
            playBendingSound(from, SoundEvents.BLAZE_SHOOT, 1.0f, 0.7f);
        });
        // Ember Rain: embers fall on the spot you stand, a moment later.
        addMove("EmberRain", 4, 16, 8000, 14, t -> {
            Vec3 at = t.position();
            if (level() instanceof ServerLevel sl) Util.particles(sl, ParticleTypes.LAVA, at.add(0, 0.5, 0), 20, 1.0, 0.1);
            playBendingSound(at, SoundEvents.LAVA_POP, 1.2f, 0.6f);
            addSpell(new MobSpell.Later(this, 24, () -> {
                if (!(level() instanceof ServerLevel sl)) return;
                Util.particles(sl, ParticleTypes.FLAME, at.add(0, 1.0, 0), 60, 1.6, 0.1);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(2.2))) {
                    if (e == this || e.fireImmune()) continue;
                    e.hurt(damageSources().mobAttack(this), 5.0f);
                    e.setSecondsOnFire(4);
                }
                playBendingSound(at, SoundEvents.GENERIC_EXPLODE, 0.8f, 1.2f);
            }));
        });
        // Flame Ring: a ring of fire rolls out round it.
        addMove("FlameRing", 0, 7, 7000, 12, t -> {
            addSpell(new MobSpell.Ring(this, position(), 7 * rankRange(), 6, 5, 1.4, 0.6, ParticleTypes.FLAME));
            playBendingSound(position(), SoundEvents.FIRECHARGE_USE, 1.2f, 0.6f);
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

    @Override protected ParticleOptions castParticle() { return ParticleTypes.FLAME; }
    @Override protected SoundEvent castSound() { return SoundEvents.BLAZE_SHOOT; }
    @Override protected double keepMin() { return 5; }
    @Override protected double keepMax() { return 12; }
    @Override protected Item essence() { return MobRegistry.FIRE_ESSENCE.get(); }

    @Override
    protected void dropExtras() {
        dropSome(Items.BLAZE_ROD, 1, 3);
        dropChance(Items.MAGMA_CREAM, 0.5f);
        dropChance(Items.DIAMOND, 0.25f);
    }
}
