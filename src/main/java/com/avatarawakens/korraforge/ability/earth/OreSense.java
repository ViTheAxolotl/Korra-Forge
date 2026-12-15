package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Shulker;

import java.util.ArrayList;
import java.util.List;

/**
 * OreSense (Avatar Awakens utility, unlocks at level 11): stand on earth and tap sneak to feel the ores around you.
 * Every ore within 8 blocks glows through the walls for 6 s. Only you can see the glow. Cooldown 15 s.
 * The glow is an invisible, glowing shulker outline sent only to you; nothing is added to the world.
 */
public class OreSense extends ActiveAbility {
    public static final String NAME = "OreSense";
    static final double RADIUS = 8;
    static final long DURATION = 6000;
    static final long COOLDOWN = 15_000;
    static final int MAX_SHOWN = 80;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Utility (gathering): feel the ores in the rock around you. Every ore nearby glows through the walls for a few seconds, for your eyes only.",
                    "Stand on earth and tap sneak. Shows ores within 8 blocks for 6 seconds.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, OreSense.class)) return;
            var level = player.serverLevel();
            if (Util.earthUnder(level, player) == null) {
                player.displayClientMessage(Component.literal("Stand on earth to feel the ores in it.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            int r = (int) Math.round(Scaling.of("Radius", RADIUS));
            BlockPos c = player.blockPosition();
            List<BlockPos> ores = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
                if (p.distSqr(c) <= r * r && Util.isOre(level.getBlockState(p))) {
                    ores.add(p.immutable());
                    if (ores.size() >= MAX_SHOWN) break;
                }
            }
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(level, player.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f, 0.6f);
            if (ores.isEmpty()) {
                player.displayClientMessage(Component.literal("You don't feel any ores nearby.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new OreSense(player, bp, ores));
            player.displayClientMessage(Component.literal("You feel " + ores.size() + " ore" + (ores.size() == 1 ? "" : "s") + " nearby.").withStyle(ChatFormatting.GREEN), true);
        }
    }

    private final int[] ids;

    public OreSense(ServerPlayer player, BendingPlayer bp, List<BlockPos> ores) {
        super(player, bp);
        ids = new int[ores.size()];
        for (int i = 0; i < ores.size(); i++) {
            BlockPos p = ores.get(i);
            Shulker marker = new Shulker(EntityType.SHULKER, level);
            marker.setPos(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            marker.setInvisible(true);
            marker.setGlowingTag(true);
            marker.setNoAi(true);
            marker.setSilent(true);
            ids[i] = marker.getId();
            player.connection.send(new ClientboundAddEntityPacket(marker));
            List<SynchedEntityData.DataValue<?>> data = marker.getEntityData().getNonDefaultValues();
            if (data != null) player.connection.send(new ClientboundSetEntityDataPacket(marker.getId(), data));
        }
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        return elapsed() < DURATION;
    }

    @Override
    public void onRemove() {
        if (!player.hasDisconnected()) player.connection.send(new ClientboundRemoveEntitiesPacket(ids));
    }
}
