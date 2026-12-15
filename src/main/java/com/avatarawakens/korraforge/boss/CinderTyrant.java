package com.avatarawakens.korraforge.boss;

import com.avatarawakens.korraforge.artifact.ArtifactItems;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.mob.MobRegistry;
import com.avatarawakens.korraforge.mob.MobSpell;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The Cinder Tyrant (Magma Dungeon boss): Lightning, Fire Wheel, Combustion, Jet Dash, Eruption. */
public class CinderTyrant extends BossMob {
    public CinderTyrant(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 320).add(Attributes.ARMOR, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override protected BossEvent.BossBarColor barColor() { return BossEvent.BossBarColor.RED; }

    @Override protected Element element() { return Element.FIRE; }

    @Override protected Item artifactPiece() { return ArtifactItems.INCOMPLETE.get(Element.FIRE).get(); }

    @Override
    protected int movePhase(String move) {
        return switch (move) {
            case "Combustion", "JetDash" -> 2;
            case "Eruption" -> 3;
            default -> 1;
        };
    }

    @Override
    protected void addMoves() {
        // Lightning: a long, crackling charge, then a bolt that only lands if you're still in sight.
        addMove("Lightning", 4, 26, 8000, 40, t -> {
            Vec3 from = hands();
            Vec3 to = t.getBoundingBox().getCenter();
            boolean seen = hasLineOfSight(t);
            Vec3 end = seen ? to : from.add(to.subtract(from).normalize().scale(4));
            double len = end.distanceTo(from);
            ServerLevel sl = (ServerLevel) level();
            for (double d = 0; d < len; d += 0.4) {
                Vec3 p = from.add(end.subtract(from).normalize().scale(d)).add((random.nextDouble() - 0.5) * 0.3, (random.nextDouble() - 0.5) * 0.3, 0);
                Util.particles(sl, ParticleTypes.ELECTRIC_SPARK, p, 2, 0.05, 0.0);
            }
            playBendingSound(from, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.8f, 1.6f);
            if (seen) hitWithBending(t, 5);
        });
        addMove("FireWheel", 2, 22, 4000, t -> {
            Vec3 from = position().add(0, 0.7, 0);
            Vec3 dir = new Vec3(t.getX() - getX(), 0, t.getZ() - getZ()).normalize();
            addSpell(new MobSpell.Bolt(this, from, dir, 0.8, 22, 4, 1.0, 0.8, ParticleTypes.FLAME, 8)
                    .onHit(e -> e.setSecondsOnFire(4)));
            playBendingSound(from, SoundEvents.BLAZE_SHOOT, 1.0f, 0.7f);
        });
        addMove("Combustion", 0, 40, 9000, 16, t -> {
            LivingEntity far = t;
            for (Player p : foes(40)) if (p.distanceTo(this) > far.distanceTo(this)) far = p;
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(far, from), 2.2, 40, 6, 0.5, 1.2, ParticleTypes.SMOKE, 3)
                    .onHit(e -> level().explode(this, e.getX(), e.getY() + 0.5, e.getZ(), 2.0f, Level.ExplosionInteraction.NONE)));
            playBendingSound(from, SoundEvents.FIRECHARGE_USE, 1.2f, 0.6f);
        });
        addMove("JetDash", 0, 16, 7000, 8, t -> {
            Vec3 to = new Vec3(t.getX() - getX(), 0, t.getZ() - getZ()).normalize();
            Vec3 side = new Vec3(-to.z, 0, to.x).scale(random.nextBoolean() ? 1 : -1);
            setDeltaMovement(side.scale(1.4).add(to.scale(0.4)).add(0, 0.3, 0));
            hurtMarked = true;
            addSpell(new MobSpell.Trail(this, 20, ParticleTypes.FLAME));
            for (int i = 0; i < 10; i++) {
                addSpell(new MobSpell.Later(this, i * 2 + 1, () -> {
                    for (LivingEntity e : Util.livingAround((ServerLevel) level(), position(), 1.8, this)) {
                        if (MobSpell.hittable(this, e)) { e.setSecondsOnFire(3); hitWithBending(e, 1.5f); }
                    }
                }));
            }
            playBendingSound(position(), SoundEvents.FIRECHARGE_USE, 1.0f, 1.2f);
        });
        addMove("Eruption", 0, 30, 15000, 18, t -> {
            for (Player p : foes(28)) {
                for (int i = 0; i < 3; i++) {
                    Vec3 at = i == 0 ? p.position() : p.position().add(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);
                    addSpell(new BossSpells.Burst(this, at, 25 + i * 6, 5, 1.2, ParticleTypes.SMOKE, ParticleTypes.FLAME,
                            SoundEvents.LAVA_POP, e -> e.setSecondsOnFire(4)));
                }
            }
            playBendingSound(position(), SoundEvents.LAVA_AMBIENT, 1.5f, 0.6f);
        });
    }

    @Override protected ParticleOptions castParticle() { return ParticleTypes.FLAME; }

    @Override protected SoundEvent castSound() { return SoundEvents.BLAZE_BURN; }

    @Override protected double keepMin() { return 6; }

    @Override protected double keepMax() { return 14; }

    @Override protected Item essence() { return MobRegistry.FIRE_ESSENCE.get(); }
}
