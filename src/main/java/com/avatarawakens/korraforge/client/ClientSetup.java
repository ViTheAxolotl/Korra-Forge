package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Registers the move wheel key (F by default; change it under Options > Controls > Korra Forge). */
@Mod.EventBusSubscriber(modid = KorraForge.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    public static final KeyMapping WHEEL_KEY = new KeyMapping("key.korraforge.wheel", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, "key.categories.korraforge");

    /** 2.16.4: hold this and scroll to change move (was always Ctrl). */
    public static final KeyMapping QUICK_SWAP_KEY = new KeyMapping("key.korraforge.quick_swap", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_CONTROL, "key.categories.korraforge");

    /** 2.18.8: ten keys that jump straight to wheel slots 1-10. Unbound until the player sets them in Controls. */
    public static final KeyMapping[] MOVE_KEYS = new KeyMapping[10];

    static {
        for (int i = 0; i < MOVE_KEYS.length; i++) {
            MOVE_KEYS[i] = new KeyMapping("key.korraforge.move_" + (i + 1), KeyConflictContext.IN_GAME,
                    InputConstants.UNKNOWN, "key.categories.korraforge");
        }
    }

    /** The key set for wheel slot i (0-9), shortened for small labels, or null if it has none. */
    public static String moveKeyLabel(int i) {
        if (i < 0 || i >= MOVE_KEYS.length || MOVE_KEYS[i].isUnbound()) return null;
        String s = MOVE_KEYS[i].getTranslatedKeyMessage().getString();
        s = s.replace("Left ", "L").replace("Right ", "R").replace("Keypad ", "Num").replace("Button ", "M");
        s = shortMods(s);
        return s.isEmpty() ? null : s;
    }

    /** 2.19.3: short modifier names, so "SHIFT + 1" reads "Sh+1" (also "Ctl+", "Alt+", "Cmd+"). */
    public static String shortMods(String s) {
        return s.replaceAll("(?i)shift\\s*\\+\\s*", "Sh+")
                .replaceAll("(?i)(ctrl|control)\\s*\\+\\s*", "Ctl+")
                .replaceAll("(?i)alt\\s*\\+\\s*", "Alt+")
                .replaceAll("(?i)(cmd|command)\\s*\\+\\s*", "Cmd+");
    }

    /** The key label for this move, if it sits in one of the first ten wheel slots and that slot has a key. */
    public static String moveKeyLabel(String move) {
        for (int i = 0; i < Math.min(10, ClientWheel.names.size()); i++) {
            if (ClientWheel.names.get(i).equalsIgnoreCase(move)) return moveKeyLabel(i);
        }
        return null;
    }

    private ClientSetup() {}

    /** The Spirit Anvil's screen. */
    @SubscribeEvent
    public static void onSetup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            net.minecraft.client.gui.screens.MenuScreens.register(
                    com.avatarawakens.korraforge.relic.RelicItems.SPIRIT_ANVIL_MENU.get(), SpiritAnvilScreen::new);
            net.minecraft.client.gui.screens.MenuScreens.register(
                    com.avatarawakens.korraforge.relic.RelicItems.POUCH_MENU.get(), PouchScreen::new);
        });
    }

    /** 2.19.0: the custom bending board, drawn over the scoreboard's place on the right. */
    @SubscribeEvent
    public static void onOverlays(net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) {
        event.registerAbove(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.SCOREBOARD.id(), "bending_board", BendingHud::render);
    }

    @SubscribeEvent
    public static void onKeys(RegisterKeyMappingsEvent event) {
        event.register(WHEEL_KEY);
        // All the mod's keys are registered here, in one place, each exactly once.
        event.register(MountClient.MOVE_KEY);
        event.register(ArtifactClient.KEY);
        event.register(QUICK_SWAP_KEY);
        for (KeyMapping k : MOVE_KEYS) event.register(k);
    }
}
