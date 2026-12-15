package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.core.BendingItem;
import com.avatarawakens.korraforge.mob.MobRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/**
 * The Spirit Realm's spirits (2.1.0): two friendly (Lantern Wisp, Moss Elder) and two hostile (Hollow Shade, Mirror
 * Bender). Which biomes they spawn in is in the realm's biome files; the hostile ones don't need darkness (the realm
 * is always dusk), only solid ground and a difficulty above peaceful.
 */
public final class SpiritMobs {
    public static final RegistryObject<EntityType<HollowShade>> HOLLOW_SHADE = MobRegistry.ENTITIES.register("hollow_shade",
            () -> EntityType.Builder.<HollowShade>of(HollowShade::new, MobCategory.MONSTER).sized(0.6f, 1.95f)
                    .clientTrackingRange(8).build("hollow_shade"));
    public static final RegistryObject<EntityType<MirrorBender>> MIRROR_BENDER = MobRegistry.ENTITIES.register("mirror_bender",
            () -> EntityType.Builder.<MirrorBender>of(MirrorBender::new, MobCategory.MONSTER).sized(0.6f, 1.95f)
                    .clientTrackingRange(8).build("mirror_bender"));
    public static final RegistryObject<EntityType<LanternWisp>> LANTERN_WISP = MobRegistry.ENTITIES.register("lantern_wisp",
            () -> EntityType.Builder.<LanternWisp>of(LanternWisp::new, MobCategory.CREATURE).sized(0.45f, 0.45f)
                    .clientTrackingRange(8).build("lantern_wisp"));
    public static final RegistryObject<EntityType<MossElder>> MOSS_ELDER = MobRegistry.ENTITIES.register("moss_elder",
            () -> EntityType.Builder.<MossElder>of(MossElder::new, MobCategory.CREATURE).sized(0.6f, 1.95f)
                    .clientTrackingRange(10).build("moss_elder"));

    public static final RegistryObject<Item> HOLLOW_SHADE_EGG = BendingItem.ITEMS.register("hollow_shade_spawn_egg",
            () -> new ForgeSpawnEggItem(HOLLOW_SHADE, 0x1A1430, 0xB48CFF, new Item.Properties()));
    public static final RegistryObject<Item> MIRROR_BENDER_EGG = BendingItem.ITEMS.register("mirror_bender_spawn_egg",
            () -> new ForgeSpawnEggItem(MIRROR_BENDER, 0xC8D0E0, 0x6A56A8, new Item.Properties()));
    public static final RegistryObject<Item> LANTERN_WISP_EGG = BendingItem.ITEMS.register("lantern_wisp_spawn_egg",
            () -> new ForgeSpawnEggItem(LANTERN_WISP, 0xFFF2B0, 0x6AD0FF, new Item.Properties()));
    public static final RegistryObject<Item> MOSS_ELDER_EGG = BendingItem.ITEMS.register("moss_elder_spawn_egg",
            () -> new ForgeSpawnEggItem(MOSS_ELDER, 0x4F7D2A, 0x8A6A42, new Item.Properties()));


