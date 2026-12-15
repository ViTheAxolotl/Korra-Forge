package com.avatarawakens.korraforge.mount;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.BendingItem;
import com.avatarawakens.korraforge.mob.MobRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
 * The bending mounts (1.2.0): entity types, their armor and spawn eggs, where wild herds spawn, and the Korra Forge
 * creative tab (every Korra Forge item in one place).
 */
public final class MountRegistry {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, KorraForge.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, KorraForge.MODID);

    public static final RegistryObject<EntityType<CloudBison>> CLOUD_BISON = ENTITIES.register("cloud_bison",
            () -> EntityType.Builder.<CloudBison>of(CloudBison::new, MobCategory.CREATURE).sized(1.8f * 3, 2.2f * 3)   // 1.4.19: three times the old size
                    .clientTrackingRange(10).build("cloud_bison"));
    public static final RegistryObject<EntityType<TundraHound>> TUNDRA_HOUND = ENTITIES.register("tundra_hound",
            () -> EntityType.Builder.<TundraHound>of(TundraHound::new, MobCategory.CREATURE).sized(1.0f, 1.6f)
                    .clientTrackingRange(10).build("tundra_hound"));
    public static final RegistryObject<EntityType<BurrowBadger>> BURROW_BADGER = ENTITIES.register("burrow_badger",
            () -> EntityType.Builder.<BurrowBadger>of(BurrowBadger::new, MobCategory.CREATURE).sized(1.3f * 2, 1.0f * 2)   // 1.4.19: twice the old size
                    .clientTrackingRange(10).build("burrow_badger"));
    public static final RegistryObject<EntityType<CinderRhino>> CINDER_RHINO = ENTITIES.register("cinder_rhino",
            () -> EntityType.Builder.<CinderRhino>of(CinderRhino::new, MobCategory.CREATURE).sized(1.3f, 1.7f).fireImmune()
                    .clientTrackingRange(10).build("cinder_rhino"));
    /** The Spirit Realm's mount (2.7.0). */
    public static final RegistryObject<EntityType<LanternStag>> LANTERN_STAG = ENTITIES.register("lantern_stag",
            () -> EntityType.Builder.<LanternStag>of(LanternStag::new, MobCategory.CREATURE).sized(1.1f, 2.1f)
                    .clientTrackingRange(10).build("lantern_stag"));

    public static final RegistryObject<Item> CLOUD_BISON_ARMOR = BendingItem.ITEMS.register("cloud_bison_armor",
            () -> new MountArmorItem("Cloud Bison", "Tailwind: flies 25% faster; riders take no fall damage"));
    public static final RegistryObject<Item> TUNDRA_HOUND_ARMOR = BendingItem.ITEMS.register("tundra_hound_armor",
            () -> new MountArmorItem("Tundra Hound", "Riptide: swims 25% faster; heals in water"));
    public static final RegistryObject<Item> BURROW_BADGER_ARMOR = BendingItem.ITEMS.register("burrow_badger_armor",
            () -> new MountArmorItem("Burrow Badger", "Bedrock Hide: immune to knockback; digs 30% faster"));
    public static final RegistryObject<Item> LANTERN_STAG_ARMOR = BendingItem.ITEMS.register("lantern_stag_armor",
            () -> new MountArmorItem("Lantern Stag", "Moonlight Hide: lights up attackers; Lantern Flash recharges 30% faster"));
    public static final RegistryObject<Item> LANTERN_STAG_EGG = BendingItem.ITEMS.register("lantern_stag_spawn_egg",
            () -> new ForgeSpawnEggItem(LANTERN_STAG, 0x1E4A5A, 0xF2D27A, new Item.Properties()));
    public static final RegistryObject<Item> CINDER_RHINO_ARMOR = BendingItem.ITEMS.register("cinder_rhino_armor",
            () -> new MountArmorItem("Cinder Rhino", "Ember Hide: burns attackers; Fire Snort recharges 30% faster"));

    public static final RegistryObject<Item> CLOUD_BISON_EGG = BendingItem.ITEMS.register("cloud_bison_spawn_egg",
            () -> new ForgeSpawnEggItem(CLOUD_BISON, 0x98A4B8, 0xECF2FA, new Item.Properties()));
    public static final RegistryObject<Item> TUNDRA_HOUND_EGG = BendingItem.ITEMS.register("tundra_hound_spawn_egg",
            () -> new ForgeSpawnEggItem(TUNDRA_HOUND, 0xECF0F4, 0x8CA8C4, new Item.Properties()));
    public static final RegistryObject<Item> BURROW_BADGER_EGG = BendingItem.ITEMS.register("burrow_badger_spawn_egg",
            () -> new ForgeSpawnEggItem(BURROW_BADGER, 0x543E2E, 0xE8DEC0, new Item.Properties()));
    public static final RegistryObject<Item> CINDER_RHINO_EGG = BendingItem.ITEMS.register("cinder_rhino_spawn_egg",
            () -> new ForgeSpawnEggItem(CINDER_RHINO, 0x702C22, 0xEC802C, new Item.Properties()));

    /** The Mount Whistle: calls your closest tamed mount to you from anywhere. */
    public static final RegistryObject<Item> WHISTLE = BendingItem.ITEMS.register("mount_whistle",
            () -> new MountWhistle(new Item.Properties().stacksTo(1)));

    /** The Mount Satchel: carries one of your tamed mounts in your inventory. */
    public static final RegistryObject<Item> SATCHEL = BendingItem.ITEMS.register("mount_satchel",
            () -> new MountSatchel(new Item.Properties().stacksTo(1)));   // unstackable: fits in a Tool Belt

    /** The Korra Forge creative tab: spawn eggs, Bending Essences and mount armor. */
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("korraforge", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.korraforge"))
            .icon(() -> new ItemStack(MobRegistry.FIRE_ESSENCE.get()))
            .displayItems((params, out) -> {
                out.accept(com.avatarawakens.korraforge.core.GuideBookItem.GUIDE.get());
                out.accept(MobRegistry.WATER_ESSENCE.get());
                out.accept(MobRegistry.FIRE_ESSENCE.get());
                out.accept(MobRegistry.EARTH_ESSENCE.get());
                out.accept(MobRegistry.AIR_ESSENCE.get());
                for (var egg : com.avatarawakens.korraforge.spirit.SpiritMobs.eggs()) out.accept(egg);
                out.accept(WHISTLE.get());
                out.accept(SATCHEL.get());
                out.accept(com.avatarawakens.korraforge.artifact.ArtifactItems.SOUL_THREAD.get());
                out.accept(TUNDRA_HOUND_ARMOR.get());
                out.accept(CINDER_RHINO_ARMOR.get());
                out.accept(LANTERN_STAG_ARMOR.get());
                out.accept(BURROW_BADGER_ARMOR.get());
                out.accept(CLOUD_BISON_ARMOR.get());
                out.accept(MobRegistry.RIPTIDE_RAIDER_EGG.get());
                out.accept(MobRegistry.EMBER_ZEALOT_EGG.get());
                out.accept(MobRegistry.QUARRY_BRUTE_EGG.get());
                out.accept(MobRegistry.GALE_DRIFTER_EGG.get());
                out.accept(MobRegistry.STORM_WARDEN_EGG.get());
                out.accept(MobRegistry.FROST_MATRON_EGG.get());
                out.accept(MobRegistry.ROOT_ELDER_EGG.get());
                out.accept(MobRegistry.SLAG_MARSHAL_EGG.get());
                out.accept(TUNDRA_HOUND_EGG.get());
                out.accept(CINDER_RHINO_EGG.get());
                out.accept(LANTERN_STAG_EGG.get());
                out.accept(BURROW_BADGER_EGG.get());
                out.accept(CLOUD_BISON_EGG.get());
                for (var item : com.avatarawakens.korraforge.relic.RelicItems.all()) out.accept(item);
                for (var item : com.avatarawakens.korraforge.artifact.ArtifactItems.all()) out.accept(item);
                for (var item : com.avatarawakens.korraforge.boss.BossRegistry.eggs()) out.accept(item);
                for (var item : com.avatarawakens.korraforge.dungeon.DungeonBlocks.items()) out.accept(item);
            }).build());

    static final TagKey<Biome> BADGER_CAVES = TagKey.create(Registries.BIOME, new ResourceLocation(KorraForge.MODID, "spawns/burrow_badger_caves"));

    private MountRegistry() {}

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.register(MountRegistry.class);
    }

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(CLOUD_BISON.get(), CloudBison.attributes().build());
        event.put(TUNDRA_HOUND.get(), TundraHound.attributes().build());
        event.put(BURROW_BADGER.get(), BurrowBadger.attributes().build());
        event.put(CINDER_RHINO.get(), CinderRhino.attributes().build());
        event.put(LANTERN_STAG.get(), LanternStag.attributes().build());
    }

    @SubscribeEvent
    public static void spawnRules(SpawnPlacementRegisterEvent event) {
        event.register(CLOUD_BISON.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MountRegistry::surface, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(TUNDRA_HOUND.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MountRegistry::surface, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(BURROW_BADGER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MountRegistry::canBadgerSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(CINDER_RHINO.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MountRegistry::canRhinoSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(LANTERN_STAG.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MountRegistry::surface, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private static boolean natural(MobSpawnType reason) {
        return reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION;
    }

    /** Herds on open ground under the sky (the biome lists are in the biome modifiers). */
    static <T extends Mob> boolean surface(EntityType<T> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Mob.checkMobSpawnRules(type, level, reason, pos, random)) return false;
        return !natural(reason) || level.canSeeSky(pos);
    }

    /** Underground in Lush and Dripstone Caves; on the surface elsewhere (Savanna, Badlands). */
    static boolean canBadgerSpawn(EntityType<BurrowBadger> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Mob.checkMobSpawnRules(type, level, reason, pos, random)) return false;
        if (!natural(reason)) return true;
        return level.getBiome(pos).is(BADGER_CAVES) || level.canSeeSky(pos);
    }

    /** Anywhere in its Nether biomes; on the surface in the Badlands. */
    static boolean canRhinoSpawn(EntityType<CinderRhino> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Mob.checkMobSpawnRules(type, level, reason, pos, random)) return false;
        if (!natural(reason)) return true;
        return level.getBiome(pos).is(BiomeTags.IS_NETHER) || level.canSeeSky(pos);
    }
}
