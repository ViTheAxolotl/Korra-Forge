package com.avatarawakens.korraforge.net;

import com.avatarawakens.korraforge.rpg.MenuService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** The messages behind the bending menu screens (0.13.0): what the menu shows, and what the player clicked. */
public final class MenuMessages {
    private MenuMessages() {}

    /** Everything the bending menu and skill tree show. Sent when the menu opens and after every click. */
    public record MenuState(boolean open, boolean leveling, boolean bypass, int level, long xpInto, long xpNeed,
                            int points, int totalPoints, List<String> elements, boolean removed, boolean toggled,
                            boolean freeRespec, int xpLevels, boolean creative, Map<String, Integer> ranks,
                            Map<String, String> blocked, List<String> unlocked, List<String> combos, String notice,
                            List<String> perElement, int slots) {
        // level, xpInto, xpNeed, points and totalPoints are the first element's; perElement has one
        // "ELEMENT|level|xpInto|xpNeed|points|totalPoints" for each element the player has; slots is how many elements
        // they may choose (1, plus one for each Avatar spirit beaten).

        void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(open);
            buf.writeBoolean(leveling);
            buf.writeBoolean(bypass);
            buf.writeVarInt(level);
            buf.writeVarLong(xpInto);
            buf.writeVarLong(xpNeed);
            buf.writeVarInt(points);
            buf.writeVarInt(totalPoints);
            writeList(buf, elements);
            buf.writeBoolean(removed);
            buf.writeBoolean(toggled);
            buf.writeBoolean(freeRespec);
            buf.writeVarInt(xpLevels);
            buf.writeBoolean(creative);
            buf.writeVarInt(ranks.size());
            ranks.forEach((k, v) -> {
                buf.writeUtf(k, 128);
                buf.writeVarInt(v);
            });
            buf.writeVarInt(blocked.size());
            blocked.forEach((k, v) -> {
                buf.writeUtf(k, 128);
                buf.writeUtf(v, 128);
            });
            writeList(buf, unlocked);
            writeList(buf, combos);
            buf.writeUtf(notice, 512);
            writeList(buf, perElement);
            buf.writeVarInt(slots);
        }

        static MenuState decode(FriendlyByteBuf buf) {
            boolean open = buf.readBoolean(), leveling = buf.readBoolean(), bypass = buf.readBoolean();
            int level = buf.readVarInt();
            long into = buf.readVarLong(), need = buf.readVarLong();
            int points = buf.readVarInt(), total = buf.readVarInt();
            List<String> elements = readList(buf);
            boolean removed = buf.readBoolean(), toggled = buf.readBoolean(), free = buf.readBoolean();
            int xpLevels = buf.readVarInt();
            boolean creative = buf.readBoolean();
            Map<String, Integer> ranks = new LinkedHashMap<>();
            int n = Math.min(buf.readVarInt(), 4096);
            for (int i = 0; i < n; i++) ranks.put(buf.readUtf(128), buf.readVarInt());
            Map<String, String> blocked = new LinkedHashMap<>();
            n = Math.min(buf.readVarInt(), 4096);
            for (int i = 0; i < n; i++) blocked.put(buf.readUtf(128), buf.readUtf(128));
            List<String> unlocked = readList(buf);
            List<String> combos = readList(buf);
            String notice = buf.readUtf(512);
            List<String> perElement = readList(buf);
            int slots = buf.readVarInt();
            return new MenuState(open, leveling, bypass, level, into, need, points, total, elements, removed, toggled,
                    free, xpLevels, creative, ranks, blocked, unlocked, combos, notice, perElement, slots);
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.avatarawakens.korraforge.client.ClientMenu.apply(this));
        }
    }

    /** A move's details for its skill tree popup: what it does, and its numbers now and at the next rank. */
    public record MoveInfo(String name, int color, String type, String description, String instructions, int rank,
                           List<String> stats) {
        /** Each stat is "label|now|next|change" (next and change empty at max rank). */
        void encode(FriendlyByteBuf buf) {
            buf.writeUtf(name, 64);
            buf.writeInt(color);
            buf.writeUtf(type, 64);
            buf.writeUtf(description, 4096);
            buf.writeUtf(instructions, 4096);
            buf.writeVarInt(rank);
            writeList(buf, stats);
        }

        static MoveInfo decode(FriendlyByteBuf buf) {
            return new MoveInfo(buf.readUtf(64), buf.readInt(), buf.readUtf(64), buf.readUtf(4096), buf.readUtf(4096),
                    buf.readVarInt(), readList(buf));
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.avatarawakens.korraforge.client.ClientMenu.applyInfo(this));
        }
    }

    /**
     * An element's stat bonuses for the Stat Bonuses popup. Each row is "label|tree|relics|artifact|events|total|lower",
     * where lower is "1" when a smaller number is better (cooldown, charge time); notes are extra lines under the table.
     */
    public record StatSheet(String element, List<String> rows, List<String> notes) {
        void encode(FriendlyByteBuf buf) {
            buf.writeUtf(element, 32);
            writeList(buf, rows);
            writeList(buf, notes);
        }

        static StatSheet decode(FriendlyByteBuf buf) {
            return new StatSheet(buf.readUtf(32), readList(buf), readList(buf));
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.avatarawakens.korraforge.client.ClientMenu.applyStats(this));
        }
    }

    /** How much of the Bending Guide this player has opened up (0 nothing, 1 first artifact, 2 entered the Spirit Realm). */
    public record GuideStage(int stage) {
        void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(stage);
        }

        static GuideStage decode(FriendlyByteBuf buf) {
            return new GuideStage(buf.readVarInt());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.avatarawakens.korraforge.client.GuideContent.setStage(stage));
        }
    }

    /** A click in the bending menu. */
    public record MenuAction(int action, String arg, int a, int b) {
        public static final int CHOOSE_ELEMENT = 0, START_OVER = 1, TOGGLE = 2, BUY = 3, RESPEC = 4, WHEEL_ADD = 5,
                WHEEL_REMOVE = 6, WHEEL_SWAP = 7, WHEEL_TO_END = 8, INFO = 9, REFRESH = 10, STATS = 11;

        public MenuAction(int action) { this(action, "", 0, 0); }

        public MenuAction(int action, String arg) { this(action, arg, 0, 0); }

        void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(action);
            buf.writeUtf(arg, 128);
            buf.writeVarInt(a);
            buf.writeVarInt(b);
        }

        static MenuAction decode(FriendlyByteBuf buf) {
            return new MenuAction(buf.readVarInt(), buf.readUtf(128), buf.readVarInt(), buf.readVarInt());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) MenuService.handle(player, this);
        }
    }

    static void writeList(FriendlyByteBuf buf, List<String> list) {
        buf.writeVarInt(list.size());
        for (String s : list) buf.writeUtf(s, 4096);
    }

    static List<String> readList(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 4096);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(buf.readUtf(4096));
        return out;
    }
}
