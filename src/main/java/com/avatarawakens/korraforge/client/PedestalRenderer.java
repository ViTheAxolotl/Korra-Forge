package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.artifact.ArtifactItem;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.spirit.SpiritPedestalBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.Map;

/**
 * Shows the artifact over a Spirit Pedestal as a solid 3D model (models/pedestal/<element>.json, made for the
 * pedestal only: the items themselves keep their flat textures), large, slowly turning and bobbing.
 */
public class PedestalRenderer implements BlockEntityRenderer<SpiritPedestalBlockEntity> {
    /** The pedestal models, registered as extra models in KorraRenderers. */
    public static final Map<Element, ResourceLocation> MODELS = new EnumMap<>(Element.class);
    static {
        for (Element e : new Element[]{Element.AIR, Element.WATER, Element.EARTH, Element.FIRE}) {
            MODELS.put(e, new ResourceLocation(KorraForge.MODID, "pedestal/" + e.name().toLowerCase(java.util.Locale.ROOT)));
        }
    }

    private final ItemRenderer items;

    public PedestalRenderer(BlockEntityRendererProvider.Context ctx) {
        items = ctx.getItemRenderer();
    }

    @Override
    public void render(SpiritPedestalBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack stack = be.artifact();
        if (stack.isEmpty() || be.getLevel() == null) return;
        float t = be.getLevel().getGameTime() + partialTick;
        ModelManager models = Minecraft.getInstance().getModelManager();
        ResourceLocation id = stack.getItem() instanceof ArtifactItem a ? MODELS.get(a.element()) : null;
        BakedModel model = id == null ? null : models.getModel(id);
        pose.pushPose();
        pose.translate(0.5, 1.75 + Math.sin(t * 0.08) * 0.06, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(t * 2 % 360));
        if (model != null && model != models.getMissingModel()) {
            pose.scale(1.2f, 1.2f, 1.2f);
            items.render(stack, ItemDisplayContext.FIXED, false, pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, model);
        } else {
            // No model for it: the item itself, as it looks in the hand.
            pose.scale(1.1f, 1.1f, 1.1f);
            items.renderStatic(stack, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, be.getLevel(), 0);
        }
        pose.popPose();
    }
}
