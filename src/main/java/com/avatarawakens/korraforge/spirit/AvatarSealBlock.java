package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.boss.AvatarSpirit;
import com.avatarawakens.korraforge.dungeon.DungeonBlocks;
import com.avatarawakens.korraforge.dungeon.Theme;
import com.avatarawakens.korraforge.dungeon.TickingBlock;
import com.avatarawakens.korraforge.mob.MobRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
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

import java.util.List;

/**
 * The Avatar Seal, in the hall of each mega dungeon. Its Avatar spirit is waiting on the first visit; afterwards,
 * 10 of each of the four Bending Essences (taken from your inventory) calls them back, one at a time.
 */
public class AvatarSealBlock extends TickingBlock<AvatarSealBlockEntity> {
    public static final int ESSENCE_COST = 10;
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 3, 16), box(2, 3, 2, 14, 6, 14));

    public AvatarSealBlock(Properties props) {
        super(props, DungeonBlocks.AVATAR_SEAL_BE::get);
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

    private static List<Item> essences() {
        return List.of(MobRegistry.AIR_ESSENCE.get(), MobRegistry.WATER_ESSENCE.get(), MobRegistry.EARTH_ESSENCE.get(), MobRegistry.FIRE_ESSENCE.get());
    }

    private static int count(Inventory inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }

    private static void take(Inventory inv, Item item, int amount) {
        for (int i = 0; i < inv.getContainerSize() && amount > 0; i++) {
            ItemStack st = inv.getItem(i);
            if (!st.is(item)) continue;
            int n = Math.min(amount, st.getCount());
            st.shrink(n);
            amount -= n;
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof AvatarSealBlockEntity seal)) return InteractionResult.CONSUME;
        AvatarSpirit.Who who = AvatarSpirit.Who.born(state.getValue(Theme.PROPERTY).element);
        if (seal.bossAlive()) {
            player.displayClientMessage(Component.literal(who.title + " is already here!").withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        Inventory inv = player.getInventory();
        if (!player.getAbilities().instabuild) {
            for (Item e : essences()) {
                if (count(inv, e) >= ESSENCE_COST) continue;
                player.displayClientMessage(Component.literal("Carry " + ESSENCE_COST + " of each of the four Bending Essences to call "
                        + who.title + " back.").withStyle(ChatFormatting.GOLD), true);
                return InteractionResult.CONSUME;
            }
            for (Item e : essences()) take(inv, e, ESSENCE_COST);
            player.containerMenu.broadcastChanges();
        }
        seal.summon();
        return InteractionResult.CONSUME;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.8, pos.getY() + 0.5,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.8, 0, 0.04, 0);
        }
    }
}
