package com.avatarawakens.korraforge.ability.chi;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Chiblocker abilities that don't need a punch: HighJump and Smokescreen. */
public final class Movement {
    private Movement() {}

    /** HighJump: leap straight up (vertical speed 1.3). Cooldown 3 s. */
    public static class HighJump extends Ability {
        public static final String NAME = "HighJump";
        static final double HEIGHT = 1.3;
        static final long COOLDOWN = 3000;

        public HighJump() {
            super(NAME, Element.CHI, "Mobility: leap high into the air.", "Left click to jump.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            Vec3 v = player.getDeltaMovement();
            Util.setVelocity(player, new Vec3(v.x, Scaling.of("Height", HEIGHT), v.z));
            bp.addCooldown(NAME, COOLDOWN);
            Util.particles(player.serverLevel(), ParticleTypes.POOF, player.position(), 6, 0.3, 0.02);
        }
    }

    /**
     * Smokescreen: throw a smoke bomb that blinds everyone within 4 blocks of where it lands for 12 s.
     * Cooldown 25 s.
     */
    public static class Smokescreen extends Ability {
        public static final String NAME = "Smokescreen";
        static final double RADIUS = 4;
        static final int BLIND_SECONDS = 12;
        static final long COOLDOWN = 15_000;

        public Smokescreen() {
            super(NAME, Element.CHI, "Utility: a smoke bomb that blinds everyone caught in its cloud.",
                    "Left click to throw the smoke bomb.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            AbilityManager.start(new Bomb(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.SNOWBALL_THROW, 0.8f, 0.6f);
        }

        static class Bomb extends ActiveAbility {
            private Vec3 location;
            private Vec3 velocity;
            private int cloudTicks = -1;

            Bomb(ServerPlayer player, BendingPlayer bp) {
                super(player, bp);
                this.location = player.getEyePosition();
                this.velocity = player.getLookAngle().scale(1.5);
            }

            @Override
            public String name() { return NAME; }

            @Override
            public boolean tick() {
                if (cloudTicks >= 0) {
                    // The cloud lingers briefly so it reads clearly.
                    Util.particles(level, ParticleTypes.LARGE_SMOKE, location, 25, Scaling.of("Radius", RADIUS) * 0.5, 0.01);
                    return ++cloudTicks < 40;
                }
                for (int i = 0; i < 3; i++) {
                    location = location.add(velocity.scale(1.0 / 3));
                    boolean hitBlock = Util.isSolid(level, BlockPos.containing(location));
                    boolean hitEntity = !Util.livingAround(level, location, 0.3, player).isEmpty();
                    if (hitBlock || hitEntity || ticks > 100) {
                        burst();
                        return true;
                    }
                }
                velocity = velocity.add(0, -0.05, 0);
                Util.particles(level, ParticleTypes.SMOKE, location, 2, 0.05, 0.0);
                return true;
            }

            private void burst() {
                cloudTicks = 0;
                Util.sound(level, location, SoundEvents.FIRE_EXTINGUISH, 1.0f, 0.5f);
                for (LivingEntity e : Util.livingAround(level, location, Scaling.of("Radius", RADIUS), player)) {
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND_SECONDS * 20, 0));
                }
            }
        }
    }
}
