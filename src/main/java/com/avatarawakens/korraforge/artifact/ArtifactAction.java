package com.avatarawakens.korraforge.artifact;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: equip an artifact (Ctrl + right-click), or "I'm flying/surfing" (no fall damage). */
public record ArtifactAction(int action, int arg) {
    public static final int EQUIP = 0, MOVING = 2;

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(action);
        buf.writeVarInt(arg);
    }

    public static ArtifactAction decode(FriendlyByteBuf buf) {
        return new ArtifactAction(buf.readVarInt(), buf.readVarInt());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        if (p == null) return;
        switch (action) {
            case EQUIP -> Artifacts.equip(p, arg == 1 ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
            case MOVING -> Artifacts.moving(p);
            default -> {}
        }
    }
}
