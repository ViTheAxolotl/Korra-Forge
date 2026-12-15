package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.team.TeamNetwork.TeamAction;
import com.avatarawakens.korraforge.team.Teams;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** The Team page (2.15.0): your teammates, players you can invite, a pending invite, and Leave Team. */
public class TeamScreen extends MenuScreenBase {
    private static final int W = 300, ROW = 18;
    private int page;

    public TeamScreen(Screen parent) {
        super(Component.literal("Team"), parent);
        TeamClient.send(TeamAction.REQUEST, "");
    }

    public void refresh() {
        rebuild();
    }

    private int left() { return width / 2 - W / 2; }

    /** Fewer invite rows per page as the team grows, so the page fits on small screens. */
    private int rows() {
        int n = TeamClient.members.size();
        return n <= 3 ? 4 : n <= 5 ? 3 : 2;
    }

    private int h() {
        return 40 + 14 + Math.max(1, TeamClient.members.size()) * ROW + 8 + 14 + rows() * ROW + 18 + 30;
    }

    private int top() { return Math.max(4, height / 2 - h() / 2); }

    private List<PlayerInfo> invitable() {
        List<PlayerInfo> out = new ArrayList<>();
        if (minecraft == null || minecraft.getConnection() == null || minecraft.player == null) return out;
        UUID me = minecraft.player.getUUID();
        for (PlayerInfo info : minecraft.getConnection().getOnlinePlayers()) {
            UUID id = info.getProfile().getId();
            if (id.equals(me) || TeamClient.isTeammate(id)) continue;
            out.add(info);
        }
        out.sort(Comparator.comparing(i -> i.getProfile().getName().toLowerCase()));
        return out;
    }

    private boolean iLead() {
        return minecraft != null && minecraft.player != null && minecraft.player.getUUID().equals(TeamClient.leader);
    }

    private int membersY() { return top() + 40; }

    private int inviteY() { return membersY() + 14 + Math.max(1, TeamClient.members.size()) * ROW + 8; }

    @Override
    protected void layout() {
        int x = left(), y = top();
        if (!TeamClient.inviteFrom.isEmpty()) {
            button(x + W - 116, y + 6, 52, 16, "Accept", 0x3FAF5A, () -> TeamClient.send(TeamAction.ACCEPT, ""))
                    .tip("Join " + TeamClient.inviteFrom + "'s team");
            button(x + W - 60, y + 6, 52, 16, "Decline", 0xB03838, () -> TeamClient.send(TeamAction.DECLINE, ""));
        }
        // Members: the leader can remove anyone else.
        boolean lead = iLead();
        int my = membersY() + 14;
        for (TeamClient.Member m : TeamClient.members) {
            if (lead && minecraft.player != null && !m.id().equals(minecraft.player.getUUID())) {
                button(x + W - 30, my + 1, 18, 15, "x", 0xB03838, () -> TeamClient.send(TeamAction.KICK, m.id().toString()))
                        .tip("Remove " + m.name() + " from the team");
            }
            my += ROW;
        }
        // Invite list, a page at a time.
        List<PlayerInfo> inv = invitable();
        int pages = Math.max(1, (inv.size() + rows() - 1) / rows());
        page = Math.min(page, pages - 1);
        boolean full = TeamClient.members.size() >= Teams.MAX_SIZE;
        int iy = inviteY() + 14;
        for (int i = page * rows(); i < Math.min(inv.size(), (page + 1) * rows()); i++) {
            PlayerInfo info = inv.get(i);
            String name = info.getProfile().getName();
            UUID id = info.getProfile().getId();
            button(x + W - 30, iy + 1, 18, 15, "+", 0x3FAF5A, () -> TeamClient.send(TeamAction.INVITE, id.toString()))
                    .enabled(!full).tip(full ? "Your team is full (" + Teams.MAX_SIZE + " players)." : "Invite " + name);
            iy += ROW;
        }
        if (pages > 1) {
            int py = inviteY() + 14 + rows() * ROW + 2;
            button(x + W / 2 - 40, py, 18, 14, "<", 0x707880, () -> { page--; rebuild(); }).enabled(page > 0);
            button(x + W / 2 + 22, py, 18, 14, ">", 0x707880, () -> { page++; rebuild(); }).enabled(page < pages - 1);
        }
        button(x + 8, y + h() - 26, 90, 18, "Leave Team", 0xB03838, () -> TeamClient.send(TeamAction.LEAVE, ""))
                .enabled(TeamClient.onTeam()).tip("Leave your team.", "A team of one player ends.");
        button(x + W - 64, y + h() - 26, 56, 18, "Back", 0x707880, this::onClose);
    }

