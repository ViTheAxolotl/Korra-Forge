package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.mob.BenderMob;
import com.avatarawakens.korraforge.mob.MobRegistry;
import com.avatarawakens.korraforge.mob.MobSpell;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The Spirit Realm's fighting spirits (2.6.0): two for each element. They work like the Gale Drifters: calm until hit
 * (and then so is its whole group), but always hostile when they are guarding a dungeon room. The same spirit can be
 * met in the wild, in its element's biome, and as a guard in the mega dungeons.
 */
public final class SpiritFighters {
    private SpiritFighters() {}

    /** A spirit that fights with a kit of moves of one element. Peaceful in the wild, hostile as a guard. */
    public abstract static class Fighter extends BenderMob {
        protected Fighter(EntityType<? extends Monster> type, Level level) {
            super(type, level);
        }

        @Override
        protected boolean hostile() {
            return false;
        }

        /** The element this spirit bends. */
        protected abstract Element element();

        /** It leaves benders of its own element alone until one of them strikes first (then the usual revenge applies). */
        @Override
        protected boolean wantsToAttack(LivingEntity target) {
            if (target instanceof net.minecraft.server.level.ServerPlayer p && BendingData.get(p).hasElement(element())) return false;
            return true;
        }

        /** Calm spirits stay calm on peaceful difficulty. */
        @Override
        protected boolean shouldDespawnInPeaceful() {
            return false;
        }

        /** It doesn't keep players from sleeping unless it's fighting. */
        @Override
        public boolean isPreventingPlayerRest(Player player) {
            return getTarget() != null;
        }

