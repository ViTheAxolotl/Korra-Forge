package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.mount.BendingMount;
import com.avatarawakens.korraforge.mount.CloudBison;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * A mount's model (built in MountLayers): body (with its chest packs), head, four legs. Legs swing as it walks, the
 * head follows where it looks, it lies down when told to sit, and the Cloud Bison tucks its legs in when flying.
 * Babies are drawn by AgeableListModel: half-size body, three-quarter-size head.
 */
public class MountModel extends AgeableListModel<BendingMount> {
    private final ModelPart body, head, chests, tail;
    private final ModelPart[] legs = new ModelPart[4];

    public MountModel(ModelPart root, float[] baby) {
        super(true, baby[0], baby[1]);
        body = root.getChild("body");
        chests = body.getChild("chests");
        head = root.getChild("head");
        tail = root.getChild("tail");
        for (int i = 0; i < 4; i++) legs[i] = root.getChild("leg" + i);
    }

    @Override
    protected Iterable<ModelPart> headParts() {
        return ImmutableList.of(head);
    }

    @Override
    protected Iterable<ModelPart> bodyParts() {
        return ImmutableList.of(body, tail, legs[0], legs[1], legs[2], legs[3]);
    }

    @Override
    public void setupAnim(BendingMount mount, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        body.resetPose();
        head.resetPose();
        tail.resetPose();
        for (ModelPart leg : legs) leg.resetPose();
        // The tail swings side to side as it walks (the Tundra Hound's wags, even standing still).
        boolean hound = mount instanceof com.avatarawakens.korraforge.mount.TundraHound;
        float sway = Mth.cos(limbSwing * 0.6662f) * (hound ? 0.7f : 0.3f) * limbSwingAmount;
        float wag = hound ? Mth.sin(ageInTicks * 0.35f) * 0.25f * (1 - Math.min(1, limbSwingAmount)) : 0;
        tail.yRot = sway + wag;
        if (hound) tail.xRot = -0.35f + Mth.cos(limbSwing * 0.6662f * 2) * 0.15f * limbSwingAmount;
        chests.visible = mount.hasChest();
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        if (mount.isOrderedToSit() && !mount.isVehicle()) {
            // Lying down: everything drops, legs fold forward and back.
            float drop = (24 - legs[0].y) * 0.6f;   // most of the leg length
            body.y += drop;
            head.y += drop;
            tail.y += drop;
            for (int i = 0; i < 4; i++) {
                legs[i].y += drop;
                legs[i].xRot = i < 2 ? Mth.HALF_PI * 0.9f : -Mth.HALF_PI * 0.9f;
            }
            return;
        }
        if (mount instanceof CloudBison && !mount.onGround() && mount.isVehicle()) {
            // Flying: legs tucked under, and the long tail beats up and down - it's what keeps the bison aloft.
            for (int i = 0; i < 4; i++) legs[i].xRot = i < 2 ? 0.6f : -0.6f;
            tail.xRot = Mth.sin(ageInTicks * 0.3f) * 0.45f;
            tail.yRot = 0;
            return;
        }
        float swing = Mth.cos(limbSwing * 0.6662f) * 1.2f * limbSwingAmount;
        legs[0].xRot = swing;
        legs[1].xRot = -swing;
        legs[2].xRot = -swing;
        legs[3].xRot = swing;
    }
}
