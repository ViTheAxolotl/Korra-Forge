package com.avatarawakens.korraforge.dungeon;

import com.avatarawakens.korraforge.mob.MobRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Summoning Altar, in each temple's boss room. Its boss waits there on the first visit; after that, 10 of the
 * temple's Bending Essence on the altar calls it back (one at a time).
 */
public class AltarBlock extends TickingBlock<AltarBlockEntity> {
    public static final int ESSENCE_COST = 10;
    private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 4, 15), box(3, 4, 3, 13, 11, 13), box(0, 11, 0, 16, 15, 16));

    public AltarBlock(Properties props) {
        super(props, DungeonBlocks.ALTAR_BE::get);
        registerDefaultState(stateDefinition.any().setValue(Theme.PROPERTY, Theme.AIR));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(Theme.PROPERTY);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    public static Item essence(Theme t) {
        return switch (t) {
            case AIR -> MobRegistry.AIR_ESSENCE.get();
            case WATER -> MobRegistry.WATER_ESSENCE.get();
            case FIRE -> MobRegistry.FIRE_ESSENCE.get();
            case EARTH -> MobRegistry.EARTH_ESSENCE.get();
        };
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        Theme t = state.getValue(Theme.PROPERTY);
        ItemStack held = player.getItemInHand(hand);
        Item need = essence(t);
        if (!held.is(need) || held.getCount() < ESSENCE_COST) {
            player.displayClientMessage(Component.literal("Offer " + ESSENCE_COST + " " + need.getDescription().getString()
                    + " to call this temple's guardian.").withStyle(ChatFormatting.GOLD), true);
            return InteractionResult.CONSUME;
        }
        if (!(level.getBlockEntity(pos) instanceof AltarBlockEntity altar)) return InteractionResult.CONSUME;
        if (altar.bossAlive()) {
            player.displayClientMessage(Component.literal("This temple's guardian is already awake!").withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        if (!player.getAbilities().instabuild) held.shrink(ESSENCE_COST);
        altar.summon();
        return InteractionResult.CONSUME;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.ENCHANT, pos.getX() + 0.5 + (random.nextDouble() - 0.5), pos.getY() + 1.4,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5), 0, -0.4, 0);
        }
    }
}
