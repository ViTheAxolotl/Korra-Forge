package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.net.Network;
import com.avatarawakens.korraforge.team.TeamNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Your team as your game knows it (2.15.0): for the Team page, and the team-colored dot on teammates' name tags. */
@Mod.EventBusSubscriber(modid = KorraForge.MODID, value = Dist.CLIENT)
public final class TeamClient {
    private TeamClient() {}

    public record Member(UUID id, String name) {}

    public static UUID leader;
    public static int color;
    public static final List<Member> members = new ArrayList<>();
    public static String inviteFrom = "";

    public static void apply(TeamNetwork.TeamSync s) {
        UUID l = null;
        try {
            if (!s.leader().isEmpty()) l = UUID.fromString(s.leader());
        } catch (IllegalArgumentException ignored) {
        }
        leader = l;
        color = s.color();
        members.clear();
        for (String m : s.members()) {
            int bar = m.indexOf('|');
            if (bar < 0) continue;
            try {
                members.add(new Member(UUID.fromString(m.substring(0, bar)), m.substring(bar + 1)));
            } catch (IllegalArgumentException ignored) {
            }
        }
        inviteFrom = s.inviteFrom();
        if (Minecraft.getInstance().screen instanceof TeamScreen t) t.refresh();
    }

    public static boolean onTeam() {
        return !members.isEmpty();
    }

    public static boolean isTeammate(UUID id) {
        for (Member m : members) if (m.id().equals(id)) return true;
        return false;
    }

    public static void send(int action, String arg) {
        Network.CHANNEL.sendToServer(new TeamNetwork.TeamAction(action, arg));
    }

    @SubscribeEvent
    public static void nameTag(RenderNameTagEvent event) {
        if (!(event.getEntity() instanceof Player p) || !onTeam()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && p.getUUID().equals(mc.player.getUUID())) return;
        if (!isTeammate(p.getUUID())) return;
        event.setContent(Component.literal("● ").withStyle(Style.EMPTY.withColor(color)).append(event.getContent()));
    }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
        leader = null;
        members.clear();
        inviteFrom = "";
    }
}
