package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** A block with a block entity that ticks on the server (guard spawners, puzzle controllers, vents). */
public abstract class TickingBlock<T extends DungeonBlockEntity> extends Block implements EntityBlock {
    private final Supplier<BlockEntityType<T>> type;

    protected TickingBlock(Properties props, Supplier<BlockEntityType<T>> type) {
        super(props);
        this.type = type;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return type.get().create(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <E extends BlockEntity> BlockEntityTicker<E> getTicker(Level level, BlockState state, BlockEntityType<E> t) {
        if (level.isClientSide || t != type.get()) return null;
        return (lvl, pos, st, be) -> ((DungeonBlockEntity) be).serverTick();
    }
}
