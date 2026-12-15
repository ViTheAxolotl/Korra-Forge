package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

/**
 * Feel the earth for hidden caves. Ported from ProjectKorra's Tremorsense: radius 5, depth 10, cooldown 1 s.
 * The roofs of hollow spaces under you glow for a few seconds; only you can see the glow.
 */
public class Tremorsense extends ActiveAbility {
    public static final String NAME = "Tremorsense";
    static final int RADIUS = 5;
    static final int MAX_DEPTH = 10;
    static final long COOLDOWN = 1000;
    static final long SHOW_TIME = 4000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Utility: sense caves and hollow spaces beneath your feet.",
                    "Left click while standing on earth. Hollow spaces below you light up for a few seconds (only you see them).");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            if (Util.earthUnder(player.serverLevel(), player) == null) return;
            AbilityManager.removeIf(player, Tremorsense.class);
            AbilityManager.start(new Tremorsense(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    private final List<BlockPos> shown = new ArrayList<>();

    public Tremorsense(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        BlockPos feet = player.blockPosition();
        for (int dx = -Scaling.of("Radius", RADIUS); dx <= Scaling.of("Radius", RADIUS); dx++) {
            for (int dz = -Scaling.of("Radius", RADIUS); dz <= Scaling.of("Radius", RADIUS); dz++) {
                if (dx * dx + dz * dz > Scaling.of("Radius", RADIUS) * Scaling.of("Radius", RADIUS)) continue;
                // Walk down the column; mark each earth block that sits directly over open space.
                for (int dy = 1; dy <= MAX_DEPTH; dy++) {
                    BlockPos p = feet.offset(dx, -dy, dz);
                    if (Util.isEarth(level.getBlockState(p)) && level.getBlockState(p.below()).isAir()) {
                        shown.add(p.immutable());
                        player.connection.send(new ClientboundBlockUpdatePacket(p, Blocks.GLOWSTONE.defaultBlockState()));
                        break;
                    }
                }
            }
        }
        if (!shown.isEmpty()) Util.sound(level, player.position(), SoundEvents.STONE_STEP, 1.0f, 0.5f);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        return !shown.isEmpty() && elapsed() < SHOW_TIME;
    }

    @Override
    public void onRemove() {
        if (player.hasDisconnected()) return;
        for (BlockPos p : shown) player.connection.send(new ClientboundBlockUpdatePacket(p, level.getBlockState(p)));
    }
}
