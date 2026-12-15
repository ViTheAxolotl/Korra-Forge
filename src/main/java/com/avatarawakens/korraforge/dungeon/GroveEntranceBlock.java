package com.avatarawakens.korraforge.dungeon;

/** Grove Entrance: sits in the Grove temple's buried hall and builds the root stair and hollow tree above it once. */
public class GroveEntranceBlock extends TickingBlock<GroveEntranceBlockEntity> {
    public GroveEntranceBlock(Properties props) {
        super(props, DungeonBlocks.GROVE_ENTRANCE_BE::get);
    }
}
