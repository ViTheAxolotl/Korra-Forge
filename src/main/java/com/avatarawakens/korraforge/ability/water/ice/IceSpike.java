package com.avatarawakens.korraforge.ability.water.ice;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Ported from ProjectKorra's IceSpike (pillar, field and blast):
 * Pillar: left click on ice (or at someone standing on ice) within 20 blocks to thrust a 6-block spike up out of it.
 *   Damage 2, push 0.7 upward, slows (Slowness III, 3.5 s). Cooldown 2 s.
 * Field: tap sneak while not looking at ice/water/snow to make spikes burst up under everyone standing on ice
 *   within 6 blocks. Damage 2, knockup 1. Cooldown 2 s.
 * Blast: tap sneak while looking at ice, snow or water to select it, then left click to shoot an icy shard.
 *   Range 20, damage 1, slows. Cooldown 0.5 s.
 */
public final class IceSpike {
    public static final String NAME = "IceSpike";
    static final double RANGE = 20;
    static final long COOLDOWN = 3000;
    static final long FIELD_COOLDOWN = 4000;
    static final float DAMAGE = 6;
    static final double PUSH = 0.7;
    static final int HEIGHT = 6;
    static final int SLOW_AMPLIFIER = 2;
    static final int SLOW_TICKS = 70;
    static final long SLOW_COOLDOWN = 5000;
    static final long PILLAR_REVERT = 5000;
    static final double FIELD_RADIUS = 6;
    static final float FIELD_DAMAGE = 3;
    static final double FIELD_KNOCKUP = 1;
    static final String FIELD_COOLDOWN_KEY = NAME + "Field";
    static final String BLAST_COOLDOWN_KEY = NAME + "Blast";
    static final long BLAST_COOLDOWN = 500;
    static final IceProjectile.Stats BLAST = new IceProjectile.Stats(BLAST_COOLDOWN_KEY, 20, 20, 1, 1.0, 2.5, SLOW_AMPLIFIER, SLOW_TICKS, SLOW_COOLDOWN);

