package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Fire a focused beam of explosive energy. Ported from ProjectKorra's Combustion: tap sneak to send it, it explodes
 * on impact or when you left click. Range 35, speed 25 blocks/s, damage 4 within radius 4, explosive power 2,
 * cooldown 10 s. Like ProjectKorra's default it never breaks blocks. Taking damage while the beam is in the air
 * makes it blow up early, as in ProjectKorra.
 */
public class Combustion extends ActiveAbility {
    public static final String NAME = "Combustion";
    static final long COOLDOWN = 12_000;
    static final float DAMAGE = 10;
    static final double RADIUS = 4;
    static final double RANGE = 35;
    static final double SPEED = 25;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.COMBUSTION, "Sniper: a long-range explosive beam that hits extremely hard. Long cooldown.",
                    "Tap sneak to send a combustion beam where you're looking. It explodes when it hits something, or when you left click.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Combustion.class)) return;
            AbilityManager.start(new Combustion(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            Combustion c = AbilityManager.get(player, Combustion.class);
            if (c != null) c.explodeNext = true;
        }
    }

    private final Vec3 origin;
    private final Vec3 direction;
    private Vec3 location;
    private final float startHealth;
    boolean explodeNext;

    public Combustion(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.origin = player.getEyePosition();
        this.direction = player.getLookAngle();
        this.location = origin;
        this.startHealth = player.getHealth();
        Util.sound(level, origin, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f, 0.5f);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (explodeNext || player.getHealth() < startHealth) {
            explode();
            return false;
        }
        double step = Scaling.of("Speed", SPEED) / 20.0;
        for (double moved = 0; moved < step; moved += 0.5) {
            location = location.add(direction.scale(0.5));
            if (location.distanceTo(origin) > Scaling.of("Range", RANGE)) return false;
            BlockPos pos = BlockPos.containing(location);
            if (Util.isSolid(level, pos) || level.getBlockState(pos).liquid()
                    || !Util.livingAround(level, location, 0.6, player).isEmpty()) {
                explode();
                return false;
            }
        }
        Util.particles(level, ParticleTypes.FIREWORK, location, 2, 0.05, 0.0);
        Util.particles(level, ParticleTypes.SMOKE, location, 1, 0.05, 0.0);
        if (ticks % 4 == 0) Util.sound(level, location, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.4f, 0.4f);
        return true;
    }

    private void explode() {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(location, location).inflate(Scaling.of("Radius", RADIUS)),
                e -> e != player && e.isAlive() && !e.isSpectator() && e.position().add(0, e.getBbHeight() / 2, 0).distanceTo(location) < Scaling.of("Radius", RADIUS))) {
            Util.damage(e, player, DAMAGE);
            Vec3 push = e.position().subtract(location).normalize().scale(0.8).add(0, 0.3, 0);
            Util.setVelocity(e, push);
        }
        // Visual explosion only: the damage above is ProjectKorra's, and blocks are never broken.
        Util.particles(level, ParticleTypes.EXPLOSION_EMITTER, location, 1, 0.0, 0.0);
        Util.particles(level, ParticleTypes.FLAME, location, 30, 1.0, 0.1);
        Util.sound(level, location, SoundEvents.GENERIC_EXPLODE, 1.5f, 0.9f);
    }
}
