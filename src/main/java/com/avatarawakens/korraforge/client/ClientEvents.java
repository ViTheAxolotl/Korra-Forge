package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.net.Network;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * The move wheel key: F opens the wheel while held, Shift+F opens the bending menu, Ctrl+F turns bending on or off.
 * While the wheel key is the same as the swap-hands key (both F by default), swapping hands is switched off.
 */
@Mod.EventBusSubscriber(modid = KorraForge.MODID, value = Dist.CLIENT)
public final class ClientEvents {
    private static boolean swallowSwap;

    private ClientEvents() {}

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
        if (ClientSetup.WHEEL_KEY.isUnbound()) return;
        if (!ClientSetup.WHEEL_KEY.getKey().equals(InputConstants.getKey(event.getKey(), event.getScanCode()))) return;
        swallowSwap = true;
        int mods = event.getModifiers();
        if ((mods & GLFW.GLFW_MOD_CONTROL) != 0) {
            Network.CHANNEL.sendToServer(new Network.KeyAction(Network.KeyAction.TOGGLE));
        } else if ((mods & GLFW.GLFW_MOD_SHIFT) != 0) {
            Network.CHANNEL.sendToServer(new Network.KeyAction(Network.KeyAction.OPEN_MENU));
        } else {
            Network.CHANNEL.sendToServer(new Network.KeyAction(Network.KeyAction.OPEN_WHEEL));
            // With no element yet, the server opens the bending menu to choose one instead of the wheel.
            if (!ClientWheel.element.isEmpty()) mc.setScreen(new WheelScreen());
        }
    }

    /** The Quick Swap key (Controls; Left Ctrl by default) is held: checked straight from the keyboard, so it works for modifier keys. */
    public static boolean quickSwapHeld() {
        com.mojang.blaze3d.platform.InputConstants.Key key = ClientSetup.QUICK_SWAP_KEY.getKey();
        if (key.equals(com.mojang.blaze3d.platform.InputConstants.UNKNOWN)) return false;
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (key.getType() == com.mojang.blaze3d.platform.InputConstants.Type.MOUSE)
            return org.lwjgl.glfw.GLFW.glfwGetMouseButton(window, key.getValue()) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, key.getValue());
    }

    /** Quick Swap key (Ctrl by default) + mouse wheel with the bending item in hand: cycle through the moves on your wheel (instead of the hotbar). */
    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        if (!(mc.player.getMainHandItem().getItem() instanceof com.avatarawakens.korraforge.core.BendingItem)
                && !(mc.player.getMainHandItem().getItem() instanceof com.avatarawakens.korraforge.artifact.ArtifactItem)) return;
        if (!quickSwapHeld()) return;
        int n = ClientWheel.names.size();
        if (n == 0 || event.getScrollDelta() == 0) return;
        event.setCanceled(true);
        // Like the hotbar: scrolling up goes back, scrolling down goes forward (clockwise on the wheel).
        int step = event.getScrollDelta() > 0 ? -1 : 1;
        int next = Math.floorMod(ClientWheel.selected + step, n);
        ClientWheel.selected = next;
        Network.CHANNEL.sendToServer(new Network.SelectMove(next));
    }

    /** 2.19.0: leaving a world clears the bending board, so the next world starts fresh. */
    @SubscribeEvent
    public static void onLogout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        BendingHud.reset();
    }

    private static java.util.List<String> lastKeys;
    private static Object lastKeysPlayer;

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) return;
        boolean sameKey = mc.options.keySwapOffhand.getKey().equals(ClientSetup.WHEEL_KEY.getKey());
        if (swallowSwap || sameKey) {
            while (mc.options.keySwapOffhand.consumeClick()) {
                // F is the move wheel now: don't also swap hands.
            }
        }
        swallowSwap = false;
        // Don't sink while picking a move on the wheel (or in the bending menu) in open water.
        if (mc.player != null && (mc.screen instanceof WheelScreen || mc.screen instanceof MenuScreenBase) && mc.player.isInWater()) {
            var v = mc.player.getDeltaMovement();
            if (v.y < 0.02) mc.player.setDeltaMovement(v.x * 0.5, 0.02, v.z * 0.5);
        }
        // 2.18.9: tell the server which Move 1-10 keys are set, for the bending board on the right (once a second,
        // only when they change or you join a world).
        if (mc.player != null && mc.getConnection() != null && mc.player.tickCount % 20 == 0) {
            java.util.List<String> labels = new java.util.ArrayList<>();
            for (int i = 0; i < ClientSetup.MOVE_KEYS.length; i++) {
                String l = ClientSetup.moveKeyLabel(i);
                labels.add(l == null ? "" : (l.length() > 12 ? l.substring(0, 12) : l));
            }
            if (mc.player != lastKeysPlayer || !labels.equals(lastKeys)) {
                lastKeys = labels;
                lastKeysPlayer = mc.player;
                Network.CHANNEL.sendToServer(new Network.MoveKeys(labels));
            }
        }
        // 2.18.8: the Move 1-10 keys pick that wheel slot straight away.
        for (int i = 0; i < ClientSetup.MOVE_KEYS.length; i++) {
            while (ClientSetup.MOVE_KEYS[i].consumeClick()) {
                if (mc.player != null && mc.screen == null && i < ClientWheel.names.size() && i != ClientWheel.selected) {
                    ClientWheel.selected = i;
                    Network.CHANNEL.sendToServer(new Network.SelectMove(i));
                }
            }
        }
        while (ClientSetup.WHEEL_KEY.consumeClick()) {
            // Handled in onKey (which can see Shift and Ctrl).
        }
    }
}