    private IceSpike() {}

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.ICE, "Burst damage: impale a target with a spike of ice that launches and slows them, hit everyone around you with a field of spikes, or shoot quick icy shards.",
                    "Left click on ice (or someone standing on ice) to raise a spike under it. Tap sneak at ice, snow or water to select it and left click to shoot a shard. Tap sneak without looking at a source to make spikes burst under everyone near you who stands on ice.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            ServerLevel level = player.serverLevel();
            BlockHitResult hit = Util.clip(player, BLAST.selectRange, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() != HitResult.Type.MISS && IceUtil.isIceSource(level, hit.getBlockPos())) {
                for (IceProjectile old : AbilityManager.getAll(player, IceProjectile.class)) {
                    if (!old.isLaunched() && old.name().equals(BLAST_COOLDOWN_KEY)) AbilityManager.remove(old);
                }
                AbilityManager.start(new IceProjectile(player, bp, BLAST, hit.getBlockPos().immutable()));
                return;
            }
            if (!bp.isOnCooldown(FIELD_COOLDOWN_KEY)) field(player, bp);
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            for (IceProjectile p : AbilityManager.getAll(player, IceProjectile.class)) {
                if (!p.isLaunched() && p.name().equals(BLAST_COOLDOWN_KEY)) {
                    if (bp.isOnCooldown(BLAST_COOLDOWN_KEY)) return;
                    p.launch();
                    bp.addCooldown(BLAST_COOLDOWN_KEY, BLAST_COOLDOWN);
                    return;
                }
            }
            if (bp.isOnCooldown(NAME)) return;
            ServerLevel level = player.serverLevel();
            BlockPos base = null;
            LivingEntity target = Util.targetEntity(player, Scaling.of("Range", RANGE));
            if (target != null && IceUtil.isIce(level.getBlockState(target.blockPosition().below()))) {
                base = target.blockPosition().below();
            } else {
                BlockHitResult hit = Util.clip(player, Scaling.of("Range", RANGE), ClipContext.Fluid.NONE);
                if (hit.getType() != HitResult.Type.MISS && IceUtil.isIce(level.getBlockState(hit.getBlockPos()))) base = hit.getBlockPos();
            }
            if (base == null) {
                player.displayClientMessage(Component.literal("Look at ice to raise a spike.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new Pillar(player, bp, base.immutable(), Scaling.of("Height", HEIGHT), DAMAGE, PUSH));
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    static void field(ServerPlayer player, BendingPlayer bp) {
        ServerLevel level = player.serverLevel();
        List<LivingEntity> targets = new ArrayList<>();
        for (LivingEntity e : Util.livingAround(level, player.position(), FIELD_RADIUS, player)) {
            if (e.distanceTo(player) <= FIELD_RADIUS && e.onGround() && IceUtil.isIceSource(level, e.blockPosition().below())) targets.add(e);
        }
        // Spikes also burst up out of a few random ice blocks around you, like ProjectKorra's field.
        List<BlockPos> ice = new ArrayList<>();
        BlockPos c = player.blockPosition();
        int r = (int) FIELD_RADIUS;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -3, -r), c.offset(r, 1, r))) {
            if (p.distSqr(c) <= FIELD_RADIUS * FIELD_RADIUS && IceUtil.isIce(level.getBlockState(p)) && level.getBlockState(p.above()).isAir()
                    && Math.abs(p.getX() - c.getX()) + Math.abs(p.getZ() - c.getZ()) > 1) {
                ice.add(p.immutable());
            }
        }
        if (targets.isEmpty() && ice.isEmpty()) {
            player.displayClientMessage(Component.literal("There's no ice around you to raise spikes from.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        for (LivingEntity e : targets) {
            AbilityManager.start(new Pillar(player, bp, e.blockPosition().below().immutable(), 2, FIELD_DAMAGE, FIELD_KNOCKUP));
        }
        java.util.Collections.shuffle(ice);
        for (int i = 0; i < Math.min(5, ice.size()); i++) AbilityManager.start(new Pillar(player, bp, ice.get(i), 2, FIELD_DAMAGE, FIELD_KNOCKUP));
        bp.addCooldown(FIELD_COOLDOWN_KEY, FIELD_COOLDOWN);
        Util.sound(level, player.position(), SoundEvents.GLASS_PLACE, 1.0f, 0.6f);
    }

    /** A column of ice that grows up out of a block, pushing up and hurting whatever is above. */
    static class Pillar extends ActiveAbility {
        private final BlockPos base;
        private final int height;
        private final float damage;
        private final double push;
        private int grown;
        private final Set<Integer> hit = new HashSet<>();

        Pillar(ServerPlayer player, BendingPlayer bp, BlockPos base, int height, float damage, double push) {
            super(player, bp);
            this.base = base;
            this.height = height;
            this.damage = damage;
            this.push = push;
        }

        @Override
        public String name() { return NAME; }

        @Override
        public boolean tick() {
            // Speed 25: a little over one block per tick.
            for (int i = 0; i < 2 && grown < height; i++) {
                BlockPos next = base.above(grown + 1);
                if (!level.getBlockState(next).canBeReplaced() && !TempBlocks.isTemp(level, next)) return false;
                AABB box = new AABB(next).expandTowards(0, 1.5, 0);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive())) {
                    if (hit.add(e.getId())) {
                        Util.damage(e, player, damage);
                        IceUtil.slow(e, SLOW_AMPLIFIER, SLOW_TICKS, SLOW_COOLDOWN);
                    }
                    Util.setVelocity(e, new Vec3(e.getDeltaMovement().x, push, e.getDeltaMovement().z));
                }
                if (!TempBlocks.place(level, next, Blocks.PACKED_ICE.defaultBlockState(), PILLAR_REVERT, player)) return false;
                grown++;
                if (grown == 1) Util.sound(level, Vec3.atCenterOf(next), SoundEvents.GLASS_PLACE, 1.0f, 0.8f);
                Util.particles(level, ParticleTypes.SNOWFLAKE, Vec3.atCenterOf(next), 4, 0.4, 0.02);
            }
            return grown < height;
        }
    }
}
