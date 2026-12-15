package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.FakeBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * ProjectKorra's WaterReturn (bottlebending): when a water move ends, the water flies back to you and refills an
 * empty glass bottle. Only one at a time, range 30, one block per tick. Visual only: the water is never placed.
 */
public class WaterReturn extends ActiveAbility {
    public static final String NAME = "WaterReturn";
    static final double RANGE = 30;

    private Vec3 location;
    private BlockPos shown;

    private WaterReturn(ServerPlayer player, BendingPlayer bp, Vec3 from) {
        super(player, bp);
        this.location = from;
    }

    /** Send water back from here if the player has an empty bottle to fill. */
    public static void start(ServerPlayer player, BendingPlayer bp, Vec3 from) {
        if (from == null || player.hasDisconnected() || !player.isAlive()) return;
        if (AbilityManager.has(player, WaterReturn.class) || !WaterUtil.hasEmptyBottle(player)) return;
        if (from.distanceTo(player.getEyePosition()) > RANGE) return;
        AbilityManager.start(new WaterReturn(player, bp, from));
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!WaterUtil.hasEmptyBottle(player)) return false;
        Vec3 eye = player.getEyePosition();
        if (location.distanceTo(eye) > RANGE) return false;
        if (location.distanceTo(eye) <= 1.5) {
            WaterUtil.fillBottle(player);
            Util.sound(level, eye, SoundEvents.BOTTLE_FILL, 0.6f, 1.0f);
            return false;
        }
        location = location.add(eye.subtract(location).normalize());
        BlockPos p = BlockPos.containing(location);
        if (Util.isSolid(level, p)) return false;
        if (!p.equals(shown)) {
            if (shown != null) FakeBlocks.hide(level, shown);
            shown = WaterUtil.showWater(level, p, 200, player) ? p : null;
        }
        return true;
    }

    @Override
    public void onRemove() {
        if (shown != null) FakeBlocks.hide(level, shown);
    }
}
