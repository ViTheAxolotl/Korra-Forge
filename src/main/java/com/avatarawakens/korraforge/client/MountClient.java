package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.mount.BendingMount;
import com.avatarawakens.korraforge.mount.BurrowBadger;
import com.avatarawakens.korraforge.mount.MountNetwork;
import com.avatarawakens.korraforge.net.Network;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Mount controls on the client: R (changeable) uses your mount's defense move, the jump key makes a flying/diving
 * mount rise, its menu (E) gets an ability on/off button, and ores near a mining Burrow Badger glow through walls.
 */
@Mod.EventBusSubscriber(modid = KorraForge.MODID, value = Dist.CLIENT)
public final class MountClient {
    public static final KeyMapping MOVE_KEY = new KeyMapping("key.korraforge.mount_move", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.korraforge");

    /** The mount whose menu the server is opening (sent just before the screen). */
    public static volatile int openingMount = -1;

    private static final List<BlockPos> ORES = new ArrayList<>();
    private static int scanTimer;

    private MountClient() {}

    /**
     * Players standing on a Cloud Bison's back ride along: after everything has moved this tick, move the local player
     * by however far the bison moved, and keep their feet on its back (so it can rise under them without them
     * sinking into it).
     */
    @SubscribeEvent
    public static void carryOnBison(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null || player.isPassenger() || player.isSpectator() || player.getAbilities().flying) return;
        net.minecraft.world.phys.AABB feet = player.getBoundingBox();
        for (com.avatarawakens.korraforge.mount.CloudBison b : mc.level.getEntitiesOfClass(com.avatarawakens.korraforge.mount.CloudBison.class,
                feet.inflate(3))) {
            if (!b.canBeCollidedWith()) continue;
            net.minecraft.world.phys.AABB back = b.getBoundingBox();
            boolean over = feet.maxX > back.minX && feet.minX < back.maxX && feet.maxZ > back.minZ && feet.minZ < back.maxZ;
            boolean onBack = feet.minY >= back.maxY - 0.6 && feet.minY <= back.maxY + 0.25;
            if (!over || !onBack || player.getDeltaMovement().y > 0.1) continue;   // jumping off is allowed
            double dx = b.getX() - b.xo, dy = b.getY() - b.yo, dz = b.getZ() - b.zo;
            double y = Math.max(feet.minY + dy, back.maxY);
            player.setPos(player.getX() + dx, y, player.getZ() + dz);
            var v = player.getDeltaMovement();
            if (v.y < 0) player.setDeltaMovement(v.x, 0, v.z);
            player.setOnGround(true);
            player.fallDistance = 0;
            break;
        }
    }

    /**
     * 2.14.5: the Cloud Bison's howdah rails, backrest and back crate are solid for players walking on its back. An entity
     * has only one hitbox, so the local player is pushed back out of those pieces each tick (players move themselves, so
     * doing it on their own game is enough). Sizes come from MountLayers.cloudBisonHowdah/Crate: 1 model unit = 3/16 block.
     */
    private static final double U = 3.0 / 16.0;
    /** {minSide, maxSide, minForward, maxForward, height above its back} per piece; side is mirrored for the rails. */
    private static final double[][] RAILS = {
            {11.5 * U, 13.5 * U, -13 * U, 2 * U, 1.2}, {-13.5 * U, -11.5 * U, -13 * U, 2 * U, 1.2},   // side rails
            {-13.5 * U, 13.5 * U, -15 * U, -13 * U, 1.7}};                                           // backrest
    private static final double[] CRATE = {-9 * U, 9 * U, -20.3 * U, -15.3 * U, 1.6};

