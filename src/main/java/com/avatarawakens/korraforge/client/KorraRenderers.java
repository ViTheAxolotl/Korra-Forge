package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.mob.MobRegistry;
import com.avatarawakens.korraforge.mount.MountRegistry;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Registers how Korra Forge's creatures are drawn: the bender mobs (player model) and the mounts (their own models,
 * saddle and armor). If a renderer ever fails to build, the error goes to the log and the creature is drawn as
 * nothing, instead of crashing the game.
 */
@Mod.EventBusSubscriber(modid = KorraForge.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class KorraRenderers {
    private KorraRenderers() {}

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(MountLayers.CLOUD_BISON, MountLayers::cloudBison);
        event.registerLayerDefinition(MountLayers.CLOUD_BISON_ARMOR, MountLayers::cloudBisonArmor);
        event.registerLayerDefinition(MountLayers.CLOUD_BISON_SADDLE, MountLayers::cloudBisonSaddle);
        event.registerLayerDefinition(MountLayers.CLOUD_BISON_HOWDAH, MountLayers::cloudBisonHowdah);
        event.registerLayerDefinition(MountLayers.CLOUD_BISON_CRATE, MountLayers::cloudBisonCrate);
        event.registerLayerDefinition(MountLayers.TUNDRA_HOUND, MountLayers::tundraHound);
        event.registerLayerDefinition(MountLayers.TUNDRA_HOUND_ARMOR, MountLayers::tundraHoundArmor);
        event.registerLayerDefinition(MountLayers.TUNDRA_HOUND_SADDLE, MountLayers::tundraHoundSaddle);
        event.registerLayerDefinition(MountLayers.BURROW_BADGER, MountLayers::burrowBadger);
        event.registerLayerDefinition(MountLayers.BURROW_BADGER_ARMOR, MountLayers::burrowBadgerArmor);
        event.registerLayerDefinition(MountLayers.BURROW_BADGER_SADDLE, MountLayers::burrowBadgerSaddle);
        event.registerLayerDefinition(MountLayers.CINDER_RHINO, MountLayers::cinderRhino);
        event.registerLayerDefinition(MountLayers.CINDER_RHINO_ARMOR, MountLayers::cinderRhinoArmor);
        event.registerLayerDefinition(MountLayers.CINDER_RHINO_SADDLE, MountLayers::cinderRhinoSaddle);
        event.registerLayerDefinition(MountLayers.LANTERN_STAG, MountLayers::lanternStag);
        event.registerLayerDefinition(MountLayers.LANTERN_STAG_ARMOR, MountLayers::lanternStagArmor);
        event.registerLayerDefinition(MountLayers.LANTERN_STAG_SADDLE, MountLayers::lanternStagSaddle);
        event.registerLayerDefinition(WispModel.LAYER, WispModel::create);
        CritterLayers.register(event);
    }

    /** The 3D artifact models shown on Spirit Pedestals aren't any item's or block's model: ask for them to be loaded. */
    @SubscribeEvent
    public static void extraModels(net.minecraftforge.client.event.ModelEvent.RegisterAdditional event) {
        for (net.minecraft.resources.ResourceLocation id : PedestalRenderer.MODELS.values()) event.register(id);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(com.avatarawakens.korraforge.boss.BossRegistry.STORM_ABBOT.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("storm_abbot", BossRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.boss.BossRegistry.TIDE_MATRON.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("tide_matron", BossRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.boss.BossRegistry.CINDER_TYRANT.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("cinder_tyrant", BossRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.boss.BossRegistry.ROOT_KING.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("root_king", BossRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.boss.BossRegistry.AVATAR_SENGE.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("avatar_senge", BossRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.boss.BossRegistry.AVATAR_NERRIK.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("avatar_nerrik", BossRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.boss.BossRegistry.AVATAR_DALU.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("avatar_dalu", BossRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.boss.BossRegistry.AVATAR_ISHARA.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("avatar_ishara", BossRenderer::new));
        event.registerEntityRenderer(MobRegistry.RIPTIDE_RAIDER.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("riptide_raider", BenderMobRenderer::new));
        event.registerEntityRenderer(MobRegistry.EMBER_ZEALOT.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("ember_zealot", BenderMobRenderer::new));
        event.registerEntityRenderer(MobRegistry.QUARRY_BRUTE.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("quarry_brute", BenderMobRenderer::new));
        event.registerEntityRenderer(MobRegistry.GALE_DRIFTER.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("gale_drifter", BenderMobRenderer::new));
        event.registerEntityRenderer(MobRegistry.STORM_WARDEN.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("storm_warden", BenderMobRenderer::new));
        event.registerEntityRenderer(MobRegistry.FROST_MATRON.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("frost_matron", BenderMobRenderer::new));
        event.registerEntityRenderer(MobRegistry.ROOT_ELDER.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("root_elder", BenderMobRenderer::new));
        event.registerEntityRenderer(MobRegistry.SLAG_MARSHAL.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("slag_marshal", BenderMobRenderer::new));
        event.registerEntityRenderer(MountRegistry.CLOUD_BISON.get(), KorraRenderers.<com.avatarawakens.korraforge.mount.BendingMount>safe("cloud_bison",
                ctx -> new MountRenderer(ctx, "cloud_bison", MountLayers.CLOUD_BISON, MountLayers.CLOUD_BISON_ARMOR, MountLayers.CLOUD_BISON_SADDLE, MountLayers.CLOUD_BISON_BABY, 1.2f, 3f)
                        .extra(ctx, MountLayers.CLOUD_BISON_HOWDAH, "cloud_bison_saddle", true)
                        .extra(ctx, MountLayers.CLOUD_BISON_CRATE, "cloud_bison_chest", false)));
        event.registerEntityRenderer(MountRegistry.TUNDRA_HOUND.get(), KorraRenderers.<com.avatarawakens.korraforge.mount.BendingMount>safe("tundra_hound",
                ctx -> new MountRenderer(ctx, "tundra_hound", MountLayers.TUNDRA_HOUND, MountLayers.TUNDRA_HOUND_ARMOR, MountLayers.TUNDRA_HOUND_SADDLE, MountLayers.TUNDRA_HOUND_BABY, 0.6f, 1f)));
        event.registerEntityRenderer(MountRegistry.BURROW_BADGER.get(), KorraRenderers.<com.avatarawakens.korraforge.mount.BendingMount>safe("burrow_badger",
                ctx -> new MountRenderer(ctx, "burrow_badger", MountLayers.BURROW_BADGER, MountLayers.BURROW_BADGER_ARMOR, MountLayers.BURROW_BADGER_SADDLE, MountLayers.BURROW_BADGER_BABY, 0.8f, 2f)));
        event.registerEntityRenderer(MountRegistry.CINDER_RHINO.get(), KorraRenderers.<com.avatarawakens.korraforge.mount.BendingMount>safe("cinder_rhino",
                ctx -> new MountRenderer(ctx, "cinder_rhino", MountLayers.CINDER_RHINO, MountLayers.CINDER_RHINO_ARMOR, MountLayers.CINDER_RHINO_SADDLE, MountLayers.CINDER_RHINO_BABY, 0.8f, 1f)));
        event.registerEntityRenderer(MountRegistry.LANTERN_STAG.get(), KorraRenderers.<com.avatarawakens.korraforge.mount.BendingMount>safe("lantern_stag",
                ctx -> new MountRenderer(ctx, "lantern_stag", MountLayers.LANTERN_STAG, MountLayers.LANTERN_STAG_ARMOR, MountLayers.LANTERN_STAG_SADDLE, MountLayers.LANTERN_STAG_BABY, 0.8f, 1f)));
        event.registerBlockEntityRenderer(com.avatarawakens.korraforge.dungeon.DungeonBlocks.SPIRIT_PEDESTAL_BE.get(), PedestalRenderer::new);
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.MIRROR_BENDER.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("mirror_bender", BenderMobRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.CINDER_WRAITH.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("cinder_wraith", BenderMobRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.MAGMA_BRUTE.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("magma_brute", BenderMobRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.BRINE_PHANTOM.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("brine_phantom", BenderMobRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.RIME_SENTINEL.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("rime_sentinel", BenderMobRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.RUBBLE_GOLEM.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("rubble_golem", BenderMobRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.ROOT_STALKER.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("root_stalker", BenderMobRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.GALE_BANSHEE.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("gale_banshee", BenderMobRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.ZEPHYR_DUELIST.get(), KorraRenderers.<com.avatarawakens.korraforge.mob.BenderMob>safe("zephyr_duelist", BenderMobRenderer::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.CINDER_FOX.get(), KorraRenderers.<com.avatarawakens.korraforge.spirit.SpiritCompanions.Companion>safe("cinder_fox",
                ctx -> new CritterRenderer(ctx, CritterLayers.CINDER_FOX, "cinder_fox", 0.35f, 1.0f)));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.MIST_OTTER.get(), KorraRenderers.<com.avatarawakens.korraforge.spirit.SpiritCompanions.Companion>safe("mist_otter",
                ctx -> new CritterRenderer(ctx, CritterLayers.MIST_OTTER, "mist_otter", 0.35f, 1.0f)));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.MOSS_BADGER.get(), KorraRenderers.<com.avatarawakens.korraforge.spirit.SpiritCompanions.Companion>safe("moss_badger",
                ctx -> new CritterRenderer(ctx, CritterLayers.MOSS_BADGER, "moss_badger", 0.4f, 1.0f)));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.GALE_HARE.get(), KorraRenderers.<com.avatarawakens.korraforge.spirit.SpiritCompanions.Companion>safe("gale_hare",
                ctx -> new CritterRenderer(ctx, CritterLayers.GALE_HARE, "gale_hare", 0.25f, 1.0f)));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.HOLLOW_SHADE.get(), KorraRenderers.<com.avatarawakens.korraforge.spirit.HollowShade>safe("hollow_shade", SpiritRenderers.Shade::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.LANTERN_WISP.get(), KorraRenderers.<com.avatarawakens.korraforge.spirit.LanternWisp>safe("lantern_wisp", SpiritRenderers.Wisp::new));
        event.registerEntityRenderer(com.avatarawakens.korraforge.spirit.SpiritMobs.MOSS_ELDER.get(), KorraRenderers.<com.avatarawakens.korraforge.spirit.MossElder>safe("moss_elder", SpiritRenderers.Elder::new));
        KorraForge.LOGGER.info("[Korra Forge] Registered renderers for 4 bender mobs, 4 bosses and 4 mounts");
    }

    /** Build the renderer; if that fails, log why and draw nothing rather than crash. */
    private static <T extends Entity> EntityRendererProvider<T> safe(String name, EntityRendererProvider<T> provider) {
        return ctx -> {
            try {
                EntityRenderer<T> r = provider.create(ctx);
                if (r != null) return r;
                KorraForge.LOGGER.error("[Korra Forge] Renderer for {} came back empty", name);
            } catch (Throwable t) {
                KorraForge.LOGGER.error("[Korra Forge] Couldn't build the renderer for {}", name, t);
            }
            return new NoopRenderer<>(ctx);
        };
    }
}
