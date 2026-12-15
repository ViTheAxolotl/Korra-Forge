package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.mob.BenderMob;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** The bosses: the bender mob look, 1.5x bigger. */
public class BossRenderer extends BenderMobRenderer {
    public BossRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.8f;
    }

    @Override
    protected void scale(BenderMob mob, PoseStack pose, float partialTick) {
        pose.scale(1.5f, 1.5f, 1.5f);
    }
}
