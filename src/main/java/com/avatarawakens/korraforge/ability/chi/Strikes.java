package com.avatarawakens.korraforge.ability.chi;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * The chiblocker's punches and kicks, ported from ProjectKorra with its default values.
 * Each triggers when you hit a creature with the ability selected.
 */
public final class Strikes {
    private Strikes() {}

    /** QuickStrike: 3 extra damage and a 10% chance to block chi. Cooldown 1 s (Avatar Awakens balance). */
    public static class QuickStrike extends Ability {
        public static final String NAME = "QuickStrike";
        static final float DAMAGE = 3;
        static final double CHI_BLOCK_CHANCE = 10;
        static final long COOLDOWN = 1000;

        public QuickStrike() {
            super(NAME, Element.CHI, "Chi's quick jab: a fast strike with a short cooldown that can block the target's chi.",
                    "Punch a creature or player.");
        }

        @Override
        public void onHitEntity(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
            if (bp.isOnCooldown(NAME)) return;
            Util.damage(target, player, DAMAGE);
            ChiUtil.tryChiBlock(player, target, CHI_BLOCK_CHANCE);
            bp.addCooldown(NAME, COOLDOWN);
            Util.particles(player.serverLevel(), ParticleTypes.CRIT, target.getEyePosition(), 6, 0.2, 0.1);
        }
    }

    /** SwiftKick: while in the air, 5 extra damage, a kick back, and a 25% chance to block chi. Cooldown 3 s (Avatar Awakens balance). */
    public static class SwiftKick extends Ability {
        public static final String NAME = "SwiftKick";
        static final float DAMAGE = 5;
        static final double CHI_BLOCK_CHANCE = 25;
        static final long COOLDOWN = 3000;

        public SwiftKick() {
            super(NAME, Element.CHI, "Chi's heavy hit: a flying kick that hits hard, knocks back, and often blocks chi.",
                    "Jump, then hit a creature or player while you're in the air.");
        }

        @Override
        public void onHitEntity(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
            if (bp.isOnCooldown(NAME) || player.onGround()) return;
            Util.damage(target, player, DAMAGE);
            Vec3 push = target.position().subtract(player.position());
            push = new Vec3(push.x, 0, push.z);
            if (push.lengthSqr() > 1.0e-4) Util.setVelocity(target, push.normalize().scale(0.6).add(0, 0.3, 0));
            ChiUtil.tryChiBlock(player, target, CHI_BLOCK_CHANCE);
            bp.addCooldown(NAME, COOLDOWN);
            Util.particles(player.serverLevel(), ParticleTypes.SWEEP_ATTACK, target.getEyePosition(), 1, 0.0, 0.0);
        }
    }

    /** RapidPunch: a flurry of 4 punches, 2 damage each, 0.3 s apart. Cooldown 5 s (Avatar Awakens balance). */
    public static class RapidPunch extends Ability {
        public static final String NAME = "RapidPunch";
        static final float DAMAGE = 2;
        static final int PUNCHES = 4;
        static final long INTERVAL = 300;
        static final long COOLDOWN = 5000;

        public RapidPunch() {
            super(NAME, Element.CHI, "Burst: a rapid flurry of four punches on one target.",
                    "Punch a creature or player.");
        }

        @Override
        public void onHitEntity(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
            if (bp.isOnCooldown(NAME)) return;
            AbilityManager.start(new Flurry(player, bp, target));
            bp.addCooldown(NAME, COOLDOWN);
        }

        static class Flurry extends ActiveAbility {
            private final LivingEntity target;
            private int done;
            private long last;

            Flurry(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
                super(player, bp);
                this.target = target;
            }

            @Override
            public String name() { return NAME; }

            @Override
            public boolean tick() {
                if (!target.isAlive() || target.distanceTo(player) > 5) return false;
                if (System.currentTimeMillis() - last < INTERVAL) return true;
                last = System.currentTimeMillis();
                target.invulnerableTime = 0;
                Util.damage(target, player, DAMAGE);
                Util.particles(level, ParticleTypes.CRIT, target.getEyePosition(), 4, 0.2, 0.1);
                Util.sound(level, target.position(), SoundEvents.PLAYER_ATTACK_WEAK, 0.8f, 1.2f);
                return ++done < PUNCHES;
            }
        }
    }

    /** Paralyze: freeze a target in place for 2.5 s (players can't bend either). Cooldown 12 s (Avatar Awakens balance). */
    public static class Paralyze extends Ability {
        public static final String NAME = "Paralyze";
        static final long DURATION = 2500;
        static final long COOLDOWN = 12_000;

        public Paralyze() {
            super(NAME, Element.CHI, "Control: strike a nerve to freeze your target in place.",
                    "Punch a creature or player.");
        }

        @Override
        public void onHitEntity(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
            if (bp.isOnCooldown(NAME)) return;
            AbilityManager.start(new Paralyzed(player, bp, target));
            if (target instanceof ServerPlayer victim) ChiUtil.block(victim, Scaling.of("Duration", DURATION));
            // A paralyzed bending mob can't bend either (and Paralyzed holds it in place).
            if (target instanceof com.avatarawakens.korraforge.mob.BenderMob mob) mob.chiBlock(Math.max(3000, Scaling.of("Duration", DURATION)));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), target.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 0.6f);
        }

        public static class Paralyzed extends ActiveAbility {
            private final LivingEntity target;
            private final Vec3 pos;
            private final String abilityName;
            private final long duration;

            Paralyzed(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
                this(player, bp, target, NAME, DURATION);
            }

            /** Freeze a target in place for the given time (also used by the Immobilize combo). */
            public Paralyzed(ServerPlayer player, BendingPlayer bp, LivingEntity target, String abilityName, long duration) {
                super(player, bp);
                this.target = target;
                this.pos = target.position();
                this.abilityName = abilityName;
                this.duration = duration;
            }

            @Override
            public String name() { return abilityName; }

            @Override
            public boolean tick() {
                if (!target.isAlive() || elapsed() > Scaling.of("Duration", duration)) return false;
                Vec3 v = target.getDeltaMovement();
                if (Math.abs(target.getX() - pos.x) > 0.1 || Math.abs(target.getZ() - pos.z) > 0.1) {
                    target.teleportTo(pos.x, target.getY(), pos.z);
                }
                Util.setVelocity(target, new Vec3(0, Math.min(v.y, 0), 0));
                if (target instanceof Mob mob) mob.getNavigation().stop();
                if (ticks % 5 == 0) Util.particles(level, ParticleTypes.ENCHANTED_HIT, target.getEyePosition(), 3, 0.3, 0.0);
                return true;
            }
        }
    }
}
