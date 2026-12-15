package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.mount.BendingMount;
import com.avatarawakens.korraforge.mount.MountRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Draws a mount, with its saddle and armor (textures/entity/mount/<id>.png, <id>_saddle.png, <id>_armor.png). */
public class MountRenderer extends MobRenderer<BendingMount, MountModel> {
    private final ResourceLocation texture, saddle, armor;
    /** How much bigger than its model this mount is drawn (its hitbox is scaled to match in MountRegistry). */
    private final float size;
    private final float[] baby;

    public MountRenderer(EntityRendererProvider.Context ctx, String id, ModelLayerLocation main, ModelLayerLocation armorLayer, ModelLayerLocation saddleLayer, float[] baby, float shadow, float size) {
        super(ctx, new MountModel(ctx.bakeLayer(main), baby), shadow * size);
        this.size = size;
        this.baby = baby;
        texture = tex(id);
        saddle = tex(id + "_saddle");
        armor = tex(id + "_armor");
        addLayer(new Overlay(this, null, saddle, 0));
        addLayer(new Overlay(this, new MountModel(ctx.bakeLayer(armorLayer), baby), armor, 1));
        // 2.14.2: with armor on, the saddle is drawn last on a slightly bigger model, so it sits above the plates
        addLayer(new Overlay(this, new MountModel(ctx.bakeLayer(saddleLayer), baby), saddle, 2));
    }

    /** 2.14.4: an extra model drawn on top: when saddled (the bison's howdah), or always (its parts decide, e.g. a chest crate). */
    public MountRenderer extra(EntityRendererProvider.Context ctx, ModelLayerLocation layer, String texName, boolean whenSaddled) {
        addLayer(new Overlay(this, new MountModel(ctx.bakeLayer(layer), baby), tex(texName), whenSaddled ? 3 : 4));
        return this;
    }

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(KorraForge.MODID, "textures/entity/mount/" + name + ".png");
    }

    @Override
    protected void scale(BendingMount mount, PoseStack pose, float partialTick) {
        if (size != 1f) pose.scale(size, size, size);
    }

    @Override
    public ResourceLocation getTextureLocation(BendingMount mount) {
        return texture;
    }

    /** The saddle (drawn on the main model) or the armor (its own, slightly bigger model). */
    static class Overlay extends RenderLayer<BendingMount, MountModel> {
        private final MountModel model;
        private final ResourceLocation tex;
        /** 0 = saddle on the plain model (no armor), 1 = armor, 2 = saddle over the armor, 3 = extra when saddled, 4 = extra always. */
        private final int kind;

        Overlay(RenderLayerParent<BendingMount, MountModel> parent, MountModel model, ResourceLocation tex, int kind) {
            super(parent);
            this.model = model;
            this.tex = tex;
            this.kind = kind;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, BendingMount mount, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (kind == 0 && (!mount.isSaddled() || mount.hasArmor())) return;
            if (kind == 1 && !mount.hasArmor()) return;
            if (kind == 2 && !(mount.isSaddled() && mount.hasArmor())) return;
            if (kind == 3 && !mount.isSaddled()) return;
            MountModel m = model != null ? model : getParentModel();
            if (model != null) {
                getParentModel().copyPropertiesTo(model);
                model.prepareMobModel(mount, limbSwing, limbSwingAmount, partialTick);
                model.setupAnim(mount, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            }
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
            m.renderToBuffer(pose, vc, light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        }
    }
}
