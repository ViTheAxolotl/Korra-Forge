package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.spirit.SpiritCompanions;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Draws a spirit companion (textures/entity/<id>.png, made with its model by mobs/gen_critters.py). */
public class CritterRenderer extends MobRenderer<SpiritCompanions.Companion, CritterModel<SpiritCompanions.Companion>> {
    private final ResourceLocation texture;
    private final float size;

    public CritterRenderer(EntityRendererProvider.Context ctx, ModelLayerLocation layer, String id, float shadow, float size) {
        super(ctx, new CritterModel<>(ctx.bakeLayer(layer)), shadow);
        this.texture = new ResourceLocation(KorraForge.MODID, "textures/entity/" + id + ".png");
        this.size = size;
    }

    @Override
    protected void scale(SpiritCompanions.Companion mob, PoseStack pose, float partialTick) {
        if (size != 1f) pose.scale(size, size, size);
    }

    @Override
    public ResourceLocation getTextureLocation(SpiritCompanions.Companion mob) {
        return texture;
    }
}
