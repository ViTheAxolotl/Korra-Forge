package com.avatarawakens.korraforge.mob;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.BendingItem;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * The bending mobs (1.1.0): their entity types, Bending Essence drops, spawn eggs, and where they spawn.
 * Which biomes they spawn in is in data/korraforge/forge/biome_modifier (with biome tags under tags/worldgen/biome);
 * the extra rules (near water, near lava, high up...) are the spawn checks below.
 */
public final class MobRegistry {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, KorraForge.MODID);

    public static final RegistryObject<EntityType<RiptideRaider>> RIPTIDE_RAIDER = ENTITIES.register("riptide_raider",
            () -> EntityType.Builder.<RiptideRaider>of(RiptideRaider::new, MobCategory.MONSTER).sized(0.6f, 1.95f)
                    .clientTrackingRange(8).build("riptide_raider"));
    public static final RegistryObject<EntityType<EmberZealot>> EMBER_ZEALOT = ENTITIES.register("ember_zealot",
            () -> EntityType.Builder.<EmberZealot>of(EmberZealot::new, MobCategory.MONSTER).sized(0.6f, 1.95f).fireImmune()
                    .clientTrackingRange(8).build("ember_zealot"));
    public static final RegistryObject<EntityType<QuarryBrute>> QUARRY_BRUTE = ENTITIES.register("quarry_brute",
            () -> EntityType.Builder.<QuarryBrute>of(QuarryBrute::new, MobCategory.MONSTER).sized(0.6f, 1.95f)
                    .clientTrackingRange(8).build("quarry_brute"));
    /** The Floating Air Temple's mini boss (2.8.0). */
    public static final RegistryObject<EntityType<StormWarden>> STORM_WARDEN = ENTITIES.register("storm_warden",
            () -> EntityType.Builder.<StormWarden>of(StormWarden::new, MobCategory.MONSTER).sized(0.7f, 2.1f)
                    .clientTrackingRange(10).build("storm_warden"));
    /** The Icy Ruins' mini boss (2.9.0). */
    public static final RegistryObject<EntityType<FrostMatron>> FROST_MATRON = ENTITIES.register("frost_matron",
            () -> EntityType.Builder.<FrostMatron>of(FrostMatron::new, MobCategory.MONSTER).sized(0.7f, 2.0f)
                    .clientTrackingRange(10).build("frost_matron"));
    /** The Underground Grove's mini boss (2.10.0). */
    public static final RegistryObject<EntityType<RootElder>> ROOT_ELDER = ENTITIES.register("root_elder",
            () -> EntityType.Builder.<RootElder>of(RootElder::new, MobCategory.MONSTER).sized(0.8f, 2.2f)
                    .clientTrackingRange(10).build("root_elder"));
    /** The Nether Magma Dungeon's mini boss (2.11.0). */
    public static final RegistryObject<EntityType<SlagMarshal>> SLAG_MARSHAL = ENTITIES.register("slag_marshal",
            () -> EntityType.Builder.<SlagMarshal>of(SlagMarshal::new, MobCategory.MONSTER).sized(0.8f, 2.1f).fireImmune()
                    .clientTrackingRange(10).build("slag_marshal"));
    public static final RegistryObject<EntityType<GaleDrifter>> GALE_DRIFTER = ENTITIES.register("gale_drifter",
            () -> EntityType.Builder.<GaleDrifter>of(GaleDrifter::new, MobCategory.MONSTER).sized(0.6f, 1.95f)
                    .clientTrackingRange(8).build("gale_drifter"));

    // Bending Essence: dropped by the mobs (1-2 / 2-3 / 4-5 by rank). Its use comes later.
    public static final RegistryObject<Item> WATER_ESSENCE = essence("water_bending_essence");
    public static final RegistryObject<Item> FIRE_ESSENCE = essence("fire_bending_essence");
    public static final RegistryObject<Item> EARTH_ESSENCE = essence("earth_bending_essence");
    public static final RegistryObject<Item> AIR_ESSENCE = essence("air_bending_essence");

    public static final RegistryObject<Item> RIPTIDE_RAIDER_EGG = BendingItem.ITEMS.register("riptide_raider_spawn_egg",
            () -> new ForgeSpawnEggItem(RIPTIDE_RAIDER, 0x24518F, 0x5FD0C8, new Item.Properties()));
    public static final RegistryObject<Item> EMBER_ZEALOT_EGG = BendingItem.ITEMS.register("ember_zealot_spawn_egg",
            () -> new ForgeSpawnEggItem(EMBER_ZEALOT, 0x2A2628, 0xF07820, new Item.Properties()));
    public static final RegistryObject<Item> QUARRY_BRUTE_EGG = BendingItem.ITEMS.register("quarry_brute_spawn_egg",
            () -> new ForgeSpawnEggItem(QUARRY_BRUTE, 0x5C6E34, 0x7C7A74, new Item.Properties()));
    public static final RegistryObject<Item> FROST_MATRON_EGG = BendingItem.ITEMS.register("frost_matron_spawn_egg",
            () -> new ForgeSpawnEggItem(FROST_MATRON, 0x7FB5D8, 0xEAF6FF, new Item.Properties()));
    public static final RegistryObject<Item> ROOT_ELDER_EGG = BendingItem.ITEMS.register("root_elder_spawn_egg",
            () -> new ForgeSpawnEggItem(ROOT_ELDER, 0x4A5A2E, 0xB8D86A, new Item.Properties()));
    public static final RegistryObject<Item> SLAG_MARSHAL_EGG = BendingItem.ITEMS.register("slag_marshal_spawn_egg",
            () -> new ForgeSpawnEggItem(SLAG_MARSHAL, 0x2A2326, 0xFF8A2A, new Item.Properties()));
    public static final RegistryObject<Item> STORM_WARDEN_EGG = BendingItem.ITEMS.register("storm_warden_spawn_egg",
            () -> new ForgeSpawnEggItem(STORM_WARDEN, 0x5C6E8C, 0xF2E6A0, new Item.Properties()));
    public static final RegistryObject<Item> GALE_DRIFTER_EGG = BendingItem.ITEMS.register("gale_drifter_spawn_egg",
            () -> new ForgeSpawnEggItem(GALE_DRIFTER, 0xECEAE0, 0x70ACE0, new Item.Properties()));

    /** The Gale Drifter's home biomes (it also spawns anywhere above y 120). */
    static final TagKey<Biome> WINDY = TagKey.create(Registries.BIOME, new ResourceLocation(KorraForge.MODID, "spawns/gale_drifter"));

    private MobRegistry() {}

    private static RegistryObject<Item> essence(String id) {
        return BendingItem.ITEMS.register(id, () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    }

    /** Called from the mod constructor: registers the entity types and listens for the mod-bus events below. */
    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.register(MobRegistry.class);
    }

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(RIPTIDE_RAIDER.get(), RiptideRaider.attributes().build());
        event.put(EMBER_ZEALOT.get(), EmberZealot.attributes().build());
        event.put(QUARRY_BRUTE.get(), QuarryBrute.attributes().build());
        event.put(GALE_DRIFTER.get(), GaleDrifter.attributes().build());
        event.put(STORM_WARDEN.get(), StormWarden.attributes().build());
        event.put(FROST_MATRON.get(), FrostMatron.attributes().build());
        event.put(ROOT_ELDER.get(), RootElder.attributes().build());
        event.put(SLAG_MARSHAL.get(), SlagMarshal.attributes().build());
    }

    @SubscribeEvent
    public static void spawnRules(SpawnPlacementRegisterEvent event) {
        event.register(RIPTIDE_RAIDER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MobRegistry::canRiptideSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(EMBER_ZEALOT.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MobRegistry::canEmberSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(QUARRY_BRUTE.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MobRegistry::canBruteSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GALE_DRIFTER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MobRegistry::canGaleSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    // ---- spawn checks ----

    /** Solid ground to stand on, room to stand, and not on peaceful. */
    private static boolean ground(EntityType<? extends Mob> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && Mob.checkMobSpawnRules(type, level, reason, pos, random);
    }

    private static boolean natural(MobSpawnType reason) {
        return reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION;
    }

    /** Beaches and rivers, on the surface, with water within 4 blocks. */
    static boolean canRiptideSpawn(EntityType<RiptideRaider> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!ground(type, level, reason, pos, random)) return false;
        if (!natural(reason)) return true;
        if (!level.canSeeSky(pos)) return false;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-4, -2, -4), pos.offset(4, 1, 4))) {
            if (level.getFluidState(p).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    /** Anywhere in its Nether biomes; in the Overworld only below y 0 with lava within 6 blocks. */
    static boolean canEmberSpawn(EntityType<EmberZealot> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!ground(type, level, reason, pos, random)) return false;
        if (!natural(reason)) return true;
        if (level.getBiome(pos).is(BiomeTags.IS_NETHER)) return true;
        if (pos.getY() >= 0) return false;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-6, -3, -6), pos.offset(6, 3, 6))) {
            if (level.getFluidState(p).is(FluidTags.LAVA)) return true;
        }
        return false;
    }

    /** Open ground under the sky, standing on earth. */
    static boolean canBruteSpawn(EntityType<QuarryBrute> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!ground(type, level, reason, pos, random)) return false;
        if (!natural(reason)) return true;
        return level.canSeeSky(pos) && Util.isEarth(level.getBlockState(pos.below()));
    }

    /** Its windy home biomes, or anywhere under the sky above y 120. Peaceful mobs spawn on peaceful too. */
    static boolean canGaleSpawn(EntityType<GaleDrifter> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Mob.checkMobSpawnRules(type, level, reason, pos, random)) return false;
        if (!natural(reason)) return true;
        if (!level.canSeeSky(pos)) return false;
        return level.getBiome(pos).is(WINDY) || pos.getY() >= 120;
    }
}