        /** Runs the effect on everything it could hit within the radius. */
        protected void nearby(double radius, Consumer<LivingEntity> effect) {
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius), x -> MobSpell.hittable(this, x))) {
                effect.accept(e);
            }
        }

        /** A fan of bolts, one per angle (degrees to either side of the aim). */
        protected void fan(LivingEntity t, int[] angles, double speed, double range, float damage, double knock, double lift,
                           ParticleOptions particle, Consumer<LivingEntity> onHit) {
            Vec3 from = hands();
            Vec3 dir = aimAt(t, from);
            for (int a : angles) {
                MobSpell.Bolt bolt = new MobSpell.Bolt(this, from, Util.rotateY(dir, a), speed, range * rankRange(), damage, 0.4, knock, particle, 2);
                addSpell(onHit == null ? bolt : bolt.onHit(onHit));
            }
        }

        protected static AttributeSupplier.Builder base(double health, double armor, double speed, double damage) {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ARMOR, armor)
                    .add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.ATTACK_DAMAGE, damage).add(Attributes.FOLLOW_RANGE, 28);
        }
    }

    // ================================================================ FIRE

    /** Cinder Wraith: a drifting flame that throws fire from a distance. */
    public static class CinderWraith extends Fighter {
        public CinderWraith(EntityType<? extends Monster> type, Level level) { super(type, level); }

        @Override protected Element element() { return Element.FIRE; }

        public static AttributeSupplier.Builder attributes() { return base(30, 0, 0.30, 3); }

        @Override
        protected void addMoves() {
            addMove("EmberVolley", 4, 16, 3500, t -> {
                fan(t, new int[]{-12, 0, 12}, 1.5, 16, 3, 0.2, 0, ParticleTypes.FLAME, e -> e.setSecondsOnFire(3));
                playBendingSound(hands(), SoundEvents.BLAZE_SHOOT, 0.8f, 1.1f);
            });
            addMove("Cinderburst", 0, 5, 6000, t -> {
                addSpell(new MobSpell.Ring(this, position(), 4 * rankRange(), 6, 4, 1.0, 0.3, ParticleTypes.LARGE_SMOKE));
                nearby(4, e -> e.setSecondsOnFire(2));
                playBendingSound(position(), SoundEvents.FIRECHARGE_USE, 1.0f, 0.8f);
            });
        }

        @Override protected ParticleOptions castParticle() { return ParticleTypes.FLAME; }
        @Override protected SoundEvent castSound() { return SoundEvents.BLAZE_AMBIENT; }
        @Override protected double keepMin() { return 6; }
        @Override protected double keepMax() { return 12; }
        @Override protected Item essence() { return MobRegistry.FIRE_ESSENCE.get(); }

        @Override
        protected void dropExtras() {
            dropSome(Items.BLAZE_POWDER, 0, 2);
            dropChance(Items.GLOWSTONE_DUST, 0.25f);
        }
    }

    /** Magma Brute: slow and heavy; slams the ground, lobs molten rock. */
    public static class MagmaBrute extends Fighter {
        public MagmaBrute(EntityType<? extends Monster> type, Level level) { super(type, level); }

        @Override protected Element element() { return Element.FIRE; }

        public static AttributeSupplier.Builder attributes() { return base(52, 4, 0.26, 6).add(Attributes.KNOCKBACK_RESISTANCE, 0.5); }

        @Override
        protected void addMoves() {
            addMove("MoltenSlam", 0, 4, 4500, 14, t -> {
                addSpell(new MobSpell.Ring(this, position(), 4.5 * rankRange(), 6, 6, 1.2, 0.7, ParticleTypes.FLAME).groundOnly());
                nearby(4, e -> { if (e.onGround()) e.setSecondsOnFire(3); });
                playBendingSound(position(), SoundEvents.GENERIC_EXPLODE, 0.8f, 0.7f);
            });
            addMove("LavaLob", 5, 14, 5000, t -> {
                Vec3 from = hands();
                addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.0, 14 * rankRange(), 6, 0.6, 0.6, ParticleTypes.LAVA, 3)
                        .onHit(e -> e.setSecondsOnFire(4)));
                playBendingSound(from, SoundEvents.LAVA_POP, 1.0f, 0.7f);
            });
        }

        @Override protected ParticleOptions castParticle() { return ParticleTypes.LAVA; }
        @Override protected SoundEvent castSound() { return SoundEvents.MAGMA_CUBE_SQUISH; }
        @Override protected double keepMin() { return 2; }
        @Override protected double keepMax() { return 8; }
        @Override protected Item essence() { return MobRegistry.FIRE_ESSENCE.get(); }

        @Override
        protected void dropExtras() {
            dropSome(Items.MAGMA_CREAM, 0, 2);
            dropChance(Items.OBSIDIAN, 0.2f);
        }
    }

    // ================================================================ WATER

    /** Brine Phantom: rises out of the water; lashes with tides and drags you toward it. */
    public static class BrinePhantom extends Fighter {
        public BrinePhantom(EntityType<? extends Monster> type, Level level) { super(type, level); }

        @Override protected Element element() { return Element.WATER; }

        public static AttributeSupplier.Builder attributes() { return base(32, 0, 0.30, 3); }

        @Override
        protected void addMoves() {
            addMove("TidalLash", 2, 14, 2500, t -> {
                Vec3 from = hands();
                addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.6, 14 * rankRange(), 3, 0.4, 0.3, ParticleTypes.SPLASH, 5)
                        .onHit(e -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1))));
                playBendingSound(from, SoundEvents.GENERIC_SPLASH, 0.8f, 1.2f);
            });
            addMove("Undertow", 4, 11, 7000, 16, t -> {
                Vec3 pull = position().subtract(t.position()).normalize();
                Util.setVelocity(t, pull.scale(1.1).add(0, 0.35, 0));
                t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
                Util.particles((ServerLevelHack.of(this)), ParticleTypes.BUBBLE_POP, t.position().add(0, 1, 0), 20, 0.4, 0.1);
                playBendingSound(t.position(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 1.0f, 1.0f);
            });
        }

        @Override protected ParticleOptions castParticle() { return ParticleTypes.SPLASH; }
        @Override protected SoundEvent castSound() { return SoundEvents.DROWNED_AMBIENT; }
        @Override protected double keepMin() { return 6; }
        @Override protected double keepMax() { return 12; }
        @Override protected Item essence() { return MobRegistry.WATER_ESSENCE.get(); }

        @Override
        protected void dropExtras() {
            dropSome(Items.PRISMARINE_SHARD, 0, 2);
            dropChance(Items.NAUTILUS_SHELL, 0.12f);
        }
    }

    /** Rime Sentinel: armored in ice; shards that slow, and a freezing ring. */
    public static class RimeSentinel extends Fighter {
        public RimeSentinel(EntityType<? extends Monster> type, Level level) { super(type, level); }

        @Override protected Element element() { return Element.WATER; }

        public static AttributeSupplier.Builder attributes() { return base(46, 5, 0.27, 5); }

        @Override
        protected void addMoves() {
            addMove("IceShards", 3, 14, 3500, t -> {
                fan(t, new int[]{-10, 0, 10}, 1.6, 14, 3, 0.1, 0, ParticleTypes.SNOWFLAKE,
                        e -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 0)));
                playBendingSound(hands(), SoundEvents.GLASS_BREAK, 0.8f, 1.4f);
            });
            addMove("FrostRing", 0, 5, 6500, t -> {
                addSpell(new MobSpell.Ring(this, position(), 4 * rankRange(), 6, 3, 0.5, 0.2, ParticleTypes.SNOWFLAKE));
                nearby(4, e -> {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
                    e.setTicksFrozen(200);
                });
                playBendingSound(position(), SoundEvents.POWDER_SNOW_BREAK, 1.0f, 0.8f);
            });
        }

        @Override protected ParticleOptions castParticle() { return ParticleTypes.SNOWFLAKE; }
        @Override protected SoundEvent castSound() { return SoundEvents.STRAY_AMBIENT; }
        @Override protected double keepMin() { return 3; }
        @Override protected double keepMax() { return 10; }
        @Override protected Item essence() { return MobRegistry.WATER_ESSENCE.get(); }

        @Override
        protected void dropExtras() {
            dropSome(Items.SNOWBALL, 1, 4);
            dropChance(Items.BLUE_ICE, 0.2f);
        }
    }

    // ================================================================ EARTH

    /** Rubble Golem: very slow, very tough; hurls boulders and shakes the ground. */
    public static class RubbleGolem extends Fighter {
        public RubbleGolem(EntityType<? extends Monster> type, Level level) { super(type, level); }

        @Override protected Element element() { return Element.EARTH; }

        public static AttributeSupplier.Builder attributes() { return base(64, 8, 0.22, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.9); }

        @Override
        protected void addMoves() {
            addMove("BoulderToss", 5, 16, 5000, 16, t -> {
                Vec3 from = hands();
                addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.0, 16 * rankRange(), 8, 0.7, 0.8,
                        new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), 6));
                playBendingSound(from, SoundEvents.STONE_BREAK, 1.0f, 0.6f);
            });
            addMove("Quake", 0, 6, 5500, 14, t -> {
                addSpell(new MobSpell.Ring(this, position(), 6 * rankRange(), 8, 5, 0.9, 0.6,
                        new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState())).groundOnly());
                playBendingSound(position(), SoundEvents.GENERIC_EXPLODE, 0.9f, 0.6f);
            });
        }

        @Override protected ParticleOptions castParticle() { return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()); }
        @Override protected SoundEvent castSound() { return SoundEvents.IRON_GOLEM_ATTACK; }
        @Override protected double keepMin() { return 3; }
        @Override protected double keepMax() { return 10; }
        @Override protected Item essence() { return MobRegistry.EARTH_ESSENCE.get(); }

        @Override
        protected void dropExtras() {
            dropSome(Items.COBBLED_DEEPSLATE, 1, 4);
            dropChance(Items.RAW_IRON, 0.3f);
            dropChance(Items.EMERALD, 0.1f);
        }
    }

    /** Root Stalker: fast; roots you to the ground and fires poisonous thorns. */
    public static class RootStalker extends Fighter {
        public RootStalker(EntityType<? extends Monster> type, Level level) { super(type, level); }

        @Override protected Element element() { return Element.EARTH; }

        public static AttributeSupplier.Builder attributes() { return base(30, 1, 0.36, 4); }

        @Override
        protected void addMoves() {
            addMove("Entangle", 2, 9, 6000, 12, t -> {
                addSpell(new MobSpell.Grab(this, t, 50));
                playBendingSound(t.position(), SoundEvents.ROOTS_BREAK, 1.0f, 0.8f);
            });
            addMove("ThornFan", 3, 12, 3000, t -> {
                fan(t, new int[]{-16, -8, 0, 8, 16}, 1.4, 12, 2, 0.1, 0, ParticleTypes.COMPOSTER,
                        e -> e.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0)));
                playBendingSound(hands(), SoundEvents.AZALEA_LEAVES_BREAK, 0.8f, 1.2f);
            });
        }

        @Override protected ParticleOptions castParticle() { return ParticleTypes.SPORE_BLOSSOM_AIR; }
        @Override protected SoundEvent castSound() { return SoundEvents.ROOTS_STEP; }
        @Override protected double keepMin() { return 3; }
        @Override protected double keepMax() { return 8; }
        @Override protected Item essence() { return MobRegistry.EARTH_ESSENCE.get(); }

        @Override
        protected void dropExtras() {
            dropSome(Items.VINE, 0, 3);
            dropChance(Items.GLOW_BERRIES, 0.3f);
        }
    }

    // ================================================================ AIR

    /** Gale Banshee: its scream flings you into the air. */
    public static class GaleBanshee extends Fighter {
        public GaleBanshee(EntityType<? extends Monster> type, Level level) { super(type, level); }

        @Override protected Element element() { return Element.AIR; }

        public static AttributeSupplier.Builder attributes() { return base(28, 0, 0.34, 2); }

        @Override
        protected void addMoves() {
            addMove("Wail", 0, 8, 5500, 14, t -> {
                addSpell(new MobSpell.Ring(this, position(), 6 * rankRange(), 5, 3, 1.4, 1.0, ParticleTypes.CLOUD));
                nearby(6, e -> e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0)));
                playBendingSound(position(), SoundEvents.GHAST_SCREAM, 0.7f, 1.6f);
            });
            addMove("WindSlash", 3, 14, 2000, t -> {
                Vec3 from = hands();
                Vec3 dir = aimAt(t, from);
                Set<Entity> hit = new HashSet<>();
                for (int i = -2; i <= 2; i++) {
                    addSpell(new MobSpell.Bolt(this, from, Util.rotateY(dir, i * 8), 1.4, 14 * rankRange(), 3, 0.5, 0.4, ParticleTypes.SWEEP_ATTACK, 1).sharing(hit));
                }
                playBendingSound(from, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.4f);
            });
        }

        /** No fall damage. */
        @Override
        public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

        @Override protected ParticleOptions castParticle() { return ParticleTypes.CLOUD; }
        @Override protected SoundEvent castSound() { return SoundEvents.PHANTOM_AMBIENT; }
        @Override protected double keepMin() { return 5; }
        @Override protected double keepMax() { return 12; }
        @Override protected Item essence() { return MobRegistry.AIR_ESSENCE.get(); }

        @Override
        protected void dropExtras() {
            dropSome(Items.FEATHER, 1, 3);
            dropChance(Items.PHANTOM_MEMBRANE, 0.15f);
        }
    }

    /** Zephyr Duelist: blinks behind you and cuts with wind. */
    public static class ZephyrDuelist extends Fighter {
        public ZephyrDuelist(EntityType<? extends Monster> type, Level level) { super(type, level); }

        @Override protected Element element() { return Element.AIR; }

        public static AttributeSupplier.Builder attributes() { return base(36, 1, 0.40, 5); }

        @Override
        protected void addMoves() {
            addMove("BlinkStrike", 2, 14, 5000, 8, t -> {
                Vec3 look = t.getLookAngle();
                Vec3 to = t.position().subtract(look.x * 1.8, 0, look.z * 1.8);
                AABB box = getBoundingBox().move(to.subtract(position()));
                if (level().noCollision(this, box)) {
                    Util.particles(ServerLevelHack.of(this), ParticleTypes.CLOUD, position().add(0, 1, 0), 14, 0.3, 0.05);
                    teleportTo(to.x, to.y, to.z);
                    playBendingSound(position(), SoundEvents.ENDERMAN_TELEPORT, 0.8f, 1.5f);
                    addSpell(new MobSpell.Later(this, 3, () ->
                            addSpell(new MobSpell.Ring(this, position(), 2.5 * rankRange(), 3, 4, 0.8, 0.3, ParticleTypes.SWEEP_ATTACK))));
                }
            });
            addMove("CycloneDarts", 3, 12, 3000, t -> {
                for (int i = 0; i < 4; i++) {
                    addSpell(new MobSpell.Later(this, i * 3 + 1, () -> {
                        Vec3 from = hands();
                        addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.8, 13 * rankRange(), 2, 0.3, 0.2, ParticleTypes.CLOUD, 1));
                        playBendingSound(from, SoundEvents.PHANTOM_FLAP, 0.5f, 1.9f);
                    }));
                }
            });
        }

        /** No fall damage. */
        @Override
        public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

        @Override protected ParticleOptions castParticle() { return ParticleTypes.CLOUD; }
        @Override protected SoundEvent castSound() { return SoundEvents.PHANTOM_FLAP; }
        @Override protected double keepMin() { return 3; }
        @Override protected double keepMax() { return 9; }
        @Override protected Item essence() { return MobRegistry.AIR_ESSENCE.get(); }

        @Override
        protected void dropExtras() {
            dropSome(Items.FEATHER, 1, 2);
            dropChance(Items.ENDER_PEARL, 0.12f);
        }
    }

    /** Only used to get a ServerLevel from an entity on the server side. */
    static final class ServerLevelHack {
        static net.minecraft.server.level.ServerLevel of(Entity e) {
            return (net.minecraft.server.level.ServerLevel) e.level();
        }
    }
}
