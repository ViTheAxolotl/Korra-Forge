package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Puzzle Controller, hidden under a puzzle room's floor. Watches the room's puzzle (see {@link PuzzleType}); when
 * it's solved, the room's seals open and any Sleeping Stone wakes into a bridge. A day later, with nobody around,
 * the room resets.
 */
public class PuzzleControllerBlockEntity extends DungeonBlockEntity {
    public static final int RADIUS = 10;
    private boolean solved;
    /** Solved for good: never resets (a Spirit Shrine whose gate has been woken). */
    private boolean locked;
    private long solvedAt;
    /** SEQUENCE: the order to repeat (indexes into nodes), how far the player is, and the show timer. */
    private int[] order = new int[0];
    private int progress;
    private int showStep = -1, showTimer, idle;
    private final List<BlockPos> nodes = new ArrayList<>();
    private boolean scanned;
    /** VANES: the way every vane must face, as a horizontal 2D data value (0 south, 1 west, 2 north, 3 east). */
    private int target = 2;
    /** TIDE: how many layers of the pool are filled right now, and whether that was ever set. */
    private int tideLevel;
    private boolean tideKnown;
    /** TIDE: the pool began flooded (the puzzle is to drain it) or dry (to flood it). */
    private boolean tideStartFlooded;
    private final List<BlockPos> marks = new ArrayList<>();

    public PuzzleControllerBlockEntity(BlockPos pos, BlockState st) {
        super(DungeonBlocks.PUZZLE_CONTROLLER_BE.get(), pos, st);
    }

    private PuzzleType type() {
        return getBlockState().getValue(PuzzleType.PROPERTY);
    }

    public boolean isSolved() { return solved; }

    /** Keep this puzzle solved (and its seals open) forever. */
    public void lockSolved() {
        if (!solved) solve();
        locked = true;
        setChanged();
    }

