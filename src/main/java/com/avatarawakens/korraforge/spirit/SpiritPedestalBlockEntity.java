package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.artifact.ArtifactItem;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.dungeon.DungeonBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** A Spirit Pedestal's memory: the artifact resting on it and who put it there (only they can take it back). */
public class SpiritPedestalBlockEntity extends BlockEntity {
    private ItemStack artifact = ItemStack.EMPTY;
    @Nullable
    private UUID owner;

    public SpiritPedestalBlockEntity(BlockPos pos, BlockState state) {
        super(DungeonBlocks.SPIRIT_PEDESTAL_BE.get(), pos, state);
    }

    public ItemStack artifact() {
        return artifact;
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    /** The element of the artifact on it, or null when it's empty. */
    @Nullable
    public Element element() {
        return artifact.getItem() instanceof ArtifactItem a ? a.element() : null;
    }

    public void set(ItemStack stack, @Nullable UUID by) {
        artifact = stack;
        owner = stack.isEmpty() ? null : by;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!artifact.isEmpty()) tag.put("Artifact", artifact.save(new CompoundTag()));
        if (owner != null) tag.putUUID("Owner", owner);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        artifact = tag.contains("Artifact") ? ItemStack.of(tag.getCompound("Artifact")) : ItemStack.EMPTY;
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
    }

    // sent to players' games so the artifact shows on the pedestal
    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The artifact floats well above the block: keep drawing it when only it is in view. */
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).expandTowards(0, 2, 0).inflate(0.5, 0, 0.5);
    }
}
