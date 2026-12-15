package com.avatarawakens.korraforge.worldgen;

import com.avatarawakens.korraforge.KorraForge;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * The big overworld dungeons (2.8.0): one structure made of 48 x 48 tiles that are written by dungeons/gen_ow.py as
 * structures/ow/&lt;element&gt;/t_&lt;i&gt;_&lt;j&gt;.nbt (tile i, j starts 48 * i, 48 * j blocks from the dungeon's corner). The dungeon is
 * turned at random, and set at the height the ground gives it:
 * <ul>
 * <li>"sky": floats; its way in is a stair tower (at the anchor) that starts on the ground, so the dungeon is set
 *     level with the ground at the tower, and the tower is given stone footings down to solid ground;</li>
 * <li>"sunk": buried below the lowest ground under its footprint;</li>
 * <li>"deep": at a fixed height (fixed_y), whatever the ground does.</li>
 * </ul>
 */
public class DungeonStructure extends Structure {
    public static final Codec<DungeonStructure> CODEC = RecordCodecBuilder.<DungeonStructure>mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("folder").forGetter(s -> s.folder),
            Codec.STRING.fieldOf("mode").forGetter(s -> s.mode),
            Codec.INT.fieldOf("width").forGetter(s -> s.width),
            Codec.INT.fieldOf("height").forGetter(s -> s.height),
            Codec.INT.fieldOf("length").forGetter(s -> s.length),
            Codec.INT.fieldOf("ground").forGetter(s -> s.ground),
            Codec.INT.optionalFieldOf("anchor_x", -1).forGetter(s -> s.anchorX),
            Codec.INT.optionalFieldOf("anchor_z", -1).forGetter(s -> s.anchorZ),
            Codec.STRING.optionalFieldOf("footing", "minecraft:stone_bricks").forGetter(s -> s.footing),
            Codec.INT.optionalFieldOf("fixed_y", Integer.MIN_VALUE).forGetter(s -> s.fixedY)
    ).apply(i, DungeonStructure::new)).codec();

    private static final int TILE = 48;
    private final String folder, mode, footing;
    private final int width, height, length, ground, anchorX, anchorZ, fixedY;

    public DungeonStructure(StructureSettings settings, String folder, String mode, int width, int height, int length, int ground,
                            int anchorX, int anchorZ, String footing, int fixedY) {
        super(settings);
        this.folder = folder;
        this.mode = mode;
        this.width = width;
        this.height = height;
        this.length = length;
        this.ground = ground;
        this.anchorX = anchorX;
        this.anchorZ = anchorZ;
        this.footing = footing;
        this.fixedY = fixedY;
    }

    @Override
    public StructureType<?> type() {
        return DungeonStructures.DUNGEON.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        Rotation rot = Rotation.getRandom(ctx.random());
        // where the whole dungeon goes once turned: its corner blocks, turned, give its box
        BlockPos a = new BlockPos(0, 0, 0).rotate(rot), b = new BlockPos(width - 1, 0, length - 1).rotate(rot);
        int rotMinX = Math.min(a.getX(), b.getX()), rotMinZ = Math.min(a.getZ(), b.getZ());
        int sizeX = Math.abs(a.getX() - b.getX()) + 1, sizeZ = Math.abs(a.getZ() - b.getZ()) + 1;
        int minX = chunk.getMiddleBlockX() - sizeX / 2, minZ = chunk.getMiddleBlockZ() - sizeZ / 2;

        // the ground under it ("sunk" ones sit on the sea floor, so look under the water)
        Heightmap.Types map = mode.equals("sunk") ? Heightmap.Types.OCEAN_FLOOR_WG : Heightmap.Types.WORLD_SURFACE_WG;
        List<Integer> heights = new ArrayList<>();
        for (int x = minX; x < minX + sizeX; x += 6) {
            for (int z = minZ; z < minZ + sizeZ; z += 6) {
                heights.add(ctx.chunkGenerator().getBaseHeight(x, z, map, ctx.heightAccessor(), ctx.randomState()));
            }
        }
        Collections.sort(heights);
        int surface = mode.equals("sunk") ? heights.get(0) : heights.get(heights.size() / 2);
        BlockPos anchor = null;
        if (anchorX >= 0) {
            BlockPos r = new BlockPos(anchorX, 0, anchorZ).rotate(rot);
            anchor = new BlockPos(minX + r.getX() - rotMinX, 0, minZ + r.getZ() - rotMinZ);
            int top = surface;
            for (int dx = -3; dx <= 3; dx += 3) {
                for (int dz = -3; dz <= 3; dz += 3) {
                    top = Math.max(top, ctx.chunkGenerator().getBaseHeight(anchor.getX() + dx, anchor.getZ() + dz,
                            map, ctx.heightAccessor(), ctx.randomState()));
                }
            }
            if (mode.equals("sky")) surface = top;
        }
        int minBuild = ctx.heightAccessor().getMinBuildHeight(), maxBuild = ctx.heightAccessor().getMaxBuildHeight();
        // "deep" dungeons (the Underground Grove) sit at a fixed height whatever the ground does
        int minY = Math.max(minBuild + 2, Math.min(fixedY != Integer.MIN_VALUE ? fixedY : surface - ground, maxBuild - height - 2));
        BlockPos start = new BlockPos(chunk.getMiddleBlockX(), minY, chunk.getMiddleBlockZ());
        BlockPos anchorAt = anchor;
        return Optional.of(new GenerationStub(start, builder -> {
            for (int i = 0; i * TILE < width; i++) {
                for (int j = 0; j * TILE < length; j++) {
                    ResourceLocation id = new ResourceLocation(KorraForge.MODID, folder + "/t_" + i + "_" + j);
                    Optional<StructureTemplate> found = ctx.structureTemplateManager().get(id);
                    if (found.isEmpty()) continue;
                    int tx = i * TILE, tz = j * TILE;
                    int tw = Math.min(TILE, width - tx), tl = Math.min(TILE, length - tz);
                    BlockPos c1 = new BlockPos(tx, 0, tz).rotate(rot), c2 = new BlockPos(tx + tw - 1, 0, tz + tl - 1).rotate(rot);
                    BlockPos corner = new BlockPos(minX + Math.min(c1.getX(), c2.getX()) - rotMinX, minY,
                            minZ + Math.min(c1.getZ(), c2.getZ()) - rotMinZ);
                    BlockPos origin = found.get().getZeroPositionWithTransform(corner, Mirror.NONE, rot);
                    builder.addPiece(new DungeonTilePiece(ctx.structureTemplateManager(), id, origin, rot));
                }
            }
            if (anchorAt != null && mode.equals("sky")) {
                Block fill = BuiltInRegistries.BLOCK.get(new ResourceLocation(footing));
                builder.addPiece(new DungeonFootingPiece(new BoundingBox(anchorAt.getX() - 3, Math.max(minBuild, minY - 64), anchorAt.getZ() - 3,
                        anchorAt.getX() + 3, minY - 1, anchorAt.getZ() + 3), fill.defaultBlockState()));
            }
        }));
    }
}
