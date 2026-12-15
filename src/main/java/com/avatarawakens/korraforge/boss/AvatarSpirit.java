package com.avatarawakens.korraforge.boss;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.BendingCommand;
import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.mob.MobRegistry;
import com.avatarawakens.korraforge.mob.MobSpell;
import com.avatarawakens.korraforge.relic.RelicItems;
import com.avatarawakens.korraforge.relic.ScrollItem;
import com.avatarawakens.korraforge.spirit.AvatarSealBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * An Avatar spirit (2.4.0): the boss of a mega dungeon in the Spirit Realm. It bends all four elements, one for each
 * quarter of its health, and ends on the element it was born to: that last phase hits harder, casts faster and adds a
 * finishing move. Everyone who fought it earns its advancement and, the first time, the right to choose a new element.
 */
public class AvatarSpirit extends BossMob {
    /** The four Avatar spirits: the element each was born to, and the order they go through the elements. */
    public enum Who {
        SENGE("Avatar Senge", Element.AIR, Element.FIRE, Element.WATER, Element.EARTH, Element.AIR),
        NERRIK("Avatar Nerrik", Element.WATER, Element.EARTH, Element.AIR, Element.FIRE, Element.WATER),
        DALU("Avatar Dalu", Element.EARTH, Element.AIR, Element.FIRE, Element.WATER, Element.EARTH),
        ISHARA("Avatar Ishara", Element.FIRE, Element.WATER, Element.EARTH, Element.AIR, Element.FIRE);

        public final String title;
        public final Element birth;
        public final Element[] order;

        Who(String title, Element birth, Element... order) {
            this.title = title;
            this.birth = birth;
            this.order = order;
        }

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public ResourceLocation advancement() { return new ResourceLocation(KorraForge.MODID, "avatar_" + id()); }

        public static Who born(Element e) {
            for (Who w : values()) if (w.birth == e) return w;
            return SENGE;
        }
    }

    /** Players who have hurt it: they share the reward. */
    private final Set<UUID> fighters = new HashSet<>();
    private BlockPos seal;

    public AvatarSpirit(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 600;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 640).add(Attributes.ARMOR, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.33).add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    /** Which Avatar this is (from its entity type: asked for before this class's own fields exist). */
    public Who who() {
        EntityType<?> t = getType();
        if (t == BossRegistry.AVATAR_NERRIK.get()) return Who.NERRIK;
        if (t == BossRegistry.AVATAR_DALU.get()) return Who.DALU;
        if (t == BossRegistry.AVATAR_ISHARA.get()) return Who.ISHARA;
        return Who.SENGE;
    }

    public void setSeal(BlockPos pos) {
        seal = pos.immutable();
    }

    // ---- phases: a quarter of its health for each element ----

    @Override
    public int phase() {
        float f = getHealth() / getMaxHealth();
        return f > 0.75f ? 1 : f > 0.5f ? 2 : f > 0.25f ? 3 : 4;
    }

    /** The element it is bending now. */
    public Element bending() {
        return who().order[phase() - 1];
    }

    private static Element moveElement(String move) {
        if (move.startsWith("Air")) return Element.AIR;
        if (move.startsWith("Water")) return Element.WATER;
        if (move.startsWith("Earth")) return Element.EARTH;
        if (move.startsWith("Fire")) return Element.FIRE;
        return null;
    }

    @Override
    protected boolean moveAllowed(String move) {
        if (move.startsWith("Final")) return phase() == 4 && move.equals("Final" + who().birth.displayName);
        return moveElement(move) == bending();
    }

    @Override protected int movePhase(String move) { return 1; }

    @Override
    protected int castGap() {
        return phase() == 4 ? 6 : 10;
    }

    @Override
    protected long cooldownTicks(long playerMs) {
        return Math.round(playerMs / 50.0 * (phase() == 4 ? 0.7 : 0.9));
    }

    /** Its own element, at full power. */
    @Override
    protected float elementFactor() {
        return phase() == 4 ? 1.3f : 1.0f;
    }

