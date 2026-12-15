package com.avatarawakens.korraforge.core;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * ProjectKorra's bending board: a per-player sidebar listing the moves on your wheel.
 * The selected move gets a "> " marker and is bold; moves on cooldown are struck through.
 * Built from scoreboard packets sent only to that player, so each player sees their own board.
 */
public final class BendingBoard {
    private static final int SIDEBAR_SLOT = 1;
    private static final Scoreboard DUMMY = new Scoreboard();

    private static final Map<UUID, String[]> SHOWN = new HashMap<>();
    /** 2.18.9: each player's Move 1-10 key labels (from their game), shown after the move's name. */
    private static final Map<UUID, java.util.List<String>> KEYS = new HashMap<>();

    public static void setKeys(ServerPlayer player, java.util.List<String> labels) {
        KEYS.put(player.getUUID(), labels);
    }

    private BendingBoard() {}

    private static String objectiveName(ServerPlayer p) {
        return "kf_" + Integer.toHexString(p.getUUID().hashCode());
    }

    private static Objective objective(ServerPlayer p) {
        return new Objective(DUMMY, objectiveName(p), ObjectiveCriteria.DUMMY,
                Component.literal("Bending").withStyle(ChatFormatting.BOLD), ObjectiveCriteria.RenderType.INTEGER);
    }

    public static void update(ServerPlayer player, BendingPlayer bp) {
        // 2.19.0: players with the Korra Forge client get the custom bending board (drawn by their game, see
        // client/BendingHud), so the scoreboard sidebar is only a fallback for clients without it.
        if (com.avatarawakens.korraforge.net.Network.hasClient(player)) {
            hideSidebar(player);
            com.avatarawakens.korraforge.net.Network.syncBoard(player, bp, false);
            return;
        }
        if (!bp.isBoardEnabled() || !bp.hasAnyElement()) {
            hideSidebar(player);
            return;
        }
        UUID id = player.getUUID();
        String[] shown = SHOWN.get(id);
        if (shown == null) {
            Objective obj = objective(player);
            send(player, new ClientboundSetObjectivePacket(obj, ClientboundSetObjectivePacket.METHOD_ADD));
            send(player, new ClientboundSetDisplayObjectivePacket(SIDEBAR_SLOT, obj));
            shown = new String[LINES];
            SHOWN.put(id, shown);
        }
        String name = objectiveName(player);
        String[] want = new String[LINES];
        var wheel = bp.getWheel();
        boolean held = BendingItem.isHeld(player);
        if (wheel.isEmpty()) {
            want[0] = ChatFormatting.DARK_GRAY + "-- Wheel is empty --" + "\u00a7a";
        } else {
            java.util.List<String> keys = KEYS.getOrDefault(id, java.util.List.of());
            for (int i = 0; i < wheel.size() && i < BendingPlayer.WHEEL_SIZE; i++) {
                want[i] = line(bp, wheel.get(i), i, i == bp.getSelected(), held, i < keys.size() ? keys.get(i) : "");
            }
        }
        hints(bp, held, want);
        // The sidebar shows at most 15 lines: the wheel's moves score highest, so the hints underneath are the
        // first to make room when the wheel is full.
        for (int i = 0; i < LINES; i++) {
            String line = want[i];
            if (java.util.Objects.equals(line, shown[i])) continue;
            if (shown[i] != null) {
                send(player, new ClientboundSetScorePacket(ServerScoreboard.Method.REMOVE, name, shown[i], 0));
            }
            if (line != null) send(player, new ClientboundSetScorePacket(ServerScoreboard.Method.CHANGE, name, line, LINES - i));
            shown[i] = line;
        }
    }

    /** 15 wheel lines, then the hints: spacer, bending off / hold your item, and the three F keys. */
    private static final int LINES = BendingPlayer.WHEEL_SIZE + 6;

    private static void hints(BendingPlayer bp, boolean held, String[] want) {
        int at = Math.max(1, Math.min(bp.getWheel().size(), BendingPlayer.WHEEL_SIZE));   // a bigger wheel (extra elements) lists its first 15
        boolean showKeys;
        try {
            showKeys = com.avatarawakens.korraforge.rpg.RpgConfig.MENU_BOARD_HINTS.get();
        } catch (IllegalStateException notLoaded) {
            showKeys = true;
        }
        boolean on = bp.isToggled();
        String status = !on ? "" + ChatFormatting.RED + ChatFormatting.BOLD + "Bending is disabled"
                : !held ? ChatFormatting.YELLOW + "Hold your bending item" : null;
        if (status == null && !showKeys) return;
        want[at] = "\u00a7f\u00a7f\u00a7f";
        if (status != null) want[at + 1] = status + "\u00a7e";
        if (showKeys) {
            want[at + 2] = ChatFormatting.WHITE + "F" + ChatFormatting.GRAY + ": move wheel";
            want[at + 3] = ChatFormatting.WHITE + "Shift+F" + ChatFormatting.GRAY + ": bending menu";
            want[at + 4] = ChatFormatting.WHITE + "Ctrl+F" + ChatFormatting.GRAY + ": " + (on ? "disable" : "enable") + " bending";
        }
    }

    private static final String CODES = "0123456789abcdef";

    private static String line(BendingPlayer bp, String move, int index, boolean selected, boolean held, String key) {
        StringBuilder sb = new StringBuilder();
        if (selected) sb.append(held ? ChatFormatting.WHITE : ChatFormatting.GRAY).append("> ");
        Ability a = Abilities.get(move);
        if (a == null) {
            sb.append(ChatFormatting.DARK_GRAY).append(move);
        } else {
            sb.append(a.color());
            if (selected) sb.append(ChatFormatting.BOLD);
            if (bp.isOnCooldown(a.name)) sb.append(ChatFormatting.STRIKETHROUGH);
            sb.append(a.name);
        }
        if (key != null && !key.isEmpty()) sb.append(ChatFormatting.RESET).append(ChatFormatting.DARK_GRAY).append(" [").append(key).append("]");
        // An invisible colour code at the end keeps every line unique.
        sb.append('\u00a7').append(CODES.charAt(index % 16));
        return sb.toString();
    }

    public static void hide(ServerPlayer player) {
        hideSidebar(player);
        if (com.avatarawakens.korraforge.net.Network.hasClient(player)) {
            com.avatarawakens.korraforge.net.Network.syncBoard(player, BendingData.get(player), false);
        }
    }

    private static void hideSidebar(ServerPlayer player) {
        if (SHOWN.remove(player.getUUID()) != null) {
            send(player, new ClientboundSetObjectivePacket(objective(player), ClientboundSetObjectivePacket.METHOD_REMOVE));
        }
    }

    /** Forget a player's board without sending anything (they are logging out). */
    public static void forget(ServerPlayer player) {
        SHOWN.remove(player.getUUID());
        KEYS.remove(player.getUUID());
    }

    public static void clear() {
        SHOWN.clear();
        KEYS.clear();
    }

    private static void send(ServerPlayer player, Packet<?> packet) {
        player.connection.send(packet);
    }
}
