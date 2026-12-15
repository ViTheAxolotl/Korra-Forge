package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.mob.BenderMob;
import com.avatarawakens.korraforge.mob.MobRegistry;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Draws the bending mobs with the player model (64x64 player-layout skins, outer layers included), using
 * textures/entity/<mob id>.png.
 */
public class BenderMobRenderer extends HumanoidMobRenderer<BenderMob, PlayerModel<BenderMob>> {
    public BenderMobRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
    }

    @Override
    public ResourceLocation getTextureLocation(BenderMob mob) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
        String path = id == null ? "riptide_raider" : id.getPath();
        if (mob instanceof com.avatarawakens.korraforge.spirit.MirrorBender mirror) path += mirror.skinSuffix();
        return new ResourceLocation(KorraForge.MODID, "textures/entity/" + path + ".png");
    }
}
