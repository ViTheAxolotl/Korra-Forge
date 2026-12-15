package com.avatarawakens.korraforge.core;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Temporary block changes that revert on their own, like ProjectKorra's TempBlock.
 * The original block is remembered the first time a position is changed and restored on revert.
 */
public final class TempBlocks {
    private record Key(ResourceKey<Level> dim, BlockPos pos) {}

    private static final class Entry {
        final ServerLevel level;
        final BlockState original;
        long revertAt;

        Entry(ServerLevel level, BlockState original, long revertAt) {
            this.level = level;
            this.original = original;
            this.revertAt = revertAt;
        }
    }

    private static final Map<Key, Entry> BLOCKS = new HashMap<>();

    private TempBlocks() {}

    /**
     * Place a temporary block. Returns false if the position can't be changed
     * (outside the world, has a block entity, or protected for this player).
     */
    public static boolean place(ServerLevel level, BlockPos pos, BlockState state, long durationMs, ServerPlayer player) {
        return place(level, pos, state, durationMs, player, 3);
    }

    /**
     * Place a temporary block with explicit update flags. Flag 2 (clients only) skips neighbour updates,
     * which keeps nearby water from flowing into a gap we just made.
     */
    public static boolean place(ServerLevel level, BlockPos pos, BlockState state, long durationMs, ServerPlayer player, int flags) {
        if (!level.isInWorldBounds(pos) || !level.isLoaded(pos)) return false;
        if (player != null && !level.mayInteract(player, pos)) return false;
        Key key = new Key(level.dimension(), pos.immutable());
        Entry existing = BLOCKS.get(key);
        if (existing == null) {
            if (level.getBlockEntity(pos) != null) return false;
            existing = new Entry(level, level.getBlockState(pos), 0);
            BLOCKS.put(key, existing);
        }
        existing.revertAt = System.currentTimeMillis() + durationMs;
        if (level.getBlockState(pos) != state) level.setBlock(pos, state, flags);
        return true;
    }

    public static boolean isTemp(ServerLevel level, BlockPos pos) {
        return BLOCKS.containsKey(new Key(level.dimension(), pos));
    }

    /** Revert this position now if it is a temporary block. Returns true if it was. */
    /** Stop tracking a position without changing it (a player built something there, so it's theirs now). */
    public static void forget(ServerLevel level, BlockPos pos) {
        BLOCKS.remove(new Key(level.dimension(), pos));
    }

    public static boolean revert(ServerLevel level, BlockPos pos) {
        Entry e = BLOCKS.remove(new Key(level.dimension(), pos));
        if (e == null) return false;
        e.level.setBlock(pos, e.original, 3);
        return true;
    }

    public static void tick() {
        if (BLOCKS.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (Map.Entry<Key, Entry> me : new ArrayList<>(BLOCKS.entrySet())) {
            Entry e = me.getValue();
            if (e.revertAt <= now) {
                BLOCKS.remove(me.getKey());
                BlockPos pos = me.getKey().pos();
                if (e.level.isLoaded(pos)) e.level.setBlock(pos, e.original, 3);
            }
        }
    }

    public static void revertAll() {
        for (Map.Entry<Key, Entry> me : new ArrayList<>(BLOCKS.entrySet())) {
            Entry e = me.getValue();
            e.level.setBlock(me.getKey().pos(), e.original, 3);
        }
        BLOCKS.clear();
    }
}
