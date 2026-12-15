package com.avatarawakens.korraforge.core;

import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Lets spout and scooter abilities hold a player in the air, and gives back whatever flight
 * permission they had before (creative, other mods) when the ability ends.
 */
public final class Flight {
    private static final Map<UUID, Boolean> PREVIOUS = new HashMap<>();

    private Flight() {}

    public static void enable(ServerPlayer p) {
        PREVIOUS.putIfAbsent(p.getUUID(), p.getAbilities().mayfly);
        if (!p.getAbilities().mayfly || !p.getAbilities().flying) {
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        }
    }

    public static void disable(ServerPlayer p) {
        Boolean prev = PREVIOUS.remove(p.getUUID());
        if (prev == null) return;
        boolean keep = prev || p.isCreative() || p.isSpectator();
        p.getAbilities().mayfly = keep;
        if (!keep) p.getAbilities().flying = false;
        p.onUpdateAbilities();
        p.resetFallDistance();
    }

    public static boolean isFlying(ServerPlayer p) {
        return PREVIOUS.containsKey(p.getUUID());
    }
}
