package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Passives;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * EarthSurf (Avatar Awakens utility, unlocks at level 9): tap sneak while standing on earth to ride a rolling wave
 * of ground forward, fast, following your aim. It climbs one-block steps and rides down drops on its own. Tap sneak
 * again to stop. Up to 10 s; it also stops if you leave the earth for more than half a second. Cooldown 3 s after.
 * (It's tap to start and stop, not hold, because holding sneak stops Minecraft from letting you walk off an edge.)
 */
public class EarthSurf extends ActiveAbility {
    public static final String NAME = "EarthSurf";
    static final double SPEED = 0.65;
    static final long DURATION = 10_000;
    static final long COOLDOWN = 3000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Utility (movement): ride a rolling wave of earth across the ground, fast. Earth's way to travel far, where Catapult goes up.",
                    "Stand on earth and tap sneak to start surfing where you're looking. Tap sneak again to stop. Up to 10 seconds.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            EarthSurf active = AbilityManager.get(player, EarthSurf.class);
            if (active != null) {
                if (active.ticks > 3) AbilityManager.remove(active); // tap again to stop
                return;
            }
            if (bp.isOnCooldown(NAME)) return;
            if (Util.earthUnder(player.serverLevel(), player) == null) {
                player.displayClientMessage(Component.literal("Stand on earth to surf it.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new EarthSurf(player, bp));
            Util.sound(player.serverLevel(), player.position(), SoundEvents.ROOTED_DIRT_BREAK, 1.0f, 0.6f);
        }
    }

    private int offEarth;
    private int groundTicks;

    /** A one-block step in front of you, with room to stand on top of it. */
    private boolean stepAhead(Vec3 flat) {
        Vec3 side = new Vec3(-flat.z, 0, flat.x).scale(0.3);
        Vec3 base = player.position().add(0, 0.2, 0);
        for (double dist : new double[]{0.6, 0.95}) {
            for (int s = -1; s <= 1; s++) {
                Vec3 probe = base.add(flat.scale(dist)).add(side.scale(s));
                BlockPos ahead = BlockPos.containing(probe);
                if (Util.isSolid(level, ahead) && !Util.isSolid(level, ahead.above()) && !Util.isSolid(level, ahead.above(2))) return true;
            }
        }
        return player.horizontalCollision && !Util.isSolid(level, BlockPos.containing(player.position().add(flat.scale(0.8)).add(0, 1.2, 0)))
                && !Util.isSolid(level, BlockPos.containing(player.position().add(flat.scale(0.8)).add(0, 2.2, 0)));
    }

    public EarthSurf(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!stillBound(NAME) || player.isInWater() || elapsed() > Scaling.of("Duration", DURATION)) return false;
        BlockState ground = Util.earthUnder(level, player);
        if (ground == null) {
            if (++offEarth > 10) return false;
        } else {
            offEarth = 0;
        }
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1.0e-4) return true;
        flat = flat.normalize();
        double speed = Scaling.of("Speed", SPEED);
        double vy = player.getDeltaMovement().y;
        if (player.onGround()) groundTicks = 0;
        else groundTicks++;
        // Hop up one-block steps: look a little ahead from the middle and both front corners of your feet, so a
        // step is found whatever angle you meet it at.
        if (groundTicks <= 2 && vy < 0.3 && stepAhead(flat)) vy = 0.5;
        Util.setVelocity(player, new Vec3(flat.x * speed, vy, flat.z * speed));
        player.resetFallDistance();
        if (ground != null) {
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), player.position().subtract(flat.scale(0.6)), 6, 0.4, 0.05);
            if (ticks % 5 == 0) Util.sound(level, player.position(), SoundEvents.GRAVEL_STEP, 0.7f, 0.7f);
        }
        return true;
    }

    @Override
    public void onRemove() {
        Passives.safeLanding(player, 2000);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
