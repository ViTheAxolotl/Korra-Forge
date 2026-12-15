package com.avatarawakens.korraforge.ability.dual;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Fog Bank (Water + Air, dual): left click to roll a cold, thick fog onto the spot you're looking at (radius 5, up to
 * 20 blocks away) for 10 seconds. Everyone else inside slowly freezes, like standing in powder snow: they slow down and
 * take cold damage once they're frozen through. It also puts out fires and fiery creatures. Cooldown 22 s.
 */
public class FogBank extends ActiveAbility {
    public static final String NAME = "FogBank";
    static final double RANGE = 20;
    static final double RADIUS = 5;
    static final long DURATION = 10_000;
    static final long COOLDOWN = 22_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, Element.AIR, "Weather (Water + Air): a cold, thick fog that slowly freezes everyone caught in it and puts out fires.",
                    "Left click where you want the fog. It lasts 10 seconds. Everyone in it chills like they're in powder snow, you too.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            Vec3 at = Util.targetPoint(player, Scaling.of("Range", RANGE));
            AbilityManager.start(new FogBank(player, bp, at));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), at, SoundEvents.POWDER_SNOW_PLACE, 1.4f, 0.6f);
        }
    }

    private final Vec3 centre;
    private final double radius;
    private final int maxTicks;

    public FogBank(ServerPlayer player, BendingPlayer bp, Vec3 centre) {
        super(player, bp);
        this.centre = centre.add(0, 0.5, 0);
        this.radius = Scaling.of("Radius", RADIUS);
        this.maxTicks = (int) (Math.min(Scaling.of("Duration", DURATION), DURATION * 3) / 50);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (ticks >= maxTicks) return false;
        Util.particles(level, ParticleTypes.CLOUD, centre.add(0, 1, 0), 12, radius * 0.55, 0.005);
        Util.particles(level, ParticleTypes.SNOWFLAKE, centre.add(0, 1, 0), 4, radius * 0.5, 0.01);
        // Everyone inside, the caster too (it is a fog: it does not pick sides).
        double reach = radius + 0.6;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(centre, centre).inflate(reach, Math.max(2.0, reach), reach),
                en -> en.isAlive() && !en.isSpectator() && en.position().distanceToSqr(centre) <= reach * reach)) {
            e.clearFire();
            if (!e.canFreeze()) continue;
            // Powder snow's chill: the freeze meter climbs while they stay in it (slowing them), and bites once it's full.
            // (+4 a tick: the game takes 2 back every tick outside powder snow, so this nets +2.)
            e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 20, e.getTicksFrozen() + 4));
        }
        if (ticks % 20 == 0) douse();
        return true;
    }

    /** Put out fires in the fog. */
    private void douse() {
        int r = (int) Math.ceil(radius);
        BlockPos c = BlockPos.containing(centre);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -2, -r), c.offset(r, 3, r))) {
            if (p.distSqr(c) > radius * radius) continue;
            var s = level.getBlockState(p);
            if (s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE)) level.removeBlock(p, false);
        }
    }
}
