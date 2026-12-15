package com.avatarawakens.korraforge.boss;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.BendingItem;
import com.avatarawakens.korraforge.dungeon.Theme;
import com.avatarawakens.korraforge.mob.MobRegistry;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** The temple bosses (1.4.0). They never spawn naturally: the Summoning Altar calls them. */
public final class BossRegistry {
    public static final RegistryObject<EntityType<StormAbbot>> STORM_ABBOT = MobRegistry.ENTITIES.register("storm_abbot",
            () -> EntityType.Builder.<StormAbbot>of(StormAbbot::new, MobCategory.MONSTER).sized(0.9f, 2.9f)
                    .clientTrackingRange(10).build("storm_abbot"));
    public static final RegistryObject<EntityType<TideMatron>> TIDE_MATRON = MobRegistry.ENTITIES.register("tide_matron",
            () -> EntityType.Builder.<TideMatron>of(TideMatron::new, MobCategory.MONSTER).sized(0.9f, 2.9f)
                    .clientTrackingRange(10).build("tide_matron"));
    public static final RegistryObject<EntityType<CinderTyrant>> CINDER_TYRANT = MobRegistry.ENTITIES.register("cinder_tyrant",
            () -> EntityType.Builder.<CinderTyrant>of(CinderTyrant::new, MobCategory.MONSTER).sized(0.9f, 2.9f).fireImmune()
                    .clientTrackingRange(10).build("cinder_tyrant"));
    public static final RegistryObject<EntityType<RootKing>> ROOT_KING = MobRegistry.ENTITIES.register("root_king",
            () -> EntityType.Builder.<RootKing>of(RootKing::new, MobCategory.MONSTER).sized(0.9f, 2.9f)
                    .clientTrackingRange(10).build("root_king"));

    // The Avatar spirits (2.4.0): the bosses of the Spirit Realm's four mega dungeons.
    public static final RegistryObject<EntityType<AvatarSpirit>> AVATAR_SENGE = avatar("avatar_senge");
    public static final RegistryObject<EntityType<AvatarSpirit>> AVATAR_NERRIK = avatar("avatar_nerrik");
    public static final RegistryObject<EntityType<AvatarSpirit>> AVATAR_DALU = avatar("avatar_dalu");
    public static final RegistryObject<EntityType<AvatarSpirit>> AVATAR_ISHARA = avatar("avatar_ishara");

    private static RegistryObject<EntityType<AvatarSpirit>> avatar(String id) {
        return MobRegistry.ENTITIES.register(id, () -> EntityType.Builder.<AvatarSpirit>of(AvatarSpirit::new, MobCategory.MONSTER)
                .sized(0.9f, 2.9f).fireImmune().clientTrackingRange(10).build(id));
    }

    public static final RegistryObject<Item> AVATAR_SENGE_EGG = BendingItem.ITEMS.register("avatar_senge_spawn_egg",
            () -> new ForgeSpawnEggItem(AVATAR_SENGE, 0xA89E8A, 0xF0E6C8, new Item.Properties()));
    public static final RegistryObject<Item> AVATAR_NERRIK_EGG = BendingItem.ITEMS.register("avatar_nerrik_spawn_egg",
            () -> new ForgeSpawnEggItem(AVATAR_NERRIK, 0x2C6E96, 0xF0F4F8, new Item.Properties()));
    public static final RegistryObject<Item> AVATAR_DALU_EGG = BendingItem.ITEMS.register("avatar_dalu_spawn_egg",
            () -> new ForgeSpawnEggItem(AVATAR_DALU, 0x3E7A32, 0xB08A4A, new Item.Properties()));
    public static final RegistryObject<Item> AVATAR_ISHARA_EGG = BendingItem.ITEMS.register("avatar_ishara_spawn_egg",
            () -> new ForgeSpawnEggItem(AVATAR_ISHARA, 0x2A2428, 0xF0A030, new Item.Properties()));

    /** The Avatar spirit of a mega dungeon's element. */
    public static EntityType<AvatarSpirit> avatarFor(Theme t) {
        return switch (t) {
            case AIR -> AVATAR_SENGE.get();
            case WATER -> AVATAR_NERRIK.get();
            case EARTH -> AVATAR_DALU.get();
            case FIRE -> AVATAR_ISHARA.get();
        };
    }

    public static final RegistryObject<Item> STORM_ABBOT_EGG = BendingItem.ITEMS.register("storm_abbot_spawn_egg",
            () -> new ForgeSpawnEggItem(STORM_ABBOT, 0xEEF0F4, 0x78BAEC, new Item.Properties()));
    public static final RegistryObject<Item> TIDE_MATRON_EGG = BendingItem.ITEMS.register("tide_matron_spawn_egg",
            () -> new ForgeSpawnEggItem(TIDE_MATRON, 0x162856, 0xC8ECFF, new Item.Properties()));
    public static final RegistryObject<Item> CINDER_TYRANT_EGG = BendingItem.ITEMS.register("cinder_tyrant_spawn_egg",
            () -> new ForgeSpawnEggItem(CINDER_TYRANT, 0x242024, 0xFF7814, new Item.Properties()));
    public static final RegistryObject<Item> ROOT_KING_EGG = BendingItem.ITEMS.register("root_king_spawn_egg",
            () -> new ForgeSpawnEggItem(ROOT_KING, 0x5C422C, 0x6E9A3A, new Item.Properties()));

    private BossRegistry() {}

    /** Called from the mod constructor (before MobRegistry's entities are registered to the bus). */
    public static void init(IEventBus modBus) {
        modBus.register(BossRegistry.class);
    }

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(STORM_ABBOT.get(), StormAbbot.attributes().build());
        event.put(TIDE_MATRON.get(), TideMatron.attributes().build());
        event.put(CINDER_TYRANT.get(), CinderTyrant.attributes().build());
        event.put(ROOT_KING.get(), RootKing.attributes().build());
        event.put(AVATAR_SENGE.get(), AvatarSpirit.attributes().build());
        event.put(AVATAR_NERRIK.get(), AvatarSpirit.attributes().build());
        event.put(AVATAR_DALU.get(), AvatarSpirit.attributes().build());
        event.put(AVATAR_ISHARA.get(), AvatarSpirit.attributes().build());
    }

    public static EntityType<? extends BossMob> forTheme(Theme t) {
        return switch (t) {
            case AIR -> STORM_ABBOT.get();
            case WATER -> TIDE_MATRON.get();
            case FIRE -> CINDER_TYRANT.get();
            case EARTH -> ROOT_KING.get();
        };
    }

    public static List<Item> eggs() {
        return List.of(STORM_ABBOT_EGG.get(), TIDE_MATRON_EGG.get(), CINDER_TYRANT_EGG.get(), ROOT_KING_EGG.get(),
                AVATAR_SENGE_EGG.get(), AVATAR_NERRIK_EGG.get(), AVATAR_DALU_EGG.get(), AVATAR_ISHARA_EGG.get());
    }
}
