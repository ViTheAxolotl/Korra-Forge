package com.avatarawakens.korraforge.core;

import com.avatarawakens.korraforge.KorraForge;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

/**
 * Detects left clicks in the air. The server never gets an event for these, so we watch for the
 * arm-swing packet on the player's connection (the same thing Spigot's PlayerAnimationEvent uses).
 * This needs no mixins and nothing installed on the client.
 */
public final class SwingListener extends ChannelInboundHandlerAdapter {
    private static final String NAME = "korraforge_swing";
    private final ServerPlayer player;

    private SwingListener(ServerPlayer player) {
        this.player = player;
    }

    public static void inject(ServerPlayer player) {
        try {
            Channel channel = player.connection.connection.channel();
            channel.eventLoop().execute(() -> {
                try {
                    if (channel.pipeline().get(NAME) == null && channel.pipeline().get("packet_handler") != null) {
                        channel.pipeline().addBefore("packet_handler", NAME, new SwingListener(player));
                    }
                } catch (Exception ex) {
                    KorraForge.LOGGER.warn("Could not watch left clicks for {}: {}", player.getName().getString(), ex.toString());
                }
            });
        } catch (Exception ex) {
            KorraForge.LOGGER.warn("Could not watch left clicks for {}: {}", player.getName().getString(), ex.toString());
        }
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (msg instanceof ServerboundSwingPacket swing && swing.getHand() == InteractionHand.MAIN_HAND) {
            var server = player.getServer();
            if (server != null) {
                // Look the player up again: after death/respawn the connection is reused with a new player object.
                var id = player.getUUID();
                server.execute(() -> {
                    ServerPlayer current = server.getPlayerList().getPlayer(id);
                    if (current != null) BendingEvents.handleLeftClick(current);
                });
            }
        }
        super.channelRead(ctx, msg);
    }
}
