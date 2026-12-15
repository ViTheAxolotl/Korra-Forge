package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.ability.water.WaterSpout;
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

/** Ride a column of air. Ported from ProjectKorra's AirSpout: height 16, toggled with a left click. */
public class AirSpout extends ActiveAbility {
    public static final String NAME = "AirSpout";
    static final int HEIGHT = 16;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Mobility: stand on a spout of air and hover above the ground.",
                    "Left click to start the spout, left click again to stop. You can move and fly up or down within its height.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            AirSpout existing = AbilityManager.get(player, AirSpout.class);
            if (existing != null) {
                AbilityManager.remove(existing);
                return;
            }
            if (player.isInWater()) return;
            AbilityManager.removeIf(player, AirScooter.class);
            AbilityManager.removeIf(player, WaterSpout.class);
            AbilityManager.start(new AirSpout(player, bp));
        }
    }

    public AirSpout(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        Flight.enable(player);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (player.isInWater()) return false;
        int ground = Util.groundBelow(level, player.blockPosition(), Scaling.of("Height", HEIGHT) + 2);
        if (ground == Integer.MIN_VALUE) return false;
        double top = ground + 1 + Scaling.of("Height", HEIGHT);
        if (player.getY() > top) {
            player.teleportTo(player.getX(), top, player.getZ());
        }
        Flight.enable(player);
        player.resetFallDistance();
        // The spout itself: a swirl of air from the ground up to your feet.
        double h = player.getY() - (ground + 1);
        for (double y = 0; y < h; y += 1.0) {
            double a = Math.toRadians((ticks * 30 + y * 40) % 360);
            Vec3 p = new Vec3(player.getX() + Math.cos(a) * 0.4, ground + 1 + y, player.getZ() + Math.sin(a) * 0.4);
            Util.particles(level, ParticleTypes.CLOUD, p, 1, 0.05, 0.0);
        }
        return true;
    }

    @Override
    public void onRemove() {
        Flight.disable(player);
    }
}
