package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.KorraForge;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Lantern Wisp (2.1.0): a small friendly light that drifts about the Spirit Realm. Right-click one and it leads you
 * to the nearest shrine, library or nest: it flies ahead while you keep up and waits when you fall behind.
 */
public class LanternWisp extends FlyingMob {
    public static final TagKey<Structure> SITES = TagKey.create(Registries.STRUCTURE, new ResourceLocation(KorraForge.MODID, "spirit_sites"));
    private UUID leader;
    private BlockPos site;
    private int alone;
    private Vec3 drift = Vec3.ZERO;

    public LanternWisp(EntityType<? extends FlyingMob> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (leader != null) {
            if (leader.equals(sp.getUUID())) {
                leader = null;
                say(sp, "The wisp stops and drifts away.");
            } else {
                say(sp, "This wisp is already leading someone.");
            }
            return InteractionResult.SUCCESS;
        }
        BlockPos found = ((ServerLevel) level()).findNearestMapStructure(SITES, blockPosition(), 64, false);
        if (found == null) {
            say(sp, "The wisp knows of nowhere to lead you.");
            return InteractionResult.SUCCESS;
        }
        leader = sp.getUUID();
        site = found;
        alone = 0;
        say(sp, "The wisp drifts off. Follow it.");
        level().playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.0f, 1.6f);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel sl = (ServerLevel) level();
        Vec3 flat = Vec3.ZERO;
        if (leader != null && site != null) {
            Player p = sl.getPlayerByUUID(leader);
            if (p == null || !p.isAlive() || ++alone > 20 * 60) {
                leader = null;
            } else {
                double dx = site.getX() + 0.5 - getX(), dz = site.getZ() + 0.5 - getZ();
                double far = Math.sqrt(dx * dx + dz * dz);
                double toPlayer = Math.sqrt(distanceToSqr(p.getX(), getY(), p.getZ()));
                if (toPlayer < 10) alone = 0;
                if (far < 8) {
                    leader = null;
                    say((ServerPlayer) p, "The wisp circles above: this is the place.");
                    sl.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 40, 0.6, 0.6, 0.6, 0.1);
                    sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.0f, 1.2f);
                } else if (toPlayer < 9) {
                    flat = new Vec3(dx / far, 0, dz / far).scale(0.24);     // a brisk walk: keep up
                } else if (tickCount % 40 == 0) {
                    sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.7f, 1.8f);   // waiting for you
                }
            }
        } else {
            if (tickCount % 80 == 0 || drift == Vec3.ZERO) {
                double a = random.nextDouble() * Math.PI * 2;
                drift = random.nextInt(3) == 0 ? Vec3.ZERO.add(0, 1.0e-9, 0) : new Vec3(Math.cos(a), 0, Math.sin(a)).scale(0.05);
            }
            flat = new Vec3(drift.x, 0, drift.z);
        }
        // Fly over whatever is here and just ahead (trees, walls), rising before it gets there rather than into it.
        int ground = sl.getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ());
        if (flat.lengthSqr() > 1.0e-4) {
            Vec3 dir = flat.normalize();
            for (double ahead = 1.0; ahead <= 4.0; ahead += 1.0) {
                ground = Math.max(ground, sl.getHeight(Heightmap.Types.MOTION_BLOCKING,
                        net.minecraft.util.Mth.floor(getX() + dir.x * ahead), net.minecraft.util.Mth.floor(getZ() + dir.z * ahead)));
            }
        }
        // A spirit isn't held by leaves: under or beside a tree it passes through the canopy (and only leaves).
        boolean leaves = false;
        for (BlockPos p : BlockPos.betweenClosed(blockPosition().offset(-1, -1, -1), blockPosition().offset(1, 2, 1))) {
            net.minecraft.world.level.block.state.BlockState st = sl.getBlockState(p);
            if (st.is(net.minecraft.tags.BlockTags.LEAVES)) leaves = true;
            else if (!st.getCollisionShape(sl, p).isEmpty()) {
                leaves = false;        // something solid is right here too: don't slip through that
                break;
            }
        }
        noPhysics = leaves;
        double wantY = ground + 2.5 + Math.sin(tickCount * 0.08) * 0.3;
        double vy = Math.max(-0.15, Math.min(0.3, (wantY - getY()) * 0.2));
        if (horizontalCollision) vy = Math.max(vy, 0.3);        // against something all the same: straight up and over
        if (wantY - getY() > 1.5) flat = flat.scale(0.35);      // slow down while it climbs
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.x * 0.6 + flat.x * 0.4, vy, v.z * 0.6 + flat.z * 0.4);
        if (flat.lengthSqr() > 1.0e-4) {
            float yaw = (float) (Math.atan2(flat.z, flat.x) * 180 / Math.PI) - 90;
            setYRot(yaw);
            yBodyRot = yaw;
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && random.nextInt(3) == 0) {
            level().addParticle(ParticleTypes.END_ROD, getRandomX(0.3), getY() + 0.3, getRandomZ(0.3), 0, -0.01, 0);
        }
    }

    private static void say(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    /** One that's leading someone stays put in the world. */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return leader == null;
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean hitByPlayer) {
        super.dropCustomDeathLoot(source, looting, hitByPlayer);
        if (random.nextBoolean()) spawnAtLocation(new ItemStack(Items.GLOWSTONE_DUST));
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ALLAY_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.ALLAY_DEATH; }

    @Override
    protected float getSoundVolume() { return 0.4f; }
}
