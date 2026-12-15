package com.avatarawakens.korraforge.ability.air;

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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * Pull things toward you with a current of air. Ported from ProjectKorra's AirSuction:
 * range 20, speed 25, pull 1.3, cooldown 0.5 s. The current starts where you aim and flows back to you.
 */
public class AirSuction extends ActiveAbility {
    public static final String NAME = "AirSuction";
    static final double RANGE = 20;
    static final double SPEED = 25;
    static final double PULL = 1.3;
    static final long COOLDOWN = 500;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Utility: pull creatures and items toward you. No damage.",
                    "Left click on a spot to pull everything between it and you toward you.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            AbilityManager.start(new AirSuction(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.getEyePosition(), SoundEvents.PHANTOM_FLAP, 0.5f, 0.8f);
        }
    }

    private Vec3 location;
    private final Set<Integer> affected = new HashSet<>();

    public AirSuction(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.location = Util.targetPoint(player, Scaling.of("Range", RANGE));
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        Vec3 home = player.getEyePosition();
        for (double moved = 0; moved < Scaling.of("Speed", SPEED) / 20.0; moved += 0.5) {
            Vec3 toHome = home.subtract(location);
            if (toHome.length() < 1.0) return false;
            Vec3 dir = toHome.normalize();
            location = location.add(dir.scale(0.5));
            if (Util.isSolid(level, BlockPos.containing(location))) return false;
            for (Entity e : level.getEntities(player, new AABB(location, location).inflate(1.0))) {
                if (e.isSpectator() || !affected.add(e.getId())) continue;
                Util.setVelocity(e, dir.scale(PULL).add(0, 0.2, 0));
                e.resetFallDistance();
            }
        }
        Util.particles(level, ParticleTypes.CLOUD, location, 6, 0.275, 0.0);
        return true;
    }
}
