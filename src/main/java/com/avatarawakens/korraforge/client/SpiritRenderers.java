package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.spirit.HollowShade;
import com.avatarawakens.korraforge.spirit.LanternWisp;
import com.avatarawakens.korraforge.spirit.MossElder;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** How the Spirit Realm's own spirits are drawn (the Mirror Bender uses the bender mobs' renderer). */
public final class SpiritRenderers {
    private SpiritRenderers() {}

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(KorraForge.MODID, "textures/entity/" + name + ".png");
    }

    /** Hollow Shade: the player model, see-through, with its own look once it's been soothed. */
    public static class Shade extends HumanoidMobRenderer<HollowShade, PlayerModel<HollowShade>> {
        private static final ResourceLocation DARK = tex("hollow_shade"), CALM = tex("hollow_shade_calm");

        public Shade(EntityRendererProvider.Context ctx) {
            super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.4f);
        }

        @Override
        public ResourceLocation getTextureLocation(HollowShade shade) {
            return shade.isCalm() ? CALM : DARK;
        }

        @Nullable
        @Override
        protected RenderType getRenderType(HollowShade shade, boolean visible, boolean translucent, boolean glowing) {
            return RenderType.entityTranslucent(getTextureLocation(shade));
        }
    }

    /** Lantern Wisp: always fully lit. */
    public static class Wisp extends MobRenderer<LanternWisp, WispModel> {
        private static final ResourceLocation TEX = tex("lantern_wisp");

        public Wisp(EntityRendererProvider.Context ctx) {
            super(ctx, new WispModel(ctx.bakeLayer(WispModel.LAYER)), 0.15f);
        }

        @Override
        public ResourceLocation getTextureLocation(LanternWisp wisp) {
            return TEX;
        }

        @Override
        protected int getBlockLightLevel(LanternWisp wisp, BlockPos pos) {
            return 15;
        }
    }

    /** Mud Elder: the villager's shape with its own muddy skin. */
    public static class Elder extends MobRenderer<MossElder, VillagerModel<MossElder>> {
        private static final ResourceLocation TEX = tex("moss_elder");

        public Elder(EntityRendererProvider.Context ctx) {
            super(ctx, new VillagerModel<>(ctx.bakeLayer(ModelLayers.VILLAGER)), 0.5f);
        }

        @Override
        public ResourceLocation getTextureLocation(MossElder elder) {
            return TEX;
        }
    }
}