    @Override
    protected void onPhase(int phase) {
        Element e = bending();
        String text = phase == 4 ? who().title + " bends " + e.displayName + ", the element of their birth!" : who().title + " turns to " + e.displayName + "!";
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(48))) {
            p.displayClientMessage(Component.literal(text).withStyle(e.color, ChatFormatting.BOLD), true);
        }
        if (phase == 4) addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 600, 0, false, false));
    }

    @Override
    protected BossEvent.BossBarColor barColor() {
        return switch (who().birth) {
            case WATER -> BossEvent.BossBarColor.BLUE;
            case EARTH -> BossEvent.BossBarColor.GREEN;
            case FIRE -> BossEvent.BossBarColor.RED;
            default -> BossEvent.BossBarColor.WHITE;
        };
    }

    @Override protected Element element() { return who().birth; }

    @Override protected Item artifactPiece() { return RelicItems.GRANDMASTER_SCROLL.get(); }

    // ---- the moves ----

    private static ParticleOptions rock() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());
    }

    @Override
    protected void addMoves() {
        // Air
        addMove("AirTornado", 0, 18, 9000, 14, t -> {
            addSpell(new BossSpells.Tornado(this, position().add(getLookAngle().multiply(2, 0, 2)), t, 120, 2.5f));
            playBendingSound(position(), SoundEvents.ELYTRA_FLYING, 1.0f, 0.6f);
        });
        addMove("AirBladeGale", 2, 18, 3500, t -> {
            for (int wave = 0; wave < 3; wave++) {
                addSpell(new MobSpell.Later(this, wave * 8 + 1, () -> {
                    Vec3 from = hands();
                    Vec3 dir = aimAt(t, from);
                    Set<Entity> hit = new HashSet<>();
                    for (int i = -2; i <= 2; i++) {
                        addSpell(new MobSpell.Bolt(this, from, Util.rotateY(dir, i * 12), 1.4, 18, 3.5f, 0.5, 0.5, ParticleTypes.SWEEP_ATTACK, 1).sharing(hit));
                    }
                    playBendingSound(from, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 1.2f);
                }));
            }
        });
        addMove("AirShockwave", 0, 12, 9000, 12, t -> {
            addSpell(new MobSpell.Ring(this, position(), 13, 14, 3, 2.0, 0.4, ParticleTypes.CLOUD));
            playBendingSound(position(), SoundEvents.ENDER_DRAGON_FLAP, 1.2f, 1.4f);
        });
        // Water
        addMove("WaterTorrent", 2, 20, 5000, 14, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.3, 22, 0, 0.7, 0, ParticleTypes.SPLASH, 6)
                    .onHit(e -> addSpell(new BossSpells.Whirl(this, e, 6))));
            playBendingSound(from, SoundEvents.PLAYER_SPLASH, 1.0f, 0.8f);
        });
        addMove("WaterSurge", 0, 16, 7000, 14, t -> {
            Vec3 dir = new Vec3(t.getX() - getX(), 0, t.getZ() - getZ()).normalize();
            Vec3 side = new Vec3(-dir.z, 0, dir.x);
            Set<Entity> hit = new HashSet<>();
            for (int i = -5; i <= 5; i++) {
                Vec3 from = position().add(side.scale(i)).add(0, 0.6, 0).add(dir);
                addSpell(new MobSpell.Bolt(this, from, dir, 0.7, 20, 4, 0.6, 1.8, ParticleTypes.SPLASH, 3).sharing(hit));
            }
            playBendingSound(position(), SoundEvents.GENERIC_SPLASH, 1.4f, 0.6f);
        });
        addMove("WaterIceSpikes", 0, 24, 10000, 12, t -> {
            for (Player p : foes(24)) {
                addSpell(new BossSpells.Burst(this, p.position(), 22, 6, 1.0, ParticleTypes.SNOWFLAKE, ParticleTypes.ITEM_SNOWBALL,
                        SoundEvents.GLASS_BREAK, e -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1))));
            }
        });
        // Earth
        addMove("EarthBoulder", 3, 26, 5000, 16, t -> {
            Vec3 from = position().add(0, 3.2, 0);
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 0.9, 26, 7, 1.3, 1.6, rock(), 8));
            playBendingSound(from, SoundEvents.STONE_BREAK, 1.2f, 0.5f);
        });
        addMove("EarthFissure", 0, 18, 6000, 12, t -> {
            Vec3 dir = new Vec3(t.getX() - getX(), 0, t.getZ() - getZ());
            addSpell(new BossSpells.Line(this, position(), dir, 20, 5));
        });
        addMove("EarthStomp", 0, 11, 8000, 14, t -> {
            addSpell(new MobSpell.Ring(this, position(), 12, 14, 5, 1.0, 0.7, rock()).groundOnly());
            playBendingSound(position(), SoundEvents.GENERIC_EXPLODE, 0.8f, 0.5f);
        });
        // Fire
        addMove("FireLightning", 4, 28, 8000, 36, t -> {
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
            if (seen) hitWithBending(t, 6);
        });
        addMove("FireWheel", 2, 24, 4000, t -> {
            Vec3 from = position().add(0, 0.7, 0);
            Vec3 dir = new Vec3(t.getX() - getX(), 0, t.getZ() - getZ()).normalize();
            addSpell(new MobSpell.Bolt(this, from, dir, 0.8, 24, 5, 1.0, 0.8, ParticleTypes.FLAME, 8).onHit(e -> e.setSecondsOnFire(4)));
            playBendingSound(from, SoundEvents.BLAZE_SHOOT, 1.0f, 0.7f);
        });
        addMove("FireEruption", 0, 30, 14000, 18, t -> {
            for (Player p : foes(28)) {
                for (int i = 0; i < 3; i++) {
                    Vec3 at = i == 0 ? p.position() : p.position().add(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);
                    addSpell(new BossSpells.Burst(this, at, 25 + i * 6, 6, 1.2, ParticleTypes.SMOKE, ParticleTypes.FLAME,
                            SoundEvents.LAVA_POP, e -> e.setSecondsOnFire(4)));
                }
            }
            playBendingSound(position(), SoundEvents.LAVA_AMBIENT, 1.5f, 0.6f);
        });
        // The finishing moves: only in the last phase, only the one of its own element.
        addMove("FinalAir", 0, 24, 13000, t -> {
            setDeltaMovement(0, 1.4, 0);
            hurtMarked = true;
            playBendingSound(position(), SoundEvents.ENDER_DRAGON_FLAP, 1.2f, 1.2f);
            addSpell(new MobSpell.Later(this, 22, () -> {
                if (!t.isAlive()) return;
                teleportTo(t.getX(), t.getY() + 6, t.getZ());
                setDeltaMovement(0, -2.0, 0);
                hurtMarked = true;
                addSpell(new MobSpell.Later(this, 8, () -> {
                    addSpell(new MobSpell.Ring(this, position(), 8, 8, 7, 1.4, 0.7, ParticleTypes.CLOUD));
                    playBendingSound(position(), SoundEvents.GENERIC_EXPLODE, 0.8f, 1.4f);
                }));
            }));
        });
        addMove("FinalWater", 0, 16, 16000, 16, t -> {
            addSpell(new BossSpells.Hold(this, t, 100, 2.5f, ParticleTypes.SNOWFLAKE));
            t.setTicksFrozen(Math.max(t.getTicksFrozen(), 120));
            if (getHealth() < getMaxHealth() * 0.2f) addSpell(new BossSpells.Channel(this, 60, 5));
            playBendingSound(t.position(), SoundEvents.POWDER_SNOW_STEP, 1.2f, 0.6f);
        });
        addMove("FinalEarth", 0, 16, 16000, 16, t -> {
            for (Player p : foes(16)) addSpell(new MobSpell.Grab(this, p, 80));
            summon(MobRegistry.QUARRY_BRUTE.get(), 2);
            playBendingSound(position(), SoundEvents.ROOTED_DIRT_BREAK, 1.5f, 0.5f);
        });
        addMove("FinalFire", 0, 40, 11000, 16, t -> {
            Vec3 from = hands();
            for (Player p : foes(40)) {
                addSpell(new MobSpell.Bolt(this, from, aimAt(p, from), 2.2, 40, 7, 0.5, 1.2, ParticleTypes.SMOKE, 3)
                        .onHit(e -> level().explode(this, e.getX(), e.getY() + 0.5, e.getZ(), 2.0f, Level.ExplosionInteraction.NONE)));
            }
            playBendingSound(from, SoundEvents.FIRECHARGE_USE, 1.2f, 0.6f);
        });
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    protected ParticleOptions castParticle() {
        return switch (bending()) {
            case WATER -> ParticleTypes.SPLASH;
            case EARTH -> rock();
            case FIRE -> ParticleTypes.FLAME;
            default -> ParticleTypes.CLOUD;
        };
    }

    @Override
    protected SoundEvent castSound() {
        return switch (bending()) {
            case WATER -> SoundEvents.PLAYER_SPLASH;
            case EARTH -> SoundEvents.ROOTED_DIRT_BREAK;
            case FIRE -> SoundEvents.BLAZE_BURN;
            default -> SoundEvents.PHANTOM_FLAP;
        };
    }

    @Override protected double keepMin() { return 5; }

    @Override protected double keepMax() { return 12; }

    @Override protected Item essence() { return MobRegistry.AIR_ESSENCE.get(); }

    // ---- the fight's reward ----

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && source.getEntity() instanceof ServerPlayer p && !p.isSpectator()) fighters.add(p.getUUID());
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel sl)) return;
        if (source.getEntity() instanceof ServerPlayer killer) fighters.add(killer.getUUID());
        Who w = who();
        for (UUID id : fighters) {
            ServerPlayer p = sl.getServer().getPlayerList().getPlayer(id);
            if (p == null || p.level() != sl || p.distanceToSqr(this) > 96 * 96) continue;
            reward(p, w);
        }
        if (seal != null && sl.getBlockEntity(seal) instanceof AvatarSealBlockEntity s) s.reward();
    }

    /** The Avatar's advancement and, the first time, a new element to choose. */
    public static void reward(ServerPlayer p, Who w) {
        Advancement adv = p.server.getAdvancements().getAdvancement(w.advancement());
        boolean first = true;
        if (adv != null) {
            AdvancementProgress progress = p.getAdvancements().getOrStartProgress(adv);
            first = !progress.isDone();
            if (first) for (String c : progress.getRemainingCriteria()) p.getAdvancements().award(adv, c);
        } else {
            // No advancement data (it should never be missing): remember it on the player instead.
            CompoundTag data = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            first = !data.getBoolean("korraforge_avatar_" + w.id());
            data.putBoolean("korraforge_avatar_" + w.id(), true);
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
        }
        if (!first) {
            p.sendSystemMessage(Component.literal(w.title + " has already given you their gift.").withStyle(ChatFormatting.GRAY));
            return;
        }
        p.sendSystemMessage(Component.literal(w.title + " bows, and passes on a part of the Avatar's spirit.").withStyle(w.birth.color, ChatFormatting.BOLD));
        if (!BendingCommand.grantElementPick(p)) {
            p.sendSystemMessage(Component.literal("You already command every element.").withStyle(ChatFormatting.GRAY));
        } else if (BendingData.get(p).maxElements() >= Element.values().length) {
            p.sendSystemMessage(Component.literal("All four Avatars have fallen to you. Every element is yours to master.")
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        }
    }

    /** Grandmaster scrolls (its own element favoured) and a relic of its element. */
    @Override
    protected void dropExtras() {
        for (int i = 0; i < 2; i++) {
            ItemStack scroll = new ItemStack(RelicItems.GRANDMASTER_SCROLL.get());
            ScrollItem.roll(scroll, random, who().birth);
            spawnAtLocation(scroll);
        }
        ItemStack n = new ItemStack(RelicItems.NECKLACES.get(who().birth).get(2).get());
        com.avatarawakens.korraforge.relic.NecklaceItem.roll(n, random);
        spawnAtLocation(n);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ListTag list = new ListTag();
        for (UUID id : fighters) list.add(NbtUtils.createUUID(id));
        tag.put("Fighters", list);
        if (seal != null) tag.putLong("Seal", seal.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        fighters.clear();
        for (Tag t : tag.getList("Fighters", Tag.TAG_INT_ARRAY)) fighters.add(NbtUtils.loadUUID(t));
        if (tag.contains("Seal")) seal = BlockPos.of(tag.getLong("Seal"));
    }
}
