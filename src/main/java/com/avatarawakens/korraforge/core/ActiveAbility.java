package com.avatarawakens.korraforge.core;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** A running ability instance, ticked once per server tick until tick() returns false. */
public abstract class ActiveAbility {
    protected final ServerPlayer player;
    protected final ServerLevel level;
    protected final BendingPlayer bp;
    protected final long startTime = System.currentTimeMillis();
    protected int ticks;

    protected ActiveAbility(ServerPlayer player, BendingPlayer bp) {
        this.player = player;
        this.level = player.serverLevel();
        this.bp = bp;
    }

    public ServerPlayer getPlayer() { return player; }

    /** Name of the ability this instance belongs to (used for cooldowns and lookups). */
    public abstract String name();

    /** Advance one tick. Return false to stop and remove this instance. */
    public abstract boolean tick();

    /** Called once when the instance is removed. */
    public void onRemove() {}

    /** True while the player still has the given ability on their selected slot. */
    protected boolean stillBound(String abilityName) {
        Ability a = bp.getBoundAbility(player);
        return a != null && a.name.equals(abilityName);
    }

    protected long elapsed() {
        return System.currentTimeMillis() - startTime;
    }
}
