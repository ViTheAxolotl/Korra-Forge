package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.artifact.ArtifactAction;
import com.avatarawakens.korraforge.artifact.ArtifactItem;
import com.avatarawakens.korraforge.artifact.Artifacts;
import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.net.Network;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

/**
 * The artifacts on the client: the Artifact key (V) for the Glider's rocket boosts, the Gourd's Water Jet, Fire Jet and
 * Earth Surf (movement is the client's job), the Totem's tremorsense outlines, and clear sight in lava.
 */
@Mod.EventBusSubscriber(modid = KorraForge.MODID, value = Dist.CLIENT)
public final class ArtifactClient {
    public static final KeyMapping KEY = new KeyMapping("key.korraforge.artifact", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.korraforge");
    public static final int MAX_HEAT = 120;
    /** Tide Gourd: 6 s of Water Jet, refilled in water or rain. */
    public static final int MAX_WATER = 120;
    /** Air Glider: 3 boosts of 1.5 s; once all are spent, 20 s before they come back. */
    public static final int GLIDE_CHARGES = 3, BOOST_TICKS = 30, GLIDE_RECHARGE = 400;
    private static boolean wasDown;
    private static int heat, sent, water = MAX_WATER;
    private static int glideCharges = GLIDE_CHARGES, boost, glideCooldown;

    private ArtifactClient() {}

    /** 2.15.1: stronger with each Avatar spirit beaten. */
    private static int kills() { return ClientWheel.avatarKills; }

    /** Glider boost length: longer with each Avatar spirit beaten, like the jets' fuel. */
    private static int boostTicks() { return (int) Math.round(BOOST_TICKS * Artifacts.moveFuel(kills())); }

    private static int maxWater() { return (int) Math.round(MAX_WATER * Artifacts.moveFuel(kills())); }

    private static int maxHeat() { return (int) Math.round(MAX_HEAT * Artifacts.moveFuel(kills())); }

    /** Glider boosts: 3, plus 1 per Avatar spirit beaten. */
    private static int glideCharges() { return GLIDE_CHARGES + kills(); }

    private static ArtifactItem.Kind wornKind(LocalPlayer p) {
        ItemStack s = Artifacts.worn(p);
        return s.getItem() instanceof ArtifactItem a ? a.kind : null;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return;
        boolean down = KEY.isDown() && mc.screen == null;
        ArtifactItem.Kind kind = wornKind(p);
        boolean moving = false;
        // the Glider's boosts recharge whatever is worn
        if (glideCooldown > 0 && --glideCooldown == 0) {
            glideCharges = glideCharges();
            if (kind == ArtifactItem.Kind.GLIDER) p.displayClientMessage(Component.literal("Glider boosts ready: " + glideCharges + " / " + glideCharges).withStyle(ChatFormatting.WHITE), true);
        }
        if (kind != ArtifactItem.Kind.GLIDER || !p.isFallFlying()) boost = 0;
        // A new Avatar spirit beaten: top up to the new maximum.
        if (glideCooldown == 0 && glideCharges < glideCharges() && boost == 0 && !p.isFallFlying()) glideCharges = glideCharges();
        if (kind == ArtifactItem.Kind.GLIDER && p.isFallFlying()) {
            if (down && !wasDown && boost == 0) {
                if (glideCharges > 0) {
                    glideCharges--;
                    boost = boostTicks();
                    if (glideCharges == 0) glideCooldown = GLIDE_RECHARGE;
                    p.displayClientMessage(Component.literal(glideCharges > 0 ? "Glider boosts: " + glideCharges + " / " + glideCharges()
                            : "Glider boosts spent: back in 20 s").withStyle(glideCharges > 0 ? ChatFormatting.WHITE : ChatFormatting.GRAY), true);
                } else {
                    p.displayClientMessage(Component.literal("Glider boosts recharging: " + (glideCooldown + 19) / 20 + " s").withStyle(ChatFormatting.GRAY), true);
                }
            }
            if (boost > 0) {
                boost--;
                // The firework rocket's push.
                Vec3 look = p.getLookAngle(), v = p.getDeltaMovement();
                double top = 1.5;
                p.setDeltaMovement(v.add(look.x * 0.1 + (look.x * top - v.x) * 0.5, look.y * 0.1 + (look.y * top - v.y) * 0.5,
                        look.z * 0.1 + (look.z * top - v.z) * 0.5));
                p.level().addParticle(ParticleTypes.FIREWORK, p.getX(), p.getY(), p.getZ(), -v.x * 0.1, -0.05, -v.z * 0.1);
                moving = true;
            }
        } else if (kind == ArtifactItem.Kind.GOURD) {
            // Water Jet: hold V to ride a stream of water where you look, until the gourd runs dry.
            if (p.isInWaterOrRain() && water < maxWater()) {
                water = Math.min(maxWater(), water + 4);
                if (water == maxWater()) p.displayClientMessage(Component.literal("Tide Gourd full").withStyle(ChatFormatting.AQUA), true);
            }
            if (down && water > 0) {
                Vec3 look = p.getLookAngle(), v = p.getDeltaMovement();
                if (p.isInWater()) {
                    p.setDeltaMovement(v.scale(0.7).add(look.scale(0.45)));   // in water: swim like a dolphin, for free
                } else {
                    water--;
                    p.setDeltaMovement(v.scale(0.6).add(look.scale(0.5)).add(0, 0.14, 0));
                }
                p.fallDistance = 0;
                for (int i = 0; i < 4; i++) {
                    p.level().addParticle(i % 2 == 0 ? ParticleTypes.SPLASH : ParticleTypes.FALLING_WATER,
                            p.getX() + (p.getRandom().nextDouble() - 0.5) * 0.5, p.getY(), p.getZ() + (p.getRandom().nextDouble() - 0.5) * 0.5,
                            -look.x * 0.2, -0.2, -look.z * 0.2);
                }
                if (p.isInWater()) p.level().addParticle(ParticleTypes.BUBBLE, p.getX(), p.getY() + 0.5, p.getZ(), -look.x * 0.3, 0, -look.z * 0.3);
                moving = true;
                int pct = Math.min(100, 100 * water / maxWater());
                p.displayClientMessage(water == 0 ? Component.literal("The Tide Gourd is empty: refill it in water or rain.").withStyle(ChatFormatting.RED)
                        : Component.literal("Tide Gourd: " + pct + "%").withStyle(pct < 25 ? ChatFormatting.RED : ChatFormatting.AQUA), true);
            }
        } else if (kind == ArtifactItem.Kind.GAUNTLETS) {
            if (down && heat < maxHeat()) {
                heat++;
                Vec3 look = p.getLookAngle(), v = p.getDeltaMovement();
                p.setDeltaMovement(v.scale(0.6).add(look.scale(0.5)).add(0, 0.14, 0));
                p.fallDistance = 0;
                for (int i = 0; i < 3; i++) {
                    p.level().addParticle(ParticleTypes.FLAME, p.getX() + (p.getRandom().nextDouble() - 0.5) * 0.4, p.getY(),
                            p.getZ() + (p.getRandom().nextDouble() - 0.5) * 0.4, -look.x * 0.2, -0.15, -look.z * 0.2);
                }
                moving = true;
                if (heat >= maxHeat()) p.displayClientMessage(Component.literal("Fire Jet overheated! Land to cool down.").withStyle(ChatFormatting.RED), true);
            } else if (p.onGround() && heat > 0) {
                heat = Math.max(0, heat - 3);
            }
            if (down || heat > 0) {
                int pct = 100 * heat / maxHeat();
                if (down && heat < maxHeat()) p.displayClientMessage(Component.literal("Fire Jet heat: " + pct + "%").withStyle(pct > 75 ? ChatFormatting.RED : ChatFormatting.GOLD), true);
            }
        } else if (kind == ArtifactItem.Kind.TOTEM && down) {
            BlockState under = p.level().getBlockState(p.blockPosition().below());
            boolean nearGround = p.onGround() || !p.level().getBlockState(p.blockPosition().below(2)).isAir();
            if (nearGround && Util.isEarthGround(under.isAir() ? p.level().getBlockState(p.blockPosition().below(2)) : under)) {
                Vec3 look = p.getLookAngle();
                Vec3 flat = new Vec3(look.x, 0, look.z).normalize().scale(0.75);
                double y = p.horizontalCollision ? 0.45 : p.getDeltaMovement().y;
                p.setDeltaMovement(flat.x, y, flat.z);
                BlockState s = under.isAir() ? p.level().getBlockState(p.blockPosition().below(2)) : under;
                for (int i = 0; i < 4; i++) {
                    p.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + (p.getRandom().nextDouble() - 0.5),
                            p.getY() + 0.1, p.getZ() + (p.getRandom().nextDouble() - 0.5), 0, 0.2, 0);
                }
                moving = true;
            }
        }
        if (moving && ++sent % 10 == 1) Network.CHANNEL.sendToServer(new ArtifactAction(ArtifactAction.MOVING, 0));
        if (!moving) sent = 0;
        wasDown = down;
    }