    @SubscribeEvent
    public static void howdahWalls(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null || player.isPassenger() || player.isSpectator() || player.noPhysics) return;
        for (com.avatarawakens.korraforge.mount.CloudBison b : mc.level.getEntitiesOfClass(com.avatarawakens.korraforge.mount.CloudBison.class,
                player.getBoundingBox().inflate(6))) {
            if (b.isBaby()) continue;
            double top = b.getBoundingBox().maxY;
            double feet = player.getY();
            double yaw = Math.toRadians(b.yBodyRot), sin = Math.sin(yaw), cos = Math.cos(yaw);
            double half = player.getBbWidth() / 2;
            if (b.isSaddled()) for (double[] r : RAILS) push(player, b, r, top, feet, sin, cos, half);
            if (b.hasChest()) push(player, b, CRATE, top, feet, sin, cos, half);
        }
    }

    private static void push(net.minecraft.world.entity.player.Player player, Entity b, double[] r, double top, double feet,
                             double sin, double cos, double half) {
        if (feet < top - 0.6 || feet > top + r[4]) return;          // only at the height of the piece
        double dx = player.getX() - b.getX(), dz = player.getZ() - b.getZ();
        double side = dx * cos + dz * sin, fwd = -dx * sin + dz * cos;
        double pdx = player.xo - b.xo, pdz = player.zo - b.zo;
        double pside = pdx * cos + pdz * sin, pfwd = -pdx * sin + pdz * cos;
        double s0 = r[0] - half, s1 = r[1] + half, f0 = r[2] - half, f1 = r[3] + half;
        if (side <= s0 || side >= s1 || fwd <= f0 || fwd >= f1) return;
        // Push out on the side the player came from (or the nearest edge if they were already inside).
        if (pside <= s0) side = s0;
        else if (pside >= s1) side = s1;
        else if (pfwd <= f0) fwd = f0;
        else if (pfwd >= f1) fwd = f1;
        else {
            double a = side - s0, c = s1 - side, e = fwd - f0, g = f1 - fwd, m = Math.min(Math.min(a, c), Math.min(e, g));
            if (m == a) side = s0; else if (m == c) side = s1; else if (m == e) fwd = f0; else fwd = f1;
        }
        double nx = side * cos - fwd * sin, nz = side * sin + fwd * cos;
        player.setPos(b.getX() + nx, player.getY(), b.getZ() + nz);
        var v = player.getDeltaMovement();
        player.setDeltaMovement(0, v.y, 0);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        Entity vehicle = mc.player == null ? null : mc.player.getVehicle();
        BendingMount.clientAscend = vehicle instanceof BendingMount && mc.screen == null && mc.options.keyJump.isDown();
        while (MOVE_KEY.consumeClick()) {
            if (vehicle instanceof BendingMount) Network.CHANNEL.sendToServer(new MountNetwork.MountAction(MountNetwork.MountAction.MOVE, vehicle.getId()));
        }
        // Tremorsense: find the ores around a mining Burrow Badger's rider.
        if (vehicle instanceof BurrowBadger b && b.abilityOn() && !b.isBaby()) {
            if (--scanTimer <= 0) {
                scanTimer = 20;
                ORES.clear();
                BlockPos c = mc.player.blockPosition();
                for (BlockPos p : BlockPos.betweenClosed(c.offset(-8, -8, -8), c.offset(8, 8, 8))) {
                    if (Util.isOre(mc.level.getBlockState(p))) ORES.add(p.immutable());
                }
            }
        } else {
            ORES.clear();
        }
    }

    /** Ore outlines, drawn through walls. */
    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || ORES.isEmpty()) return;
        Vec3 cam = event.getCamera().getPosition();
        Matrix4f m = event.getPoseStack().last().pose();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        for (BlockPos p : ORES) {
            float x0 = (float) (p.getX() - cam.x) + 0.05f, y0 = (float) (p.getY() - cam.y) + 0.05f, z0 = (float) (p.getZ() - cam.z) + 0.05f;
            float x1 = x0 + 0.9f, y1 = y0 + 0.9f, z1 = z0 + 0.9f;
            float[][] edges = {
                    {x0, y0, z0, x1, y0, z0}, {x0, y1, z0, x1, y1, z0}, {x0, y0, z1, x1, y0, z1}, {x0, y1, z1, x1, y1, z1},
                    {x0, y0, z0, x0, y1, z0}, {x1, y0, z0, x1, y1, z0}, {x0, y0, z1, x0, y1, z1}, {x1, y0, z1, x1, y1, z1},
                    {x0, y0, z0, x0, y0, z1}, {x1, y0, z0, x1, y0, z1}, {x0, y1, z0, x0, y1, z1}, {x1, y1, z0, x1, y1, z1}};
            for (float[] e : edges) {
                b.vertex(m, e[0], e[1], e[2]).color(255, 210, 90, 200).endVertex();
                b.vertex(m, e[3], e[4], e[5]).color(255, 210, 90, 200).endVertex();
            }
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
    }

    /** The ability on/off button beside a mount's menu. */
    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof HorseInventoryScreen screen)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(openingMount);
        if (!(e instanceof BendingMount mount) || mount.isBaby()) return;
        int x = screen.getGuiLeft() + screen.getXSize() + 4;
        int y = screen.getGuiTop() + 4;
        final boolean[] on = {mount.abilityOn()};
        Button button = Button.builder(label(mount, on[0]), b -> {
            on[0] = !on[0];
            b.setMessage(label(mount, on[0]));
            Network.CHANNEL.sendToServer(new MountNetwork.MountAction(MountNetwork.MountAction.TOGGLE, mount.getId()));
        }).bounds(x, y, 110, 20).build();
        event.addListener(button);
        if (!mount.hasChest()) {
            Button chest = Button.builder(Component.literal("Add Chest"), b -> {
                Network.CHANNEL.sendToServer(new MountNetwork.MountAction(MountNetwork.MountAction.ADD_CHEST, mount.getId()));
            }).bounds(x, y + 24, 110, 20).build();
            event.addListener(chest);
        }
    }

    private static Component label(BendingMount mount, boolean on) {
        return Component.literal(mount.abilityName() + ": " + (on ? "ON" : "OFF"));
    }
}
