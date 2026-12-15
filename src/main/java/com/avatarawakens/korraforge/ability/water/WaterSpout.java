package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.ability.air.AirScooter;
import com.avatarawakens.korraforge.ability.air.AirSpout;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Flight;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Ride a column of water. Ported from ProjectKorra's WaterSpout: height 16 above the water below you,
 * toggled with a left click. You must be over water to start and to keep it going.
 */
public class WaterSpout extends ActiveAbility {
    public static final String NAME = "WaterSpout";
    static final int HEIGHT = 16;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, "Raise a spout of water beneath you and ride on top of it.",
                    "Over water, left click to rise up on a spout. Left click again to stop. Move and fly up or down within its height.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            WaterSpout existing = AbilityManager.get(player, WaterSpout.class);
            if (existing != null) {
                AbilityManager.remove(existing);
                return;
            }
            if (Util.waterBelow(player.serverLevel(), player.blockPosition(), Scaling.of("Height", HEIGHT) + 1) == Integer.MIN_VALUE) return;
            AbilityManager.removeIf(player, AirSpout.class);
            AbilityManager.removeIf(player, AirScooter.class);
            AbilityManager.start(new WaterSpout(player, bp));
        }
    }

    public WaterSpout(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        Flight.enable(player);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        int water = Util.waterBelow(level, player.blockPosition(), Scaling.of("Height", HEIGHT) + 2);
        if (water == Integer.MIN_VALUE) return false;
        double top = water + 1 + Scaling.of("Height", HEIGHT);
        if (player.getY() > top) player.teleportTo(player.getX(), top, player.getZ());
        Flight.enable(player);
        player.resetFallDistance();
        player.clearFire();
        double h = player.getY() - (water + 1);
        for (double y = 0; y < h; y += 0.8) {
            double a = Math.toRadians((ticks * 30 + y * 50) % 360);
            Vec3 p = new Vec3(player.getX() + Math.cos(a) * 0.35, water + 1 + y, player.getZ() + Math.sin(a) * 0.35);
            Util.particles(level, ParticleTypes.SPLASH, p, 2, 0.05, 0.0);
            if (ticks % 3 == 0) Util.particles(level, ParticleTypes.BUBBLE_POP, p, 1, 0.1, 0.0);
        }
        return true;
    }

    @Override
    public void onRemove() {
        Flight.disable(player);
    }
}
