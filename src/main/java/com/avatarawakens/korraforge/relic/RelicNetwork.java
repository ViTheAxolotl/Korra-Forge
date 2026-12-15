package com.avatarawakens.korraforge.relic;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: the Sky Charm's double jump happened (so the fall before it doesn't count). */
public record RelicNetwork(int unused) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(unused);
    }

    public static RelicNetwork decode(FriendlyByteBuf buf) {
        return new RelicNetwork(buf.readVarInt());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        if (p != null && Relics.has(p, SpecialRelic.SKY_CHARM)) p.fallDistance = 0;
    }
}