    // ---- the fighting spirits (2.6.0): see SpiritFighters ----
    public static final RegistryObject<EntityType<SpiritFighters.CinderWraith>> CINDER_WRAITH = MobRegistry.ENTITIES.register("cinder_wraith",
            () -> EntityType.Builder.<SpiritFighters.CinderWraith>of(SpiritFighters.CinderWraith::new, MobCategory.MONSTER).sized(0.6f, 1.95f).fireImmune()
                    .clientTrackingRange(8).build("cinder_wraith"));
    public static final RegistryObject<Item> CINDER_WRAITH_EGG = BendingItem.ITEMS.register("cinder_wraith_spawn_egg",
            () -> new ForgeSpawnEggItem(CINDER_WRAITH, 0x2A1208, 0xFF8A2A, new Item.Properties()));
    public static final RegistryObject<EntityType<SpiritFighters.MagmaBrute>> MAGMA_BRUTE = MobRegistry.ENTITIES.register("magma_brute",
            () -> EntityType.Builder.<SpiritFighters.MagmaBrute>of(SpiritFighters.MagmaBrute::new, MobCategory.MONSTER).sized(0.6f, 1.95f).fireImmune()
                    .clientTrackingRange(8).build("magma_brute"));
    public static final RegistryObject<Item> MAGMA_BRUTE_EGG = BendingItem.ITEMS.register("magma_brute_spawn_egg",
            () -> new ForgeSpawnEggItem(MAGMA_BRUTE, 0x3A1A10, 0xFF5A1A, new Item.Properties()));
    public static final RegistryObject<EntityType<SpiritFighters.BrinePhantom>> BRINE_PHANTOM = MobRegistry.ENTITIES.register("brine_phantom",
            () -> EntityType.Builder.<SpiritFighters.BrinePhantom>of(SpiritFighters.BrinePhantom::new, MobCategory.MONSTER).sized(0.6f, 1.95f)
                    .clientTrackingRange(8).build("brine_phantom"));
    public static final RegistryObject<Item> BRINE_PHANTOM_EGG = BendingItem.ITEMS.register("brine_phantom_spawn_egg",
            () -> new ForgeSpawnEggItem(BRINE_PHANTOM, 0x0E2A44, 0x6AC8FF, new Item.Properties()));
    public static final RegistryObject<EntityType<SpiritFighters.RimeSentinel>> RIME_SENTINEL = MobRegistry.ENTITIES.register("rime_sentinel",
            () -> EntityType.Builder.<SpiritFighters.RimeSentinel>of(SpiritFighters.RimeSentinel::new, MobCategory.MONSTER).sized(0.6f, 1.95f)
                    .clientTrackingRange(8).build("rime_sentinel"));
    public static final RegistryObject<Item> RIME_SENTINEL_EGG = BendingItem.ITEMS.register("rime_sentinel_spawn_egg",
            () -> new ForgeSpawnEggItem(RIME_SENTINEL, 0x9AC8E8, 0xE8F6FF, new Item.Properties()));
    public static final RegistryObject<EntityType<SpiritFighters.RubbleGolem>> RUBBLE_GOLEM = MobRegistry.ENTITIES.register("rubble_golem",
            () -> EntityType.Builder.<SpiritFighters.RubbleGolem>of(SpiritFighters.RubbleGolem::new, MobCategory.MONSTER).sized(0.6f, 1.95f)
                    .clientTrackingRange(8).build("rubble_golem"));
    public static final RegistryObject<Item> RUBBLE_GOLEM_EGG = BendingItem.ITEMS.register("rubble_golem_spawn_egg",
            () -> new ForgeSpawnEggItem(RUBBLE_GOLEM, 0x5A5A52, 0x8AA860, new Item.Properties()));
    public static final RegistryObject<EntityType<SpiritFighters.RootStalker>> ROOT_STALKER = MobRegistry.ENTITIES.register("root_stalker",
            () -> EntityType.Builder.<SpiritFighters.RootStalker>of(SpiritFighters.RootStalker::new, MobCategory.MONSTER).sized(0.6f, 1.95f)
                    .clientTrackingRange(8).build("root_stalker"));
    public static final RegistryObject<Item> ROOT_STALKER_EGG = BendingItem.ITEMS.register("root_stalker_spawn_egg",
            () -> new ForgeSpawnEggItem(ROOT_STALKER, 0x2E4A22, 0xC8E070, new Item.Properties()));
    public static final RegistryObject<EntityType<SpiritFighters.GaleBanshee>> GALE_BANSHEE = MobRegistry.ENTITIES.register("gale_banshee",
            () -> EntityType.Builder.<SpiritFighters.GaleBanshee>of(SpiritFighters.GaleBanshee::new, MobCategory.MONSTER).sized(0.6f, 1.95f)
                    .clientTrackingRange(8).build("gale_banshee"));
    public static final RegistryObject<Item> GALE_BANSHEE_EGG = BendingItem.ITEMS.register("gale_banshee_spawn_egg",
            () -> new ForgeSpawnEggItem(GALE_BANSHEE, 0xDCE8F0, 0xA0B8FF, new Item.Properties()));
    public static final RegistryObject<EntityType<SpiritFighters.ZephyrDuelist>> ZEPHYR_DUELIST = MobRegistry.ENTITIES.register("zephyr_duelist",
            () -> EntityType.Builder.<SpiritFighters.ZephyrDuelist>of(SpiritFighters.ZephyrDuelist::new, MobCategory.MONSTER).sized(0.6f, 1.95f)
                    .clientTrackingRange(8).build("zephyr_duelist"));
    public static final RegistryObject<Item> ZEPHYR_DUELIST_EGG = BendingItem.ITEMS.register("zephyr_duelist_spawn_egg",
            () -> new ForgeSpawnEggItem(ZEPHYR_DUELIST, 0xC8D8E0, 0x6A88C8, new Item.Properties()));


