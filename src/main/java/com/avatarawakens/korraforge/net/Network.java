package com.avatarawakens.korraforge.net;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.Abilities;
import com.avatarawakens.korraforge.core.BendingBoard;
import com.avatarawakens.korraforge.core.BendingCommand;
import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingItem;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.rpg.MenuService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Messages between the Korra Forge client (the move wheel and its keys) and the server.
 * Client to server: the F key actions and the wheel choice. Server to client: what's on the wheel.
 */
public final class Network {
    private static final String VERSION = "10";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(KorraForge.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    /** What each player's client was last told, so the wheel is only re-sent when it changes. */
    private static final Map<UUID, String> LAST_SENT = new HashMap<>();

    private Network() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(KeyAction.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(KeyAction::encode).decoder(KeyAction::decode).consumerMainThread(KeyAction::handle).add();
        CHANNEL.messageBuilder(SelectMove.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SelectMove::encode).decoder(SelectMove::decode).consumerMainThread(SelectMove::handle).add();
        CHANNEL.messageBuilder(WheelSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WheelSync::encode).decoder(WheelSync::decode).consumerMainThread(WheelSync::handle).add();
        CHANNEL.messageBuilder(MenuMessages.MenuState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MenuMessages.MenuState::encode).decoder(MenuMessages.MenuState::decode).consumerMainThread(MenuMessages.MenuState::handle).add();
        CHANNEL.messageBuilder(MenuMessages.MoveInfo.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MenuMessages.MoveInfo::encode).decoder(MenuMessages.MoveInfo::decode).consumerMainThread(MenuMessages.MoveInfo::handle).add();
        CHANNEL.messageBuilder(com.avatarawakens.korraforge.mount.MountNetwork.MountScreen.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.avatarawakens.korraforge.mount.MountNetwork.MountScreen::encode)
                .decoder(com.avatarawakens.korraforge.mount.MountNetwork.MountScreen::decode)
                .consumerMainThread(com.avatarawakens.korraforge.mount.MountNetwork.MountScreen::handle).add();
        CHANNEL.messageBuilder(com.avatarawakens.korraforge.mount.MountNetwork.MountAction.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.avatarawakens.korraforge.mount.MountNetwork.MountAction::encode)
                .decoder(com.avatarawakens.korraforge.mount.MountNetwork.MountAction::decode)
                .consumerMainThread(com.avatarawakens.korraforge.mount.MountNetwork.MountAction::handle).add();
        CHANNEL.messageBuilder(MenuMessages.MenuAction.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(MenuMessages.MenuAction::encode).decoder(MenuMessages.MenuAction::decode).consumerMainThread(MenuMessages.MenuAction::handle).add();
        CHANNEL.messageBuilder(com.avatarawakens.korraforge.relic.RelicNetwork.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.avatarawakens.korraforge.relic.RelicNetwork::encode).decoder(com.avatarawakens.korraforge.relic.RelicNetwork::decode)
                .consumerMainThread(com.avatarawakens.korraforge.relic.RelicNetwork::handle).add();
        CHANNEL.messageBuilder(com.avatarawakens.korraforge.artifact.ArtifactAction.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.avatarawakens.korraforge.artifact.ArtifactAction::encode).decoder(com.avatarawakens.korraforge.artifact.ArtifactAction::decode)
                .consumerMainThread(com.avatarawakens.korraforge.artifact.ArtifactAction::handle).add();
        CHANNEL.messageBuilder(MenuMessages.StatSheet.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MenuMessages.StatSheet::encode).decoder(MenuMessages.StatSheet::decode).consumerMainThread(MenuMessages.StatSheet::handle).add();
        CHANNEL.messageBuilder(MenuMessages.GuideStage.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MenuMessages.GuideStage::encode).decoder(MenuMessages.GuideStage::decode).consumerMainThread(MenuMessages.GuideStage::handle).add();
        // 2.15.0: teams (appended, so the ids above stay the same)
        CHANNEL.messageBuilder(com.avatarawakens.korraforge.team.TeamNetwork.TeamSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.avatarawakens.korraforge.team.TeamNetwork.TeamSync::encode).decoder(com.avatarawakens.korraforge.team.TeamNetwork.TeamSync::decode)
                .consumerMainThread(com.avatarawakens.korraforge.team.TeamNetwork.TeamSync::handle).add();
        CHANNEL.messageBuilder(com.avatarawakens.korraforge.team.TeamNetwork.TeamAction.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.avatarawakens.korraforge.team.TeamNetwork.TeamAction::encode).decoder(com.avatarawakens.korraforge.team.TeamNetwork.TeamAction::decode)
                .consumerMainThread(com.avatarawakens.korraforge.team.TeamNetwork.TeamAction::handle).add();
        CHANNEL.messageBuilder(MoveKeys.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(MoveKeys::encode).decoder(MoveKeys::decode).consumerMainThread(MoveKeys::handle).add();
        // 2.19.0: the custom bending board
        CHANNEL.messageBuilder(BoardSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BoardSync::encode).decoder(BoardSync::decode).consumerMainThread(BoardSync::handle).add();
    }

    // ---- server side ----

    /** Send the player's wheel to their client if it changed since last time (or always, if force). */
    public static void syncWheel(ServerPlayer player, boolean force) {
        BendingPlayer bp = BendingData.get(player);
        WheelSync msg = WheelSync.of(bp);
        String key = msg.signature();
        if (!force && key.equals(LAST_SENT.get(player.getUUID()))) return;
        LAST_SENT.put(player.getUUID(), key);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    public static void forget(UUID id) {
        LAST_SENT.remove(id);
        LAST_BOARD.remove(id);
    }

    /** What each player's bending board was last told (shown, hints, cooldowns), so it's only re-sent when it changes. */
    private static final Map<UUID, String> LAST_BOARD = new HashMap<>();

    /** True if this player's game has the Korra Forge client (and so draws the custom bending board). */
    public static boolean hasClient(ServerPlayer player) {
        return player.connection != null && CHANNEL.isRemotePresent(player.connection.connection);
    }

    /** Send the bending board's state (shown or not, the hints, the wheel's cooldowns) if it changed (or always, if force). */
    public static void syncBoard(ServerPlayer player, BendingPlayer bp, boolean force) {
        // The wheel itself comes in WheelSync (only sent when it changed): keep it current for the board.
        syncWheel(player, false);
        BoardSync msg = BoardSync.of(bp);
        String key = msg.signature();
        if (!force && key.equals(LAST_BOARD.get(player.getUUID()))) return;
        LAST_BOARD.put(player.getUUID(), key);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    // ---- messages ----

    /** The F key: open the wheel (and get your bending item), open the menu (Shift+F), or toggle bending (Ctrl+F). */
    public record KeyAction(int action) {
        public static final int OPEN_WHEEL = 0, OPEN_MENU = 1, TOGGLE = 2;

        void encode(FriendlyByteBuf buf) { buf.writeVarInt(action); }

        static KeyAction decode(FriendlyByteBuf buf) { return new KeyAction(buf.readVarInt()); }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            BendingPlayer bp = BendingData.get(player);
            switch (action) {
                case OPEN_WHEEL -> {
                    // No element yet: F takes you to the menu to choose one, instead of an empty wheel.
                    if (!bp.hasAnyElement()) {
                        syncWheel(player, true);
                        MenuService.open(player);
                        return;
                    }
                    // F hands the focus back to someone who put it away, but only when their artifact is in the Curios
                    // Artifact slot: anywhere else (hotbar, inventory, offhand, chest) they hold the artifact to bend.
                    BendingItem.ensure(player, bp, true, BendingItem.artifactInCurios(player, bp));
                    syncWheel(player, true);
                }
                case OPEN_MENU -> {
                    syncWheel(player, true);
                    MenuService.open(player);
                }
                case TOGGLE -> {
                    if (!bp.hasAnyElement()) return;
                    BendingCommand.toggle(player);
                    BendingBoard.update(player, bp);
                    syncWheel(player, false);
                }
                default -> { }
            }
        }
    }

    /** The move picked on the wheel. */
    public record SelectMove(int index) {
        void encode(FriendlyByteBuf buf) { buf.writeVarInt(index); }

        static SelectMove decode(FriendlyByteBuf buf) { return new SelectMove(buf.readVarInt()); }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            BendingPlayer bp = BendingData.get(player);
            if (index < 0 || index >= bp.getWheel().size()) return;
            if (index != bp.getSelected()) {
                bp.setSelected(index);
                bp.save(player);
            }
            Ability a = bp.getSelectedAbility();
            if (a != null) player.displayClientMessage(Component.literal(a.name).withStyle(a.color(), ChatFormatting.BOLD), true);
            BendingBoard.update(player, bp);
            syncWheel(player, false);
        }
    }

    /** 2.18.9: the client's Move 1-10 keys (short labels, "" for none), for the bending board. */
    public record MoveKeys(List<String> labels) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(labels.size());
            for (String l : labels) buf.writeUtf(l, 16);
        }

        public static MoveKeys decode(FriendlyByteBuf buf) {
            int n = Math.min(buf.readVarInt(), 10);
            List<String> out = new ArrayList<>();
            for (int i = 0; i < n; i++) out.add(buf.readUtf(16));
            return new MoveKeys(out);
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            List<String> clean = new ArrayList<>();
            for (String l : labels) clean.add(l.replace("\u00a7", "").trim());
            BendingBoard.setKeys(player, clean);
            BendingBoard.update(player, BendingData.get(player));
        }
    }

    /**
     * 2.19.0: the custom bending board. Whether it's shown (the board is on and you have bending), whether to show the
     * key hints, and the moves on your wheel that are on cooldown: when each one ends (server clock, so the client can
     * tell a new cooldown from the same one) and how long is left.
     */
    public record BoardSync(boolean show, boolean hints, List<String> moves, List<Long> until, List<Long> remaining) {
        static BoardSync of(BendingPlayer bp) {
            boolean show = bp.isBoardEnabled() && bp.hasAnyElement();
            boolean hints;
            try {
                hints = com.avatarawakens.korraforge.rpg.RpgConfig.MENU_BOARD_HINTS.get();
            } catch (IllegalStateException notLoaded) {
                hints = true;
            }
            List<String> moves = new ArrayList<>();
            List<Long> until = new ArrayList<>();
            List<Long> remaining = new ArrayList<>();
            long now = System.currentTimeMillis();
            if (show) {
                for (String n : bp.getWheel()) {
                    Ability a = Abilities.get(n);
                    if (a == null || moves.contains(a.name)) continue;
                    long end = bp.cooldownUntil(a.name);
                    if (end <= now) continue;
                    moves.add(a.name);
                    until.add(end);
                    remaining.add(end - now);
                }
            }
            return new BoardSync(show, hints, moves, until, remaining);
        }

        String signature() {
            StringBuilder sb = new StringBuilder().append(show).append('|').append(hints);
            for (int i = 0; i < moves.size(); i++) sb.append('|').append(moves.get(i)).append(':').append(until.get(i));
            return sb.toString();
        }

        void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(show);
            buf.writeBoolean(hints);
            buf.writeVarInt(moves.size());
            for (int i = 0; i < moves.size(); i++) {
                buf.writeUtf(moves.get(i), 64);
                buf.writeLong(until.get(i));
                buf.writeVarLong(remaining.get(i));
            }
        }

        static BoardSync decode(FriendlyByteBuf buf) {
            boolean show = buf.readBoolean();
            boolean hints = buf.readBoolean();
            int n = Math.min(buf.readVarInt(), 64);
            List<String> moves = new ArrayList<>();
            List<Long> until = new ArrayList<>();
            List<Long> remaining = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                moves.add(buf.readUtf(64));
                until.add(buf.readLong());
                remaining.add(buf.readVarLong());
            }
            return new BoardSync(show, hints, moves, until, remaining);
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.avatarawakens.korraforge.client.BendingHud.apply(this));
        }
    }

    /** The wheel's moves (name and colour), which one is selected, and whether bending is on. */
    public record WheelSync(List<String> names, List<Integer> colors, int selected, boolean toggled, String element, int cap, int avatarKills) {
        static WheelSync of(BendingPlayer bp) {
            List<String> names = new ArrayList<>();
            List<Integer> colors = new ArrayList<>();
            for (String n : bp.getWheel()) {
                Ability a = Abilities.get(n);
                names.add(a == null ? n : a.name);
                // Each slice is the colour of its element, so a wheel of several elements reads at a glance.
                Integer c = a == null ? null : a.element.color.getColor();
                colors.add(c == null ? 0xFFFFFF : c);
            }
            var first = bp.isRemoved() ? null : bp.primary();
            return new WheelSync(names, colors, bp.getSelected(), bp.isToggled(), first == null ? "" : first.name(), bp.wheelSize(),
                    com.avatarawakens.korraforge.artifact.Artifacts.avatarKills(bp));
        }

        String signature() {
            return String.join(",", names) + "|" + selected + "|" + toggled + "|" + element + "|" + cap + "|" + avatarKills;
        }

        void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(names.size());
            for (int i = 0; i < names.size(); i++) {
                buf.writeUtf(names.get(i), 64);
                buf.writeInt(colors.get(i));
            }
            buf.writeVarInt(selected);
            buf.writeBoolean(toggled);
            buf.writeUtf(element, 16);
            buf.writeVarInt(cap);
            buf.writeVarInt(avatarKills);
        }

        static WheelSync decode(FriendlyByteBuf buf) {
            int n = Math.min(buf.readVarInt(), 64);
            List<String> names = new ArrayList<>();
            List<Integer> colors = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                names.add(buf.readUtf(64));
                colors.add(buf.readInt());
            }
            return new WheelSync(names, colors, buf.readVarInt(), buf.readBoolean(), buf.readUtf(16), buf.readVarInt(), buf.readVarInt());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.avatarawakens.korraforge.client.ClientWheel.apply(this));
        }
    }
}
