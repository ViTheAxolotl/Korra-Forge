package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.artifact.ArtifactItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Spirit Pedestal (1.5.0): holds one finished bending artifact. Four of them in a ring, each holding a different
 * element's artifact, open a rift to the Spirit Realm in the middle. Anyone can set their own artifact on an empty
 * pedestal; only the one who placed it can take it back (or break the pedestal while it's there).
 */
public class SpiritPedestalBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(box(2, 0, 2, 14, 3, 14), box(5, 3, 5, 11, 11, 11), box(2, 11, 2, 14, 14, 14));

    public SpiritPedestalBlock(Properties props) {
        super(props);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SpiritPedestalBlockEntity(pos, state);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof SpiritPedestalBlockEntity be)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (be.artifact().isEmpty()) {
            if (!(held.getItem() instanceof ArtifactItem)) {
                if (!level.isClientSide && hand == InteractionHand.MAIN_HAND) say(player, "Set a finished bending artifact here.");
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (level.isClientSide) return InteractionResult.SUCCESS;
            be.set(held.split(1), player.getUUID());
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 0.8f);
            SpiritRealm.refresh((ServerLevel) level, pos);
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!mayTake(be, player)) {
            say(player, "Only the one who placed this artifact can take it back.");
            return InteractionResult.SUCCESS;
        }
        ItemStack out = be.artifact();
        be.set(ItemStack.EMPTY, null);
        if (player.getItemInHand(hand).isEmpty()) player.setItemInHand(hand, out);
        else if (!player.getInventory().add(out)) player.drop(out, false);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 1.0f, 0.8f);
        SpiritRealm.refresh((ServerLevel) level, pos);
        return InteractionResult.SUCCESS;
    }

    private static boolean mayTake(SpiritPedestalBlockEntity be, Player player) {
        return be.owner() == null || be.owner().equals(player.getUUID()) || player.isCreative();
    }

    /** Someone else's artifact is resting here: you can't break the pedestal out from under it. */
    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SpiritPedestalBlockEntity be && !be.artifact().isEmpty() && !mayTake(be, player)) return 0f;
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock())) {
            if (level.getBlockEntity(pos) instanceof SpiritPedestalBlockEntity be && !be.artifact().isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, be.artifact());
            }
            super.onRemove(state, level, pos, next, moving);
            if (level instanceof ServerLevel sl) SpiritRealm.refresh(sl, pos);
            return;
        }
        super.onRemove(state, level, pos, next, moving);
    }

    private static void say(Player player, String text) {
        player.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GRAY), true);
    }
}