    private void scan() {
        scanned = true;
        nodes.clear();
        marks.clear();
        boolean tide = type() == PuzzleType.TIDE || type() == PuzzleType.SLAG;
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-RADIUS, tide ? -12 : -3, -RADIUS), worldPosition.offset(RADIUS, tide ? 10 : 8, RADIUS))) {
            BlockState s = level.getBlockState(p);
            if (tide && s.is(Blocks.LIGHT)) marks.add(p.immutable());
            boolean node = switch (type()) {
                case SEQUENCE -> s.getBlock() instanceof PuzzleNodeBlock;
                case LEVERS -> s.getBlock() instanceof LeverBlock;
                case FOUNTAINS -> s.is(Blocks.CAULDRON) || s.is(Blocks.WATER_CAULDRON);
                case COLLAPSE -> false;
                case VANES -> s.getBlock() instanceof WeatherVaneBlock;
                case TIDE, SLAG -> s.getBlock() instanceof LeverBlock;
                case PLATES -> s.getBlock() instanceof net.minecraft.world.level.block.BasePressurePlateBlock;
            };
            if (node) nodes.add(p.immutable());
        }
        if (type() == PuzzleType.VANES) {
            findTarget();
            // Clockwise round the room, seen from above (the order the vanes turn each other in).
            nodes.sort(Comparator.<BlockPos>comparingDouble(p -> Math.atan2(p.getZ() - worldPosition.getZ(), p.getX() - worldPosition.getX())));
        } else {
            // Left to right, as you face them (a stable order for the sequence).
            nodes.sort(Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getY));
        }
        if (type() == PuzzleType.SEQUENCE && order.length != nodes.size() && !nodes.isEmpty()) newOrder();
    }

    private void newOrder() {
        int n = nodes.size();
        order = new int[Math.min(6, n + 1)];
        for (int i = 0; i < order.length; i++) {
            int pick;
            do pick = level.random.nextInt(n); while (i > 0 && pick == order[i - 1] && n > 1);
            order[i] = pick;
        }
        progress = 0;
        setChanged();
    }

    @Override
    public void serverTick() {
        if (!scanned) scan();
        long now = level.getGameTime();
        if (solved) {
            if (!locked && now % 40 == 0 && now - solvedAt > GuardSpawnerBlockEntity.RESET_TICKS && !anyoneNear(24) && type() != PuzzleType.COLLAPSE && type() != PuzzleType.TIDE && type() != PuzzleType.SLAG) reset();
            return;
        }
        switch (type()) {
            case SEQUENCE -> tickSequence();
            case LEVERS -> { if (now % 10 == 0 && leversRight()) solve(); }
            case FOUNTAINS -> { if (now % 10 == 0 && fountainsFull()) solve(); }
            case COLLAPSE -> { if (now % 5 == 0 && playerNear(3)) collapse(); }
            case VANES -> { if (now % 10 == 0 && vanesRight()) solve(); }
            case TIDE, SLAG -> tickTide(now);
            case PLATES -> { if (now % 10 == 0 && platesDown()) solve(); }
        }
    }

    // ---- PLATES ----

    private boolean platesDown() {
        if (nodes.isEmpty()) return false;
        for (BlockPos p : nodes) {
            BlockState st = level.getBlockState(p);
            if (!(st.getBlock() instanceof net.minecraft.world.level.block.BasePressurePlateBlock)) return false;
            boolean down = st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)
                    ? st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)
                    : st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER)
                    && st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER) > 0;
            if (!down) return false;
        }
        return true;
    }

    // ---- TIDE ----

    private boolean anyLeverOn() {
        for (BlockPos p : nodes) {
            BlockState st = level.getBlockState(p);
            if (st.getBlock() instanceof LeverBlock && st.getValue(LeverBlock.POWERED)) return true;
        }
        return false;
    }

    private void tickTide(long now) {
        if (marks.size() < 2 || nodes.isEmpty()) return;
        BlockPos a = marks.get(0), b = marks.get(1);
        // The two Light markers sit just outside the pool's far corners; the pool is the box between them, a block in.
        int minY = Math.min(a.getY(), b.getY()) + 1, maxY = Math.max(a.getY(), b.getY()) - 1;
        int h = maxY - minY + 1;
        if (h < 1) return;
        boolean flood = anyLeverOn();
        Block fluid = type() == PuzzleType.SLAG ? Blocks.LAVA : Blocks.WATER;
        if (!tideKnown) {
            // First time seen: take the generator's word that levers and water agree.
            tideLevel = flood ? h : 0;
            tideStartFlooded = flood;
            tideKnown = true;
            setChanged();
        }
        if (now % 4 == 0) {
            int goal = flood ? h : 0;
            if (tideLevel != goal) {
                boolean up = goal > tideLevel;
                int y = minY + (up ? tideLevel : tideLevel - 1);
                int x0 = Math.min(a.getX(), b.getX()) + 1, x1 = Math.max(a.getX(), b.getX()) - 1;
                int z0 = Math.min(a.getZ(), b.getZ()) + 1, z1 = Math.max(a.getZ(), b.getZ()) - 1;
                for (int x = x0; x <= x1; x++) {
                    for (int z = z0; z <= z1; z++) {
                        BlockPos p = new BlockPos(x, y, z);
                        BlockState cur = level.getBlockState(p);
                        if (up && cur.isAir()) level.setBlock(p, fluid.defaultBlockState(), Block.UPDATE_ALL);
                        else if (!up && cur.is(fluid)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                tideLevel += up ? 1 : -1;
                if (now % 16 == 0) level.playSound(null, new BlockPos((x0 + x1) / 2, y, (z0 + z1) / 2), type() == PuzzleType.SLAG ? SoundEvents.BUCKET_EMPTY_LAVA : SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0f, up ? 0.7f : 0.5f);
                setChanged();
            }
        }
        if (tideStartFlooded ? (!flood && tideLevel == 0) : (flood && tideLevel == h)) solve();
    }

    // ---- SEQUENCE ----

    private void tickSequence() {
        if (nodes.isEmpty() || order.length == 0) return;
        if (showStep >= 0) {
            if (--showTimer > 0) return;
            if (showStep >= order.length) {
                showStep = -1;
                idle = 0;
                return;
            }
            flash(order[showStep], 1.0f);
            showStep++;
            showTimer = 16;
            return;
        }
        // Show the order again every ~8 s while a player is near and not in the middle of answering.
        if (++idle > 160 && progress == 0 && playerNear(RADIUS + 2)) {
            showStep = 0;
            showTimer = 10;
        }
    }

    private void flash(int i, float volume) {
        BlockPos p = nodes.get(i);
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof PuzzleNodeBlock node) node.flash((ServerLevel) level, p, s, i, volume);
    }

    /** A player used a node (chime/brazier). */
    public void press(BlockPos node) {
        if (solved || type() != PuzzleType.SEQUENCE || showStep >= 0) return;
        if (!scanned) scan();
        int i = nodes.indexOf(node);
        if (i < 0 || order.length == 0) return;
        idle = 0;
        flash(i, 1.0f);
        if (order[progress] == i) {
            progress++;
            if (progress >= order.length) solve();
        } else {
            progress = 0;
            level.playSound(null, worldPosition.above(2), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0f, 0.5f);
            ((ServerLevel) level).sendParticles(ParticleTypes.SMOKE, node.getX() + 0.5, node.getY() + 1, node.getZ() + 0.5, 10, 0.2, 0.2, 0.2, 0.02);
            for (BlockPos p : nodes) {
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof PuzzleNodeBlock n) n.douse(level, p, s);
            }
        }
        setChanged();
    }

    // ---- LEVERS / FOUNTAINS ----

    private boolean leversRight() {
        if (nodes.isEmpty()) return false;
        for (BlockPos p : nodes) {
            BlockState lever = level.getBlockState(p);
            if (!(lever.getBlock() instanceof LeverBlock)) return false;
            boolean want = level.getBlockState(p.above(2)).getLightEmission() > 0;
            if (lever.getValue(LeverBlock.POWERED) != want) return false;
        }
        return true;
    }

    private boolean fountainsFull() {
        if (nodes.isEmpty()) return false;
        for (BlockPos p : nodes) {
            BlockState s = level.getBlockState(p);
            if (!s.is(Blocks.WATER_CAULDRON) || s.getValue(LayeredCauldronBlock.LEVEL) < 3) return false;
        }
        return true;
    }

    // ---- VANES ----

    /** The lit tower (a Redstone Lamp on a pillar) marks the way the vanes must face: whichever side of the room it is on. */
    private void findTarget() {
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-RADIUS, -3, -RADIUS), worldPosition.offset(RADIUS, 8, RADIUS))) {
            if (level.getBlockState(p).is(Blocks.REDSTONE_LAMP)) {
                target = Direction.getNearest(p.getX() - worldPosition.getX(), 0, p.getZ() - worldPosition.getZ()).get2DDataValue();
                return;
            }
        }
    }

    private Direction targetDirection() {
        return Direction.from2DDataValue(Math.floorMod(target, 4));
    }

    private boolean vanesRight() {
        if (nodes.isEmpty()) return false;
        for (BlockPos p : nodes) {
            BlockState vane = level.getBlockState(p);
            if (!(vane.getBlock() instanceof WeatherVaneBlock) || vane.getValue(WeatherVaneBlock.FACING) != targetDirection()) return false;
        }
        return true;
    }

    private void spin(BlockPos pos, int quarterTurns) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof WeatherVaneBlock)) return;
        Direction d = s.getValue(WeatherVaneBlock.FACING);
        for (int i = 0; i < quarterTurns; i++) d = d.getClockWise();
        level.setBlock(pos, s.setValue(WeatherVaneBlock.FACING, d), Block.UPDATE_ALL);
    }

    /** A player turned a vane: it turns a quarter, and the next vane round the room turns a half. */
    public void turnVane(BlockPos vane) {
        if (solved || type() != PuzzleType.VANES) return;
        if (!scanned) scan();
        int i = nodes.indexOf(vane);
        if (i < 0) return;
        spin(vane, 1);
        spin(nodes.get((i + 1) % nodes.size()), 2);
        level.playSound(null, vane, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.0f, 0.7f + 0.2f * i);
        ((ServerLevel) level).sendParticles(ParticleTypes.CLOUD, vane.getX() + 0.5, vane.getY() + 1.2, vane.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.02);
        setChanged();
    }

    /** Mixes the vanes up: from the answer, a few random turns (so there is always a way back). */
    private void scramble() {
        if (nodes.isEmpty()) return;
        for (BlockPos p : nodes) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof WeatherVaneBlock) level.setBlock(p, s.setValue(WeatherVaneBlock.FACING, targetDirection()), Block.UPDATE_ALL);
        }
        for (int k = 0; k < 6 || vanesRight(); k++) {
            int i = level.random.nextInt(nodes.size());
            spin(nodes.get(i), 1);
            spin(nodes.get((i + 1) % nodes.size()), 2);
        }
    }

    // ---- COLLAPSE ----

    private void collapse() {
        solved = true;
        solvedAt = level.getGameTime();
        level.playSound(null, worldPosition, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.5f, 0.6f);
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-RADIUS, 0, -RADIUS), worldPosition.offset(RADIUS, 8, RADIUS))) {
            if (level.getBlockState(p).is(DungeonBlocks.LOOSE_CEILING.get())) {
                BlockPos at = p.immutable();
                FallingBlockEntity.fall(level, at, Blocks.GRAVEL.defaultBlockState());
            }
        }
        setChanged();
    }

    // ---- solved / reset ----

    private void solve() {
        solved = true;
        solvedAt = level.getGameTime();
        progress = 0;
        SealBlock.setAll(level, worldPosition, 14, true, true);
        SleepingStoneBlock.setAll(level, worldPosition, 14, true);
        level.playSound(null, worldPosition.above(2), SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.0f, 1.2f);
        ((ServerLevel) level).sendParticles(ParticleTypes.TOTEM_OF_UNDYING, worldPosition.getX() + 0.5, worldPosition.getY() + 2,
                worldPosition.getZ() + 0.5, 40, 1.5, 1, 1.5, 0.2);
        setChanged();
    }

    private void reset() {
        solved = false;
        progress = 0;
        if (type() == PuzzleType.LEVERS) {
            for (BlockPos p : nodes) {
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof LeverBlock) level.setBlock(p, s.setValue(LeverBlock.POWERED, false), Block.UPDATE_ALL);
            }
        } else if (type() == PuzzleType.FOUNTAINS) {
            for (BlockPos p : nodes) if (level.getBlockState(p).is(Blocks.WATER_CAULDRON)) level.setBlock(p, Blocks.CAULDRON.defaultBlockState(), Block.UPDATE_ALL);
        } else if (type() == PuzzleType.SEQUENCE) {
            newOrder();
        } else if (type() == PuzzleType.VANES) {
            if (!scanned) scan();
            scramble();
        }
        SealBlock.setAll(level, worldPosition, 14, false, true);
        SleepingStoneBlock.setAll(level, worldPosition, 14, false);
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("Solved", solved);
        tag.putBoolean("Locked", locked);
        tag.putLong("SolvedAt", solvedAt);
        tag.putIntArray("Order", order);
        tag.putInt("Target", target);
        tag.putInt("TideLevel", tideLevel);
        tag.putBoolean("TideKnown", tideKnown);
        tag.putBoolean("TideStart", tideStartFlooded);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        solved = tag.getBoolean("Solved");
        locked = tag.getBoolean("Locked");
        solvedAt = tag.getLong("SolvedAt");
        order = tag.getIntArray("Order");
        if (tag.contains("Target")) target = tag.getInt("Target");
        tideLevel = tag.getInt("TideLevel");
        tideKnown = tag.getBoolean("TideKnown");
        tideStartFlooded = tag.getBoolean("TideStart");
    }

    /** The controller for a node within reach, or null. */
    public static PuzzleControllerBlockEntity near(net.minecraft.world.level.Level level, BlockPos node) {
        for (BlockPos p : BlockPos.betweenClosed(node.offset(-RADIUS, -8, -RADIUS), node.offset(RADIUS, 3, RADIUS))) {
            if (level.getBlockEntity(p) instanceof PuzzleControllerBlockEntity c) return c;
        }
        return null;
    }
}