    // ---- the spirit companions (2.7.0): see SpiritCompanions ----
    public static final RegistryObject<EntityType<SpiritCompanions.CinderFox>> CINDER_FOX = MobRegistry.ENTITIES.register("cinder_fox",
            () -> EntityType.Builder.<SpiritCompanions.CinderFox>of(SpiritCompanions.CinderFox::new, MobCategory.CREATURE).sized(0.6f, 0.7f).fireImmune()
                    .clientTrackingRange(8).build("cinder_fox"));
    public static final RegistryObject<Item> CINDER_FOX_EGG = BendingItem.ITEMS.register("cinder_fox_spawn_egg",
            () -> new ForgeSpawnEggItem(CINDER_FOX, 0x3C2E2A, 0xEE7C2C, new Item.Properties()));
    public static final RegistryObject<EntityType<SpiritCompanions.MistOtter>> MIST_OTTER = MobRegistry.ENTITIES.register("mist_otter",
            () -> EntityType.Builder.<SpiritCompanions.MistOtter>of(SpiritCompanions.MistOtter::new, MobCategory.CREATURE).sized(0.6f, 0.6f)
                    .clientTrackingRange(8).build("mist_otter"));
    public static final RegistryObject<Item> MIST_OTTER_EGG = BendingItem.ITEMS.register("mist_otter_spawn_egg",
            () -> new ForgeSpawnEggItem(MIST_OTTER, 0x54969A, 0xE2F2F8, new Item.Properties()));
    public static final RegistryObject<EntityType<SpiritCompanions.MossBadger>> MOSS_BADGER = MobRegistry.ENTITIES.register("moss_badger",
            () -> EntityType.Builder.<SpiritCompanions.MossBadger>of(SpiritCompanions.MossBadger::new, MobCategory.CREATURE).sized(0.7f, 0.7f)
                    .clientTrackingRange(8).build("moss_badger"));
    public static final RegistryObject<Item> MOSS_BADGER_EGG = BendingItem.ITEMS.register("moss_badger_spawn_egg",
            () -> new ForgeSpawnEggItem(MOSS_BADGER, 0x56524A, 0x689A42, new Item.Properties()));
    public static final RegistryObject<EntityType<SpiritCompanions.GaleHare>> GALE_HARE = MobRegistry.ENTITIES.register("gale_hare",
            () -> EntityType.Builder.<SpiritCompanions.GaleHare>of(SpiritCompanions.GaleHare::new, MobCategory.CREATURE).sized(0.5f, 0.55f)
                    .clientTrackingRange(8).build("gale_hare"));
    public static final RegistryObject<Item> GALE_HARE_EGG = BendingItem.ITEMS.register("gale_hare_spawn_egg",
            () -> new ForgeSpawnEggItem(GALE_HARE, 0xE2E8F2, 0x96C8FF, new Item.Properties()));

    private SpiritMobs() {}

    /** Called from the mod constructor (loads this class so the spirits register, and listens for the events below). */
    public static void init(IEventBus modBus) {
        modBus.register(SpiritMobs.class);
    }

