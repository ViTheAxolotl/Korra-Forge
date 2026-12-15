package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The Grove temple's entrance hall sits deep underground at a fixed depth. This block, in the middle of the hall,
 * builds the way in the first time it ticks (when a player comes near): a spiral root stair from the hall up to
 * wherever the ground is, and a great hollow tree on top with flared roots, branches and a full canopy. Then it
 * turns into an ordinary floor block.
 */
public class GroveEntranceBlockEntity extends DungeonBlockEntity {
    /** How far above the floor the hall's ceiling is (the stair carves up from there). */
    private static final int HALL = 9;
    private static final int TRUNK_H = 17;

    public GroveEntranceBlockEntity(BlockPos pos, BlockState st) {
        super(DungeonBlocks.GROVE_ENTRANCE_BE.get(), pos, st);
    }

    @Override
    public void serverTick() {
        ServerLevel sl = serverLevel();
        BlockPos at = worldPosition;
        int surface = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
        if (surface <= at.getY() + HALL + 1) surface = at.getY() + HALL + 2;
        RandomSource r = RandomSource.create(at.asLong());
        stair(sl, at, surface, r);
        tree(sl, new BlockPos(at.getX(), surface, at.getZ()), r);
        sl.setBlock(at, Blocks.DARK_OAK_WOOD.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static void put(ServerLevel sl, BlockPos p, BlockState s) {
        sl.setBlock(p, s, Block.UPDATE_CLIENTS);
    }

    private static boolean soft(BlockState s) {
        return s.isAir() || s.canBeReplaced() || s.getBlock() instanceof LeavesBlock || s.is(Blocks.SNOW);
    }

    // ---- the root stair ----

    private void stair(ServerLevel sl, BlockPos at, int surface, RandomSource r) {
        int cx = at.getX(), cz = at.getZ();
        BlockState wood = Blocks.DARK_OAK_WOOD.defaultBlockState();
        for (int y = at.getY() + 1; y < surface + 1; y++) {
            boolean inHall = y < at.getY() + HALL;
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    BlockPos p = new BlockPos(cx + dx, y, cz + dz);
                    if (d < 0.8) put(sl, p, wood);                                   // the root pillar in the middle
                    else if (d <= 3.4) { if (!inHall) put(sl, p, Blocks.AIR.defaultBlockState()); }
                    else if (d <= 4.5 && !inHall && y < surface - 1) {
                        BlockState wall = switch (r.nextInt(6)) {
                            case 0 -> Blocks.ROOTED_DIRT.defaultBlockState();
                            case 1 -> Blocks.MUD_BRICKS.defaultBlockState();
                            case 2 -> Blocks.MUD_BRICKS.defaultBlockState();
                            default -> Blocks.COBBLESTONE.defaultBlockState();
                        };
                        put(sl, p, wall);
                    }
                }
            }
            // a light in the wall every few blocks
            if (!inHall && y % 6 == 0) put(sl, new BlockPos(cx + 4, y, cz), Blocks.VERDANT_FROGLIGHT.defaultBlockState());
        }
        // the steps: 16 to a turn, wide enough to walk, curling round the pillar from the hall floor up
        int steps = surface - at.getY();
        for (int i = 0; i <= steps; i++) {
            int y = at.getY() + i;
            for (int k = 0; k < 4; k++) {
                double a = (i + k / 4.0) * 2 * Math.PI / 16;
                for (double rr = 1.2; rr <= 3.4; rr += 0.55) {
                    BlockPos p = new BlockPos(cx + (int) Math.round(rr * Math.cos(a)), y, cz + (int) Math.round(rr * Math.sin(a)));
                    if (p.getX() == cx && p.getZ() == cz) continue;
                    put(sl, p, i % 4 == 0 ? Blocks.MUD_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                    for (int h = 1; h <= 3; h++) {
                        BlockPos above = p.above(h);
                        if (above.getY() < surface && !sl.getBlockState(above).is(Blocks.STONE_BRICKS)
                                && !sl.getBlockState(above).is(Blocks.MUD_BRICKS) && above.getY() >= at.getY() + HALL) {
                            put(sl, above, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
        }
    }

    // ---- the great hollow tree ----

    private void tree(ServerLevel sl, BlockPos base, RandomSource r) {
        int cx = base.getX(), cz = base.getZ(), y0 = base.getY();
        BlockState bark = Blocks.DARK_OAK_WOOD.defaultBlockState();
        // a few blocks of ground under the tree, so it never floats
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                if (dx * dx + dz * dz > 30) continue;
                for (int y = y0 - 1; y >= y0 - 4; y--) {
                    BlockPos p = new BlockPos(cx + dx, y, cz + dz);
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d <= 3.4) continue;   // the stair shaft
                    if (sl.getBlockState(p).isAir() || sl.getBlockState(p).canBeReplaced()) put(sl, p, Blocks.DIRT.defaultBlockState());
                }
            }
        }
        // the trunk: wide at the foot, narrowing, a little lumpy; hollow inside
        for (int y = 0; y < TRUNK_H; y++) {
            double t = y / (double) TRUNK_H;
            double outer = 5.2 - 1.9 * Math.pow(t, 0.7);
            double inner = Math.max(2.3, outer - 1.6);
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    double ang = Math.atan2(dz, dx);
                    double lump = 0.35 * Math.sin(ang * 5 + y * 0.4) + 0.25 * Math.sin(ang * 3 - y * 0.25);
                    double d = Math.sqrt(dx * dx + dz * dz);
                    BlockPos p = new BlockPos(cx + dx, y0 + y, cz + dz);
                    if (d <= outer + lump && d > inner) put(sl, p, bark);
                    else if (d <= inner) put(sl, p, Blocks.AIR.defaultBlockState());
                }
            }
        }
        // the doorway: an arch on the south side
        for (int y = 0; y < 4; y++) {
            for (int w = -1; w <= 1; w++) {
                if (y == 3 && w != 0) continue;
                for (int dz = 2; dz <= 6; dz++) put(sl, new BlockPos(cx + w, y0 + y, cz + dz), Blocks.AIR.defaultBlockState());
            }
        }
        // a floor ring inside, round the top of the stair
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                BlockPos p = new BlockPos(cx + dx, y0 - 1, cz + dz);
                if (d > 2.6 && d <= 3.6) put(sl, p, Blocks.PACKED_MUD.defaultBlockState());
            }
        }
        // flared roots that dive into the ground
        for (int i = 0; i < 7; i++) {
            double a = i * 2 * Math.PI / 7 + r.nextDouble() * 0.4;
            if (Math.abs(Math.sin(a) - 1) < 0.15) continue;   // keep the doorway clear
            int len = 4 + r.nextInt(3);
            for (int s = 0; s < len; s++) {
                double d = 4.5 + s;
                int x = cx + (int) Math.round(Math.cos(a) * d), z = cz + (int) Math.round(Math.sin(a) * d);
                int top = y0 + Math.max(0, 3 - s);
                for (int y = top; y >= y0 - 2; y--) {
                    Direction.Axis ax = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? Direction.Axis.X : Direction.Axis.Z;
                    put(sl, new BlockPos(x, y, z), Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, y == top ? ax : Direction.Axis.Y));
                }
            }
        }
        // branches, each ending in a cloud of leaves
        int top = y0 + TRUNK_H;
        for (int i = 0; i < 5; i++) {
            double a = i * 2 * Math.PI / 5 + r.nextDouble() * 0.5;
            int len = 5 + r.nextInt(3), rise = 2 + r.nextInt(3);
            double x = cx, y = top - 3 - r.nextInt(3), z = cz;
            for (int s = 0; s < len; s++) {
                x += Math.cos(a); z += Math.sin(a); y += rise / (double) len;
                Direction.Axis ax = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? Direction.Axis.X : Direction.Axis.Z;
                put(sl, BlockPos.containing(x, y, z), Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, ax));
            }
            leaves(sl, BlockPos.containing(x, y + 1, z), 3.2 + r.nextDouble(), r);
        }
        for (int y = 0; y < 3; y++) {      // the crown closes over the top
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx * dx + dz * dz <= 9) put(sl, new BlockPos(cx + dx, top + y, cz + dz), bark);
                }
            }
        }
        leaves(sl, new BlockPos(cx, top + 4, cz), 5.5, r);
    }

    private static void leaves(ServerLevel sl, BlockPos c, double radius, RandomSource r) {
        int R = (int) Math.ceil(radius);
        for (int dx = -R; dx <= R; dx++) {
            for (int dy = -R + 1; dy <= R - 1; dy++) {
                for (int dz = -R; dz <= R; dz++) {
                    double d = dx * dx + dy * dy * 1.6 + dz * dz;
                    if (d > radius * radius - r.nextDouble() * 3) continue;
                    BlockPos p = c.offset(dx, dy, dz);
                    if (!soft(sl.getBlockState(p))) continue;
                    BlockState leaf = switch (r.nextInt(5)) {
                        case 0 -> Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState();
                        case 1, 2 -> Blocks.AZALEA_LEAVES.defaultBlockState();
                        default -> Blocks.DARK_OAK_LEAVES.defaultBlockState();
                    };
                    put(sl, p, leaf.setValue(LeavesBlock.PERSISTENT, true));
                }
            }
        }
    }
}
