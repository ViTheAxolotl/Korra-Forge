package com.avatarawakens.korraforge.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;

/** A small four-legged companion: body, head (with its ears and snout), tail and four legs (see CritterLayers). */
public class CritterModel<T extends Entity> extends EntityModel<T> {
    private final ModelPart root, body, head, tail, leg0, leg1, leg2, leg3;
    private final float bodyY, headY, tailY, legY;

    public CritterModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = root.getChild("head");
        tail = root.getChild("tail");
        leg0 = root.getChild("leg0");
        leg1 = root.getChild("leg1");
        leg2 = root.getChild("leg2");
        leg3 = root.getChild("leg3");
        bodyY = body.y;
        headY = head.y;
        tailY = tail.y;
        legY = leg0.y;
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        head.yRot = headYaw * ((float) Math.PI / 180f);
        head.xRot = headPitch * ((float) Math.PI / 180f);
        boolean sitting = entity instanceof TamableAnimal t && t.isInSittingPose();
        float swing = sitting ? 0 : limbSwingAmount;
        leg0.xRot = Mth.cos(limbSwing * 0.6662f) * 1.4f * swing;
        leg1.xRot = Mth.cos(limbSwing * 0.6662f + (float) Math.PI) * 1.4f * swing;
        leg2.xRot = Mth.cos(limbSwing * 0.6662f + (float) Math.PI) * 1.4f * swing;
        leg3.xRot = Mth.cos(limbSwing * 0.6662f) * 1.4f * swing;
        if (entity instanceof com.avatarawakens.korraforge.spirit.SpiritCompanions.MossBadger) {   // the beaver's paddle tail slaps up and down
            tail.xRot = Mth.cos(age * 0.15f) * 0.22f + (sitting ? 0 : Mth.cos(limbSwing * 0.6662f) * 0.4f * limbSwingAmount);
            tail.yRot = 0;
        } else {
            tail.yRot = Mth.cos(age * 0.15f) * 0.25f + (sitting ? 0 : Mth.cos(limbSwing * 0.6662f) * 0.3f * limbSwingAmount);
        }
        float drop = sitting ? 4f : 0f;               // sitting: lower the body, fold the back legs under it
        body.y = bodyY + drop;
        head.y = headY + drop;
        tail.y = tailY + drop;
        leg0.y = leg1.y = legY + drop;
        if (sitting) { leg0.xRot = leg1.xRot = -1.3f; }
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a) {
        root.render(pose, buffer, light, overlay, r, g, b, a);
    }
}
