package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.net.Network;

import java.util.ArrayList;
import java.util.List;

/** The client's copy of the player's move wheel, as last sent by the server. */
public final class ClientWheel {
    public static List<String> names = new ArrayList<>();
    public static List<Integer> colors = new ArrayList<>();
    public static int selected;
    public static boolean toggled = true;
    public static String element = "";
    /** Most moves the wheel holds: 15, plus 5 for each element after the first. */
    public static int cap = 15;
    /** 2.15.1: Avatar spirits beaten, for the artifacts' stronger movement. */
    public static int avatarKills;

    private ClientWheel() {}

    public static void apply(Network.WheelSync msg) {
        names = new ArrayList<>(msg.names());
        colors = new ArrayList<>(msg.colors());
        selected = msg.selected();
        toggled = msg.toggled();
        element = msg.element();
        cap = Math.max(1, msg.cap());
        if (net.minecraft.client.Minecraft.getInstance().screen instanceof WheelScreen w) w.onSync();
    }
}
