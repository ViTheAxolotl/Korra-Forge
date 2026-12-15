package com.avatarawakens.korraforge.team;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** The Team page's messages (2.15.0). */
public final class TeamNetwork {
    private TeamNetwork() {}

    /** Your team as the client sees it: leader UUID ("" if none), dot color, members "uuid|name", and a pending invite. */
    public record TeamSync(String leader, int color, List<String> members, String inviteFrom) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUtf(leader, 64);
            buf.writeInt(color);
            buf.writeVarInt(members.size());
            for (String m : members) buf.writeUtf(m, 128);
            buf.writeUtf(inviteFrom, 64);
        }

        public static TeamSync decode(FriendlyByteBuf buf) {
            String leader = buf.readUtf(64);
            int color = buf.readInt();
            int n = Math.min(buf.readVarInt(), 64);
            List<String> members = new ArrayList<>();
            for (int i = 0; i < n; i++) members.add(buf.readUtf(128));
            return new TeamSync(leader, color, members, buf.readUtf(64));
        }

        public void handle(Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.avatarawakens.korraforge.client.TeamClient.apply(this));
        }
    }

    /** A click on the Team page. arg is a player UUID for INVITE and KICK. */
    public record TeamAction(int action, String arg) {
        public static final int REQUEST = 0, INVITE = 1, KICK = 2, LEAVE = 3, ACCEPT = 4, DECLINE = 5;

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(action);
            buf.writeUtf(arg, 64);
        }

        public static TeamAction decode(FriendlyByteBuf buf) {
            return new TeamAction(buf.readVarInt(), buf.readUtf(64));
        }

        public void handle(Supplier<NetworkEvent.Context> ctx) {
            {
                ServerPlayer p = ctx.get().getSender();
                if (p == null) return;
                UUID target = null;
                try {
                    if (!arg.isEmpty()) target = UUID.fromString(arg);
                } catch (IllegalArgumentException ignored) {
                }
                switch (action) {
                    case REQUEST -> Teams.sync(p);
                    case INVITE -> {
                        ServerPlayer to = target == null ? null : p.server.getPlayerList().getPlayer(target);
                        if (to != null) Teams.invite(p, to);
                    }
                    case KICK -> {
                        if (target != null) Teams.kick(p, target);
                    }
                    case LEAVE -> Teams.leave(p);
                    case ACCEPT -> Teams.accept(p);
                    case DECLINE -> Teams.decline(p);
                    default -> { }
                }
            }
        }
    }
}
