package com.avatarawakens.korraforge.core;

import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** In-memory cache of BendingPlayer objects, loaded from the player's saved data on first use. */
public final class BendingData {
    private static final Map<UUID, BendingPlayer> PLAYERS = new HashMap<>();

    private BendingData() {}

    public static BendingPlayer get(ServerPlayer player) {
        return PLAYERS.computeIfAbsent(player.getUUID(), id -> {
            BendingPlayer bp = new BendingPlayer(id);
            bp.load(player);
            return bp;
        });
    }

    public static void unload(ServerPlayer player) {
        BendingPlayer bp = PLAYERS.remove(player.getUUID());
        if (bp != null) bp.save(player);
    }

    public static void clear() {
        PLAYERS.clear();
    }
}
