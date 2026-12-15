package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.FakeBlocks;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Fissure (Avatar Awakens original): tap sneak to send a crack racing along the ground in a straight line, up to
 * 15 blocks. When it reaches an enemy, a spike of earth bursts up under them: 2 hearts, launched, slowed for 2 s.
 * Cooldown 5 s. The spike is only for show, so nothing in the world is changed.
 */
public class Fissure extends ActiveAbility {
    public static final String NAME = "Fissure";
    static final double RANGE = 15;
    static final float DAMAGE = 4;
    static final double KNOCKBACK = 0.9;
    static final long COOLDOWN = 5000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Line attack: send a crack racing along the ground that bursts up under the first enemy it reaches, launching and slowing them.",
                    "Stand on earth and tap sneak. The crack runs along the ground in the direction you're looking.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            if (Util.earthUnder(player.serverLevel(), player) == null) {
                player.displayClientMessage(Component.literal("Stand on earth to open a fissure.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new Fissure(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.STONE_BREAK, 1.0f, 0.5f);
        }
    }

    private final Vec3 direction;
    private Vec3 location;
    private double travelled;

    public Fissure(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        this.direction = flat.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : flat.normalize();
        this.location = player.position();
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        for (int step = 0; step < 2; step++) {
            location = location.add(direction);
            travelled += 1;
            if (travelled > Scaling.of("Range", RANGE)) return false;
            // Follow the ground up and down small slopes.
            BlockPos top = null;
            BlockPos at = BlockPos.containing(location);
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos q = at.above(dy);
                if (Util.isSolid(level, q) && !Util.isSolid(level, q.above())) {
                    top = q;
                    break;
                }
            }
            if (top == null) return false;
            BlockState ground = level.getBlockState(top);
            if (!Util.isEarthGround(ground)) return false;
            location = new Vec3(location.x, top.getY() + 1, location.z);
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), location, 8, 0.3, 0.05);
            for (LivingEntity e : Util.livingAround(level, location, 1.0, player)) {
                burst(e, top, ground);
                return false;
            }
        }
        if (ticks % 3 == 0) Util.sound(level, location, SoundEvents.GRAVEL_BREAK, 0.6f, 0.6f);
        return true;
    }

    private void burst(LivingEntity e, BlockPos ground, BlockState earth) {
        Util.damage(e, player, DAMAGE);
        Util.setVelocity(e, new Vec3(e.getDeltaMovement().x, Scaling.of("Knockback", KNOCKBACK), e.getDeltaMovement().z));
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
        for (int y = 1; y <= 2; y++) {
            BlockPos p = ground.above(y);
            if (level.getBlockState(p).isAir()) FakeBlocks.show(level, p, earth, 500);
        }
        Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), e.position(), 25, 0.4, 0.15);
        Util.sound(level, e.position(), SoundEvents.STONE_BREAK, 1.2f, 0.6f);
    }
}
