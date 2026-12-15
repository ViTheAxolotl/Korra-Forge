package com.avatarawakens.korraforge.dungeon;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.BendingItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** The dungeon blocks (1.3.0): seals, guard spawners, puzzles, vents, the altar, and the Spirit Anvil. */
public final class DungeonBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, KorraForge.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, KorraForge.MODID);
    private static final List<RegistryObject<Item>> ITEMS = new ArrayList<>();

    /** Dungeon fixtures can't be broken (outside creative), so rooms and puzzles stay whole. */
    private static BlockBehaviour.Properties fixture(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(-1.0f, 3_600_000f).noLootTable().pushReaction(PushReaction.BLOCK);
    }

    public static final RegistryObject<Block> SPIRIT_ANVIL = block("spirit_anvil", () -> new SpiritAnvilBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).requiresCorrectToolForDrops().strength(5.0f, 1200f)
                    .sound(SoundType.ANVIL).pushReaction(PushReaction.BLOCK)));
    public static final RegistryObject<Block> SEAL = block("elemental_seal", () -> new SealBlock(fixture(MapColor.COLOR_LIGHT_BLUE)
            .noOcclusion().sound(SoundType.AMETHYST).lightLevel(s -> s.getValue(SealBlock.OPEN) ? 0 : 7)
            .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
    public static final RegistryObject<Block> GUARD_SPAWNER = block("guard_spawner", () -> new GuardSpawnerBlock(fixture(MapColor.STONE)
            .lightLevel(s -> 4)));
    public static final RegistryObject<Block> PUZZLE_CONTROLLER = block("puzzle_controller", () -> new PuzzleControllerBlock(fixture(MapColor.STONE)));
    public static final RegistryObject<Block> WIND_CHIME = block("wind_chime", () -> new ChimeBlock(fixture(MapColor.COLOR_LIGHT_BLUE)
            .sound(SoundType.AMETHYST)));
    public static final RegistryObject<Block> BRAZIER = block("brazier", () -> new BrazierBlock(fixture(MapColor.COLOR_BLACK)
            .sound(SoundType.METAL).lightLevel(s -> s.getValue(BrazierBlock.LIT) ? 15 : 3)));
    public static final RegistryObject<Block> SLEEPING_STONE = block("sleeping_stone", () -> new SleepingStoneBlock(fixture(MapColor.STONE)
            .noOcclusion().isViewBlocking((s, l, p) -> s.getValue(SleepingStoneBlock.AWAKE))
            .isSuffocating((s, l, p) -> s.getValue(SleepingStoneBlock.AWAKE)).sound(SoundType.STONE)));
    public static final RegistryObject<Block> UPDRAFT_VENT = block("updraft_vent", () -> new VentBlock(fixture(MapColor.SNOW)
            .noOcclusion().sound(SoundType.METAL), VentBlock.Kind.UPDRAFT));
    public static final RegistryObject<Block> SKY_UPDRAFT_VENT = block("sky_updraft_vent", () -> new VentBlock(fixture(MapColor.SNOW)
            .noOcclusion().sound(SoundType.METAL).lightLevel(s -> 6), VentBlock.Kind.SKY_UPDRAFT));
    public static final RegistryObject<Block> FIRE_VENT = block("fire_vent", () -> new VentBlock(fixture(MapColor.COLOR_BLACK)
            .sound(SoundType.NETHER_BRICKS).lightLevel(s -> 5), VentBlock.Kind.FIRE));
    public static final RegistryObject<Block> LOOSE_CEILING = block("loose_ceiling", () -> new Block(
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.6f).sound(SoundType.ROOTED_DIRT)));
    public static final RegistryObject<Block> GROVE_ENTRANCE = block("grove_entrance", () -> new GroveEntranceBlock(fixture(MapColor.DIRT)
            .sound(SoundType.ROOTED_DIRT)));
    /** Overworld mega dungeons (2.8.0): clouds that fade underfoot, and vanes to turn. */
    public static final RegistryObject<Block> CLOUD_STEP = block("cloud_step", () -> new CloudStepBlock(fixture(MapColor.SNOW)
            .noOcclusion().sound(SoundType.WOOL).lightLevel(s -> s.getValue(CloudStepBlock.FADED) ? 0 : 4)
            .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
    public static final RegistryObject<Block> WEATHER_VANE = block("weather_vane", () -> new WeatherVaneBlock(fixture(MapColor.COLOR_LIGHT_BLUE)
            .sound(SoundType.COPPER).lightLevel(s -> 5)));
    public static final RegistryObject<Block> TIDE_CURRENT = block("tide_current", () -> new CurrentBlock(fixture(MapColor.WATER)
            .noOcclusion().noCollission()));
    public static final RegistryObject<Block> BOULDER_LAUNCHER = block("boulder_launcher", () -> new BoulderLauncherBlock(fixture(MapColor.STONE)
            .sound(SoundType.STONE)));
    public static final RegistryObject<Block> ALTAR = block("summoning_altar", () -> new AltarBlock(fixture(MapColor.GOLD)
            .noOcclusion().sound(SoundType.STONE).lightLevel(s -> 10)));

    // ---- the Spirit Realm (1.5.0) ----
    public static final RegistryObject<Block> SPIRIT_PEDESTAL = block("spirit_pedestal", () -> new com.avatarawakens.korraforge.spirit.SpiritPedestalBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.0f, 1200f).noOcclusion()
                    .sound(SoundType.AMETHYST).lightLevel(s -> 6).pushReaction(PushReaction.BLOCK)));
    public static final RegistryObject<Block> SPIRIT_STONE = block("spirit_stone", () -> new Block(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).requiresCorrectToolForDrops().strength(2.0f, 6.0f).sound(SoundType.DEEPSLATE_TILES)));
    /** The rift itself: no item, can't be broken or pushed; it only exists while its ring of pedestals is complete. */
    public static final RegistryObject<Block> SPIRIT_RIFT = BLOCKS.register("spirit_rift", () -> new com.avatarawakens.korraforge.spirit.SpiritRiftBlock(
            fixture(MapColor.COLOR_PURPLE).noCollission().noOcclusion().lightLevel(s -> 15).sound(SoundType.AMETHYST)
                    .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
    public static final RegistryObject<BlockEntityType<com.avatarawakens.korraforge.spirit.SpiritPedestalBlockEntity>> SPIRIT_PEDESTAL_BE =
            BLOCK_ENTITIES.register("spirit_pedestal", () -> BlockEntityType.Builder.of(
                    com.avatarawakens.korraforge.spirit.SpiritPedestalBlockEntity::new, SPIRIT_PEDESTAL.get()).build(null));

    /** The Avatar Seal (2.4.0): in the hall of each mega dungeon; its Avatar spirit waits there, and it calls them back. */
    public static final RegistryObject<Block> AVATAR_SEAL = block("avatar_seal", () -> new com.avatarawakens.korraforge.spirit.AvatarSealBlock(
            fixture(MapColor.COLOR_PURPLE).noOcclusion().sound(SoundType.AMETHYST).lightLevel(s -> 12)));
    public static final RegistryObject<BlockEntityType<com.avatarawakens.korraforge.spirit.AvatarSealBlockEntity>> AVATAR_SEAL_BE =
            BLOCK_ENTITIES.register("avatar_seal", () -> BlockEntityType.Builder.of(
                    com.avatarawakens.korraforge.spirit.AvatarSealBlockEntity::new, AVATAR_SEAL.get()).build(null));

    public static final RegistryObject<BlockEntityType<GuardSpawnerBlockEntity>> GUARD_SPAWNER_BE = BLOCK_ENTITIES.register("guard_spawner",
            () -> BlockEntityType.Builder.of(GuardSpawnerBlockEntity::new, GUARD_SPAWNER.get()).build(null));
    public static final RegistryObject<BlockEntityType<PuzzleControllerBlockEntity>> PUZZLE_CONTROLLER_BE = BLOCK_ENTITIES.register("puzzle_controller",
            () -> BlockEntityType.Builder.of(PuzzleControllerBlockEntity::new, PUZZLE_CONTROLLER.get()).build(null));
    public static final RegistryObject<BlockEntityType<AltarBlockEntity>> ALTAR_BE = BLOCK_ENTITIES.register("summoning_altar",
            () -> BlockEntityType.Builder.of(AltarBlockEntity::new, ALTAR.get()).build(null));
    public static final RegistryObject<BlockEntityType<VentBlockEntity>> VENT_BE = BLOCK_ENTITIES.register("vent",
            () -> BlockEntityType.Builder.of(VentBlockEntity::new, UPDRAFT_VENT.get(), SKY_UPDRAFT_VENT.get(), FIRE_VENT.get(), TIDE_CURRENT.get()).build(null));

    public static final RegistryObject<BlockEntityType<BoulderLauncherBlockEntity>> BOULDER_BE = BLOCK_ENTITIES.register("boulder_launcher",
            () -> BlockEntityType.Builder.of(BoulderLauncherBlockEntity::new, BOULDER_LAUNCHER.get()).build(null));
    public static final RegistryObject<BlockEntityType<GroveEntranceBlockEntity>> GROVE_ENTRANCE_BE = BLOCK_ENTITIES.register("grove_entrance",
            () -> BlockEntityType.Builder.of(GroveEntranceBlockEntity::new, GROVE_ENTRANCE.get()).build(null));

    private DungeonBlocks() {}

    private static RegistryObject<Block> block(String id, Supplier<Block> make) {
        RegistryObject<Block> b = BLOCKS.register(id, make);
        ITEMS.add(BendingItem.ITEMS.register(id, () -> new BlockItem(b.get(), new Item.Properties())));
        return b;
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }

    /** The block items, for the creative tab. */
    public static List<Item> items() {
        List<Item> out = new ArrayList<>();
        for (RegistryObject<Item> r : ITEMS) out.add(r.get());
        return out;
    }
}
