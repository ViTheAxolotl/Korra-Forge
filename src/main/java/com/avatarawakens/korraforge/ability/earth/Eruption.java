package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Eruption (Avatar Awakens, Lava, unlocks at level 14): tap sneak at the ground (within 15 blocks). After a half
 * second rumble, a magma geyser bursts out (radius 3): 3 hearts, 4 s of burning, and everyone is thrown up. The
 * ground there turns to magma for 10 s. Cooldown 10 s.
 */
public class Eruption extends ActiveAbility {
    public static final String NAME = "Eruption";
    static final double RANGE = 15;
    static final double RADIUS = 3;
    static final float DAMAGE = 6;
    static final double KNOCKBACK = 1.0;
    static final long CHARGE_TIME = 500;
    static final long COOLDOWN = 10_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.LAVA, "Area attack: a magma geyser bursts out of the ground, burning everyone nearby and throwing them into the air.",
                    "Look at the ground (earth or stone) and tap sneak. It erupts after a short rumble.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            BlockHitResult hit = Util.clip(player, Scaling.of("Range", RANGE), ClipContext.Fluid.NONE);
            if (hit.getType() == HitResult.Type.MISS || !Util.isEarthGround(player.serverLevel().getBlockState(hit.getBlockPos()))) {
                player.displayClientMessage(Component.literal("Look at earth or stone to erupt it.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new Eruption(player, bp, hit.getBlockPos()));
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    private final BlockPos ground;
    private final Vec3 centre;

    public Eruption(ServerPlayer player, BendingPlayer bp, BlockPos ground) {
        super(player, bp);
        this.ground = ground.immutable();
        this.centre = Vec3.atCenterOf(ground).add(0, 0.6, 0);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() < CHARGE_TIME) {
            Util.particles(level, ParticleTypes.LAVA, centre, 2, 0.8, 0.0);
            Util.particles(level, ParticleTypes.SMOKE, centre, 3, 0.8, 0.02);
            if (ticks % 4 == 0) Util.sound(level, centre, SoundEvents.LAVA_AMBIENT, 1.0f, 0.6f);
            return true;
        }
        erupt();
        return false;
    }

    private void erupt() {
        double r = Scaling.of("Radius", RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(r, 3, r),
                e -> e != player && e.isAlive() && !e.isSpectator() && e.position().distanceTo(centre) <= r + 1)) {
            Util.damage(e, player, DAMAGE);
            com.avatarawakens.korraforge.core.Util.ignite(e, 4);
            Vec3 v = e.getDeltaMovement();
            Util.setVelocity(e, new Vec3(v.x, Scaling.of("Knockback", KNOCKBACK), v.z));
        }
        // The ground turns to magma for a while (never under the bender's own feet).
        int ri = (int) Math.ceil(r - 1);
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-ri, -1, -ri), ground.offset(ri, 1, ri))) {
            if (p.distSqr(ground) > (r - 0.5) * (r - 0.5)) continue;
            if (!Util.isEarth(level.getBlockState(p)) || !level.getBlockState(p.above()).isAir() || TempBlocks.isTemp(level, p)) continue;
            if (player.getOnPos().equals(p)) continue;
            TempBlocks.place(level, p.immutable(), Blocks.MAGMA_BLOCK.defaultBlockState(), 10_000, player);
        }
        for (int i = 0; i < 4; i++) Util.particles(level, ParticleTypes.LAVA, centre.add(0, i * 0.8, 0), 6, 0.5, 0.0);
        Util.particles(level, ParticleTypes.FLAME, centre.add(0, 1, 0), 40, 1.0, 0.15);
        Util.particles(level, ParticleTypes.LARGE_SMOKE, centre.add(0, 2, 0), 15, 0.8, 0.05);
        Util.sound(level, centre, SoundEvents.GENERIC_EXPLODE, 1.0f, 0.6f);
        Util.sound(level, centre, SoundEvents.LAVA_POP, 1.5f, 0.8f);
    }
}
