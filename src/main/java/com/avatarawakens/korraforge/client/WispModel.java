package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.spirit.LanternWisp;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** The Lantern Wisp: a bright little core turning inside a faint shell (32x32 texture: core at 0,0; shell at 0,8). */
public class WispModel extends EntityModel<LanternWisp> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "lantern_wisp"), "main");
    private final ModelPart core, shell;

    public WispModel(ModelPart root) {
        super(RenderType::entityTranslucent);
        core = root.getChild("core");
        shell = root.getChild("shell");
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 0).addBox(-2, -2, -2, 4, 4, 4), PartPose.offset(0, 19, 0));
        root.addOrReplaceChild("shell", CubeListBuilder.create().texOffs(0, 8).addBox(-3, -3, -3, 6, 6, 6), PartPose.offset(0, 19, 0));
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void setupAnim(LanternWisp wisp, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        core.yRot = age * 0.2f;
        core.xRot = age * 0.13f;
        shell.yRot = -age * 0.08f;
        shell.zRot = age * 0.05f;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a) {
        core.render(pose, buffer, light, overlay, r, g, b, a);
        shell.render(pose, buffer, light, overlay, r, g, b, a);
    }
}
