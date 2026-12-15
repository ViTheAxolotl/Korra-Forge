package com.avatarawakens.korraforge.spirit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The rift between worlds: two of these stand in the middle of a ring of four Spirit Pedestals while each holds a
 * different element's artifact. Step in to enter the Spirit Realm. The RETURN kind stands on the realm's arrival
 * stone and leads back; the GATE kind is a Spirit Gate (a lasting link to the overworld, see SpiritRealm). A ring's
 * rift checks every second that its ring is still whole and closes if it isn't.
 */
public class SpiritRiftBlock extends Block {
    public static final BooleanProperty RETURN = BooleanProperty.create("return");
    /** A Spirit Gate: the lasting link between a Spirit Shrine in the realm and the same spot in the overworld. */
    public static final BooleanProperty GATE = BooleanProperty.create("gate");
    private static final VoxelShape OUTLINE = box(4, 0, 4, 12, 16, 12);

    public SpiritRiftBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(RETURN, false).setValue(GATE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RETURN, GATE);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return OUTLINE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return ItemStack.EMPTY;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && !state.getValue(RETURN) && !state.getValue(GATE)) level.scheduleTick(pos, this, 20);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(RETURN) || state.getValue(GATE)) return;
        BlockPos base = base(level, pos);
        if (!SpiritRealm.ringComplete(level, base)) {
            SpiritRealm.close(level, base);
            return;
        }
        level.scheduleTick(pos, this, 20);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player) || player.isPassenger() || player.isSpectator()) return;
        BlockPos base = base(level, pos);
        if (state.getValue(GATE)) SpiritRealm.gate(player, base);
        else if (state.getValue(RETURN)) SpiritRealm.leave(player);
        else SpiritRealm.enter(player, base);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        for (int i = 0; i < 2; i++) {
            level.addParticle(random.nextBoolean() ? ParticleTypes.END_ROD : ParticleTypes.PORTAL,
                    pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + random.nextDouble(), pos.getZ() + 0.2 + random.nextDouble() * 0.6,
                    (random.nextDouble() - 0.5) * 0.04, 0.03, (random.nextDouble() - 0.5) * 0.04);
        }
    }

    /** Stacked rift blocks draw as one unbroken pillar: no faces between them. */
    @Override
    public boolean skipRendering(BlockState state, BlockState next, net.minecraft.core.Direction side) {
        return (next.is(this) && side.getAxis() == net.minecraft.core.Direction.Axis.Y) || super.skipRendering(state, next, side);
    }

    /** The lowest block of the rift this one is part of. */
    private BlockPos base(net.minecraft.world.level.Level level, BlockPos pos) {
        BlockPos base = pos;
        for (int i = 0; i < SpiritRealm.RIFT_HEIGHT && level.getBlockState(base.below()).is(this); i++) base = base.below();
        return base;
    }
}
