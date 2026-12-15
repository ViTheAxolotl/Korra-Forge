package com.avatarawakens.korraforge.core;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Visual-only blocks: shown to nearby players but never placed in the world. Used for bent water
 * (streams, waves, walls, tentacles) and air pockets, so nothing can flow, spread or be left behind.
 */
public final class FakeBlocks {
    private static final double VIEW_DISTANCE = 96;
    private static final long RESEND_MS = 500;

    private record Key(ResourceKey<Level> dim, BlockPos pos) {}

    private static final class Entry {
        final ServerLevel level;
        BlockState shown;
        long until;
        long lastSent;

        Entry(ServerLevel level) {
            this.level = level;
        }
    }

    private static final Map<Key, Entry> BLOCKS = new HashMap<>();

    private FakeBlocks() {}

    /** Show a block at pos for durationMs (calling again keeps it up). */
    public static void show(ServerLevel level, BlockPos pos, BlockState state, long durationMs) {
        if (!level.isInWorldBounds(pos)) return;
        Key key = new Key(level.dimension(), pos.immutable());
        Entry e = BLOCKS.computeIfAbsent(key, k -> new Entry(level));
        long now = System.currentTimeMillis();
        e.until = now + durationMs;
        // Resend now and then too, in case a real block update overwrote it on the client.
        if (e.shown != state || now - e.lastSent > RESEND_MS) {
            e.shown = state;
            e.lastSent = now;
            send(level, key.pos(), state);
        }
    }

    public static boolean isShown(ServerLevel level, BlockPos pos) {
        return BLOCKS.containsKey(new Key(level.dimension(), pos));
    }

    /** Stop showing pos and let clients see the real block again. */
    public static void hide(ServerLevel level, BlockPos pos) {
        Key key = new Key(level.dimension(), pos);
        if (BLOCKS.remove(key) != null) send(level, pos, level.getBlockState(pos));
    }

    public static void tick() {
        if (BLOCKS.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (Map.Entry<Key, Entry> me : new ArrayList<>(BLOCKS.entrySet())) {
            if (me.getValue().until <= now) {
                BLOCKS.remove(me.getKey());
                Entry e = me.getValue();
                send(e.level, me.getKey().pos(), e.level.getBlockState(me.getKey().pos()));
            }
        }
    }

    public static void clear() {
        BLOCKS.clear();
    }

    private static void send(ServerLevel level, BlockPos pos, BlockState state) {
        ClientboundBlockUpdatePacket packet = new ClientboundBlockUpdatePacket(pos, state);
        double max = VIEW_DISTANCE * VIEW_DISTANCE;
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().distSqr(pos) <= max) p.connection.send(packet);
        }
    }
}
