package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Base for the dungeon's ticking blocks. */
public abstract class DungeonBlockEntity extends BlockEntity {
    protected DungeonBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public abstract void serverTick();

    protected ServerLevel serverLevel() {
        return (ServerLevel) level;
    }

    /** A survival/adventure player within this many blocks. */
    protected boolean playerNear(double radius) {
        for (Player p : level.players()) {
            if (!p.isSpectator() && !p.isCreative() && p.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                    worldPosition.getZ() + 0.5) < radius * radius) return true;
        }
        return false;
    }

    /** Any player at all (creative too) within this many blocks: used before resetting a room. */
    protected boolean anyoneNear(double radius) {
        for (Player p : level.players()) {
            if (p.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) < radius * radius) return true;
        }
        return false;
    }
}
