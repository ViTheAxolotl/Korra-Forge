package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.pouch.PouchMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** The Bender's Pouch screen (2.17.0): two rows, drawn from the vanilla chest background. */
public class PouchScreen extends AbstractContainerScreen<PouchMenu> {
    private static final ResourceLocation CHEST = new ResourceLocation("textures/gui/container/generic_54.png");
    private static final int ROWS = 2;

    public PouchScreen(PouchMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageHeight = 114 + ROWS * 18;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = (width - imageWidth) / 2, y = (height - imageHeight) / 2;
        g.blit(CHEST, x, y, 0, 0, imageWidth, ROWS * 18 + 17);
        g.blit(CHEST, x, y + ROWS * 18 + 17, 0, 126, imageWidth, 96);
    }
}