    public static List<Item> eggs() {
        return List.of(LANTERN_WISP_EGG.get(), MOSS_ELDER_EGG.get(), HOLLOW_SHADE_EGG.get(), MIRROR_BENDER_EGG.get(),
                CINDER_WRAITH_EGG.get(), MAGMA_BRUTE_EGG.get(), BRINE_PHANTOM_EGG.get(), RIME_SENTINEL_EGG.get(), RUBBLE_GOLEM_EGG.get(), ROOT_STALKER_EGG.get(), GALE_BANSHEE_EGG.get(), ZEPHYR_DUELIST_EGG.get(),
                CINDER_FOX_EGG.get(), MIST_OTTER_EGG.get(), MOSS_BADGER_EGG.get(), GALE_HARE_EGG.get());
    }

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(HOLLOW_SHADE.get(), HollowShade.attributes().build());
        event.put(MIRROR_BENDER.get(), MirrorBender.attributes().build());
        event.put(LANTERN_WISP.get(), LanternWisp.attributes().build());
        event.put(MOSS_ELDER.get(), MossElder.attributes().build());
        event.put(CINDER_FOX.get(), SpiritCompanions.CinderFox.attributes().build());
        event.put(MIST_OTTER.get(), SpiritCompanions.MistOtter.attributes().build());
        event.put(MOSS_BADGER.get(), SpiritCompanions.MossBadger.attributes().build());
        event.put(GALE_HARE.get(), SpiritCompanions.GaleHare.attributes().build());
        event.put(CINDER_WRAITH.get(), SpiritFighters.CinderWraith.attributes().build());
        event.put(MAGMA_BRUTE.get(), SpiritFighters.MagmaBrute.attributes().build());
        event.put(BRINE_PHANTOM.get(), SpiritFighters.BrinePhantom.attributes().build());
        event.put(RIME_SENTINEL.get(), SpiritFighters.RimeSentinel.attributes().build());
        event.put(RUBBLE_GOLEM.get(), SpiritFighters.RubbleGolem.attributes().build());
        event.put(ROOT_STALKER.get(), SpiritFighters.RootStalker.attributes().build());
        event.put(GALE_BANSHEE.get(), SpiritFighters.GaleBanshee.attributes().build());
        event.put(ZEPHYR_DUELIST.get(), SpiritFighters.ZephyrDuelist.attributes().build());
    }

    @SubscribeEvent
    public static void spawnRules(SpawnPlacementRegisterEvent event) {
        event.register(HOLLOW_SHADE.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::hostile, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(MIRROR_BENDER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::hostile, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(CINDER_WRAITH.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::hostile, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(MAGMA_BRUTE.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::hostile, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(BRINE_PHANTOM.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::hostile, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(RIME_SENTINEL.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::hostile, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(RUBBLE_GOLEM.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::hostile, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(ROOT_STALKER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::hostile, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GALE_BANSHEE.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::hostile, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(ZEPHYR_DUELIST.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::hostile, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(CINDER_FOX.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::friendly, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(MIST_OTTER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::friendly, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(MOSS_BADGER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::friendly, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GALE_HARE.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::friendly, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(LANTERN_WISP.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::friendly, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(MOSS_ELDER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritMobs::friendly, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private static boolean natural(MobSpawnType reason) {
        return reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION;
    }


    /**
     * The guards of one of the Spirit Realm's dungeon rooms: a couple of the element's own spirits, a Hollow Shade and,
     * now and then, a Mirror Bender. {@code wave} is 0 for the first wave.
     */
    public static java.util.List<EntityType<? extends Mob>> guardTypes(com.avatarawakens.korraforge.dungeon.Theme theme, int wave, boolean hard, RandomSource random) {
        EntityType<? extends Mob> a, b;
        switch (theme) {
            case FIRE -> { a = CINDER_WRAITH.get(); b = MAGMA_BRUTE.get(); }
            case WATER -> { a = BRINE_PHANTOM.get(); b = RIME_SENTINEL.get(); }
            case EARTH -> { a = RUBBLE_GOLEM.get(); b = ROOT_STALKER.get(); }
            default -> { a = GALE_BANSHEE.get(); b = ZEPHYR_DUELIST.get(); }
        }
        java.util.List<EntityType<? extends Mob>> out = new java.util.ArrayList<>();
        int count = 3 + Math.min(wave, 2) + (hard ? 1 : 0);
        if (wave >= 1) out.add(MIRROR_BENDER.get());
        while (out.size() < count) {
            int roll = random.nextInt(5);
            out.add(roll < 2 ? a : roll < 4 ? b : HOLLOW_SHADE.get());
        }
        return out;
    }

    /** Solid ground and room, any light, not on peaceful; natural spawns only on the surface (not in caves). */
    private static <T extends Mob> boolean hostile(EntityType<T> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !Mob.checkMobSpawnRules(type, level, reason, pos, random)) return false;
        if (!natural(reason)) return true;
        // wild spirits are rare (one try in four counts), and never in or around the mega dungeons
        return level.canSeeSky(pos) && random.nextInt(4) == 0 && !MegaDungeons.inside(level.getLevel(), pos);
    }

    private static <T extends Mob> boolean friendly(EntityType<T> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Mob.checkMobSpawnRules(type, level, reason, pos, random)) return false;
        if (!natural(reason)) return true;
        return level.canSeeSky(pos) && !MegaDungeons.inside(level.getLevel(), pos);
    }
}
