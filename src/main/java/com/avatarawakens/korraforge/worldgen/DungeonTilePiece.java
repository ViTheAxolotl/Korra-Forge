package com.avatarawakens.korraforge.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** One 48 x 48 column of a big dungeon (a saved template under structures/ow/<element>/), set down with the dungeon's turn. */
public class DungeonTilePiece extends TemplateStructurePiece {
    public DungeonTilePiece(StructureTemplateManager manager, ResourceLocation id, BlockPos origin, Rotation rotation) {
        super(DungeonStructures.TILE.get(), 0, manager, id, id.toString(), settings(rotation), origin);
    }

    public DungeonTilePiece(StructureTemplateManager manager, CompoundTag tag) {
        super(DungeonStructures.TILE.get(), tag, manager, id -> settings(Rotation.valueOf(tag.getString("Rot"))));
    }

    private static StructurePlaceSettings settings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE).setIgnoreEntities(true).setKeepLiquids(false);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", placeSettings.getRotation().name());
    }

    @Override
    protected void handleDataMarker(String marker, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
        // the templates use no data markers
    }
}