    /** Earthshaker Totem: creatures within 24 blocks show through walls while you stand on the ground. */
    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !p.onGround() || wornKind(p) != ArtifactItem.Kind.TOTEM) return;
        var seen = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24), e -> e != p && e.isAlive());
        if (seen.isEmpty()) return;
        Vec3 cam = event.getCamera().getPosition();
        Matrix4f m = event.getPoseStack().last().pose();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        for (LivingEntity e : seen) {
            AABB box = e.getBoundingBox().move(-cam.x, -cam.y, -cam.z);
            float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ, x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;
            float[][] edges = {
                    {x0, y0, z0, x1, y0, z0}, {x0, y1, z0, x1, y1, z0}, {x0, y0, z1, x1, y0, z1}, {x0, y1, z1, x1, y1, z1},
                    {x0, y0, z0, x0, y1, z0}, {x1, y0, z0, x1, y1, z0}, {x0, y0, z1, x0, y1, z1}, {x1, y0, z1, x1, y1, z1},
                    {x0, y0, z0, x0, y0, z1}, {x1, y0, z0, x1, y0, z1}, {x0, y1, z0, x0, y1, z1}, {x1, y1, z0, x1, y1, z1}};
            boolean hostile = e instanceof net.minecraft.world.entity.monster.Enemy;
            int r = hostile ? 255 : 150, g = hostile ? 90 : 230, bl = hostile ? 70 : 110;
            for (float[] ed : edges) {
                b.vertex(m, ed[0], ed[1], ed[2]).color(r, g, bl, 200).endVertex();
                b.vertex(m, ed[3], ed[4], ed[5]).color(r, g, bl, 200).endVertex();
            }
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
    }

    /** Sun Gauntlets: see clearly in lava. */
    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || event.getCamera().getFluidInCamera() != FogType.LAVA || wornKind(p) != ArtifactItem.Kind.GAUNTLETS) return;
        event.setNearPlaneDistance(0f);
        event.setFarPlaneDistance(28f);
        event.setCanceled(true);
    }
}
