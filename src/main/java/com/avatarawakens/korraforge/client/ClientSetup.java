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

    @SubscribeEvent
    public static void onKeys(RegisterKeyMappingsEvent event) {
        event.register(WHEEL_KEY);
        // All the mod's keys are registered here, in one place, each exactly once.
        event.register(MountClient.MOVE_KEY);
        event.register(ArtifactClient.KEY);
        event.register(QUICK_SWAP_KEY);
    }
}
