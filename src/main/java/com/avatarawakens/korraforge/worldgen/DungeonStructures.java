package com.avatarawakens.korraforge.worldgen;

import com.avatarawakens.korraforge.KorraForge;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Registers the big overworld dungeons' structure type and its two kinds of piece (2.8.0). */
public final class DungeonStructures {
    public static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, KorraForge.MODID);
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, KorraForge.MODID);

    public static final RegistryObject<StructureType<DungeonStructure>> DUNGEON = TYPES.register("dungeon", DungeonStructures::dungeonType);
    public static final RegistryObject<StructurePieceType> TILE = PIECES.register("dungeon_tile",
            () -> (StructurePieceType.StructureTemplateType) DungeonTilePiece::new);
    public static final RegistryObject<StructurePieceType> FOOTING = PIECES.register("dungeon_footing",
            () -> (StructurePieceType.ContextlessType) DungeonFootingPiece::new);

    private DungeonStructures() {}

    private static StructureType<DungeonStructure> dungeonType() {
        return () -> DungeonStructure.CODEC;
    }

    public static void init(IEventBus modBus) {
        TYPES.register(modBus);
        PIECES.register(modBus);
    }
}
