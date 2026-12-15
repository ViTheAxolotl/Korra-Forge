package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Trap a target in the ground. Ported from ProjectKorra's EarthGrab: left click sends a ripple along the
 * ground (range 14) that traps the first creature it reaches; the trap breaks after 3 hits on it
 * (or after 5 s). Hold sneak to drag the creature you're looking at toward you (speed 0.8). Cooldown 5 s.
 */
public class EarthGrab extends ActiveAbility {
    public static final String NAME = "EarthGrab";
    static final double RANGE = 14;
    static final double DRAG_SPEED = 0.8;
    static final long COOLDOWN = 5000;
    static final int TRAP_HP = 3;
    static final long TRAP_MAX_TIME = 5000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Control: trap an enemy in the earth, or drag them to you across the ground.",
                    "Left click to send a ripple along the ground that traps the first creature it reaches. Hold sneak while looking at a creature to drag it to you.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            AbilityManager.start(new EarthGrab(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (AbilityManager.has(player, Drag.class)) return;
            LivingEntity target = Util.targetEntity(player, Scaling.of("Range", RANGE));
            if (target != null && target.onGround()) AbilityManager.start(new Drag(player, bp, target));
        }
    }

    /** The ripple travelling along the ground. */
    private Vec3 location;
    private final Vec3 direction;

    public EarthGrab(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        Vec3 look = player.getLookAngle();
        this.direction = new Vec3(look.x, 0, look.z).normalize();
        this.location = player.position();
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        for (int i = 0; i < 2; i++) {
            location = location.add(direction);
            if (location.distanceToSqr(player.position()) > Scaling.of("Range", RANGE) * Scaling.of("Range", RANGE)) return false;
            int ground = Util.groundBelow(level, BlockPos.containing(location).above(2), 5);
            if (ground == Integer.MIN_VALUE) return false;
            BlockState s = level.getBlockState(new BlockPos(BlockPos.containing(location).getX(), ground, BlockPos.containing(location).getZ()));
            if (!Util.isEarth(s)) return false;
            location = new Vec3(location.x, ground + 1, location.z);
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, s), location, 8, 0.3, 0.05);
            for (LivingEntity e : Util.livingAround(level, location.add(0, 0.5, 0), 0.8, player)) {
                AbilityManager.start(new Trap(player, bp, e, s));
                Util.sound(level, location, SoundEvents.GRAVEL_PLACE, 1.0f, 0.6f);
                return false;
            }
        }
        return true;
    }

    /** Holds a creature in place until the trap is broken. */
    public static class Trap extends ActiveAbility {
        private final LivingEntity target;
        private final BlockState earth;
        private final Vec3 pos;
        private float lastHealth;
        private int hits;

        Trap(ServerPlayer player, BendingPlayer bp, LivingEntity target, BlockState earth) {
            super(player, bp);
            this.target = target;
            this.earth = earth;
            this.pos = target.position();
            this.lastHealth = target.getHealth();
        }

        @Override
        public String name() { return NAME; }

        @Override
        public boolean tick() {
            if (!target.isAlive() || elapsed() > TRAP_MAX_TIME) return false;
            if (target.getHealth() < lastHealth) hits++;
            lastHealth = target.getHealth();
            if (hits >= TRAP_HP) return false;
            target.teleportTo(pos.x, pos.y, pos.z);
            Util.setVelocity(target, Vec3.ZERO);
            if (target instanceof Mob mob) mob.getNavigation().stop();
            if (ticks % 5 == 0) Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), pos.add(0, 0.4, 0), 6, 0.3, 0.0);
            return true;
        }

        @Override
        public void onRemove() {
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), pos.add(0, 0.5, 0), 25, 0.4, 0.1);
        }
    }

    /** Dragging a creature toward you along the ground while you hold sneak. */
    public static class Drag extends ActiveAbility {
        private final LivingEntity target;

        Drag(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
            super(player, bp);
            this.target = target;
        }

        @Override
        public String name() { return NAME; }

        @Override
        public boolean tick() {
            if (!player.isShiftKeyDown() || !stillBound(NAME) || !target.isAlive()) return false;
            Vec3 to = player.position().subtract(target.position());
            to = new Vec3(to.x, 0, to.z);
            if (to.length() < 1.5 || to.length() > Scaling.of("Range", RANGE) + 4) return false;
            BlockState under = level.getBlockState(target.blockPosition().below());
            if (!Util.isEarth(under)) return false;
            Util.setVelocity(target, to.normalize().scale(DRAG_SPEED * 0.5).add(0, target.getDeltaMovement().y, 0));
            if (ticks % 3 == 0) Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, under), target.position(), 5, 0.3, 0.05);
            return true;
        }
    }
}