    private ResourceLocation skin(UUID id) {
        if (minecraft == null || minecraft.getConnection() == null) return null;
        PlayerInfo info = minecraft.getConnection().getPlayerInfo(id);
        return info == null ? null : info.getSkinLocation();
    }

    private void row(GuiGraphics g, int x, int y, UUID id, String name, int nameColor, String extra, int extraColor) {
        g.fill(x + 8, y, x + W - 8, y + ROW - 1, 0xC0202A36);
        ResourceLocation s = skin(id);
        if (s != null) PlayerFaceRenderer.draw(g, s, x + 12, y + 1, 15);
        else g.fill(x + 12, y + 1, x + 27, y + 16, 0xFF505860);
        g.drawString(font, name, x + 33, y + 4, nameColor, false);
        if (!extra.isEmpty()) g.drawString(font, extra, x + 37 + font.width(name), y + 4, extraColor, false);
    }

    @Override
    protected void drawPage(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = left(), y = top();
        Draw.panel(g, x, y, x + W, y + h(), EDGE);
        g.renderItem(new ItemStack(Items.PLAYER_HEAD), x + 8, y + 5);
        text(g, "Team", x + 28, y + 9, GOLD);
        if (!TeamClient.inviteFrom.isEmpty()) {
            String t = TeamClient.inviteFrom + " invited you:";
            g.drawString(font, t, x + W - 122 - font.width(t), y + 10, GREEN, false);
        }
        String sub = TeamClient.onTeam() ? tc("Teammates can't hurt each other or each other's pets")
                : tc("Invite a player to start a team");
        g.drawString(font, sub, x + 10, y + 24, MUTED, false);
        // Members.
        int my = membersY();
        text(g, "Members " + (TeamClient.onTeam() ? TeamClient.members.size() + "/" + Teams.MAX_SIZE : ""), x + 10, my, GOLD);
        my += 14;
        if (!TeamClient.onTeam()) {
            g.drawString(font, tc("You aren't on a team yet."), x + 12, my + 5, DIM, false);
        }
        int dot = 0xFF000000 | TeamClient.color;
        for (TeamClient.Member m : TeamClient.members) {
            boolean online = minecraft.getConnection() != null && minecraft.getConnection().getPlayerInfo(m.id()) != null;
            boolean leader = m.id().equals(TeamClient.leader);
            row(g, x, my, m.id(), m.name(), online ? TEXT : DIM, leader ? tc("(Leader)") : "", GOLD);
            g.fill(x + W - 44, my + 6, x + W - 39, my + 11, dot);
            my += ROW;
        }
        // Invite list.
        int iy = inviteY();
        text(g, "Invite", x + 10, iy, GOLD);
        iy += 14;
        List<PlayerInfo> inv = invitable();
        if (inv.isEmpty()) g.drawString(font, tc("No other players online."), x + 12, iy + 5, DIM, false);
        for (int i = page * rows(); i < Math.min(inv.size(), (page + 1) * rows()); i++) {
            PlayerInfo info = inv.get(i);
            row(g, x, iy, info.getProfile().getId(), info.getProfile().getName(), TEXT, "", 0);
            iy += ROW;
        }
        int pages = Math.max(1, (inv.size() + rows() - 1) / rows());
        if (pages > 1) centred(g, (page + 1) + "/" + pages, x + W / 2, inviteY() + 14 + rows() * ROW + 5, MUTED);
    }
}
