package com.avatarawakens.korraforge.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Client-only calls made from common code (items). Common classes only point at these methods, so a dedicated
 * server never has to load screen classes.
 */
public final class ClientHooks {
    private ClientHooks() {}

    public static void openGuide() {
        Minecraft.getInstance().setScreen(new GuideScreen());
    }

    public static boolean ctrlDown() {
        return Screen.hasControlDown();
    }

    /** 2.15.1: Avatar spirits beaten, for artifact tooltips. */
    public static int avatarKills() {
        return ClientWheel.avatarKills;
    }
}
